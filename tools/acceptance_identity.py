#!/usr/bin/env python3
"""Exercise invitation/recovery through a local SMTP sink, never external mail."""
import argparse
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime,timezone
from email import policy
from email.parser import BytesParser
import json
from pathlib import Path
import re
import secrets
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid

ROOT=Path(__file__).resolve().parents[1]
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base',default='http://127.0.0.1:18080')
    parser.add_argument('--fixture',default=str(ROOT/'.runtime/uniq_test_r_uniq_acceptance/browser-fixture.json'))
    parser.add_argument('--mail-directory',default=str(ROOT/'.runtime/smtp-fixture'))
    parser.add_argument('--evidence',default=str(ROOT/'docs/implementation/evidence/identity-smtp-journey.json'))
    args=parser.parse_args();url=urllib.parse.urlparse(args.base)
    if url.scheme!='http' or url.hostname!='127.0.0.1' or url.port!=18080 or url.username or url.path:parser.error('Use the isolated localhost gateway.')
    directory=Path(args.mail_directory).resolve()
    if ROOT/'.runtime' not in directory.parents:parser.error('Use the private local fixture mail directory.')
    fixture=json.loads(Path(args.fixture).read_text());run=uuid.uuid4().hex[:10];checks=[]
    def request(method,path,body=None,token=None,expected=(200,)):
        headers={'Content-Type':'application/json'}
        if token:headers['Authorization']='Bearer '+token
        raw=json.dumps(body).encode() if body is not None else None
        try:
            with urllib.request.urlopen(urllib.request.Request(args.base+path,data=raw,headers=headers,method=method),timeout=30) as response:status=response.status;data=response.read()
        except urllib.error.HTTPError as error:status=error.code;data=error.read()
        value=json.loads(data) if data else {}
        if status not in expected:raise AssertionError(f'{method} {path}: expected{expected}, got{status}; credentials and link bodies withheld.')
        checks.append({'method':method,'path':path,'status':status});return value
    def login(username,password,expected=(200,)):return request('POST','/api/auth/login',{'username':username,'password':password},expected=expected)
    def delivered_token(recipient,route,seen):
        deadline=time.monotonic()+40
        while time.monotonic()<deadline:
            for path in directory.glob('*.eml'):
                if path.name in seen:continue
                message=BytesParser(policy=policy.default).parsebytes(path.read_bytes())
                if recipient not in str(message.get('To','')):continue
                body=message.get_body(preferencelist=('plain',)) if message.is_multipart() else message
                text=body.get_content()
                if route not in text:continue
                match=re.search(r'[?&]token=([A-Za-z0-9_-]{30,128})',text)
                if match:seen.add(path.name);return match.group(1)
            time.sleep(1)
        raise AssertionError('Expected fixture SMTP message was not delivered before the deadline.')
    admin=login(fixture['username'],fixture['password'])['token'];admin_me=request('GET','/api/auth/me',token=admin)
    mail=request('GET','/api/auth/mail-status',token=admin)
    assert mail['configured'] and mail['mode']=='SMTP','Start only the test auth service with CRM_TEST_MAIL_ENABLED=true and the local SMTP sink.'
    username='invite_'+run;email=username+'@uniq-acceptance.invalid';password=secrets.token_urlsafe(18);new_password=secrets.token_urlsafe(18);seen=set()
    request('POST','/api/auth/invitations',{'email':email,'fullName':'Invited fixture '+run,'role':'ROLE_SALES'},admin,expected=(201,))
    invitation=delivered_token(email,'/accept-invitation',seen)
    login(username,password,expected=(401,403))
    request('POST','/api/auth/invitations/accept',{'token':invitation,'newPassword':password})
    request('POST','/api/auth/invitations/accept',{'token':invitation,'newPassword':password},expected=(400,))
    with ThreadPoolExecutor(max_workers=4) as pool:
        sessions=list(pool.map(lambda _:login(username,password)['token'],range(4)))
    old_session=sessions[0];member=request('GET','/api/auth/me',token=old_session)
    assert member['companyId']==admin_me['companyId'] and 'ROLE_SALES' in member['roles']
    request('POST','/api/auth/invitations',{'email':'denied-'+run+'@uniq-acceptance.invalid','role':'ROLE_ADMIN'},old_session,expected=(403,))
    generic=request('POST','/api/auth/forgot-password',{'email':'not-present-'+run+'@uniq-acceptance.invalid'})
    known=request('POST','/api/auth/forgot-password',{'email':email});assert generic==known,'Recovery must not reveal account existence.'
    reset=delivered_token(email,'/reset-password',seen)
    request('POST','/api/auth/reset-password',{'token':reset,'newPassword':new_password})
    request('POST','/api/auth/reset-password',{'token':reset,'newPassword':new_password},expected=(400,))
    request('GET','/api/auth/me',token=old_session,expected=(401,))
    request('GET','/api/v1/leads?size=1',token=old_session,expected=(401,))
    login(username,password,expected=(401,403));current=login(username,new_password)['token'];request('GET','/api/auth/me',token=current)
    updated=request('GET','/api/auth/mail-status',token=admin);assert updated['sent']>=mail['sent']+2
    output=Path(args.evidence);output.parent.mkdir(parents=True,exist_ok=True)
    output.write_text(json.dumps({'runId':run,'timestamp':datetime.now(timezone.utc).isoformat(),'status':'PASS','database':'isolated MySQL test schemas','transport':'localhost SMTP sink127.0.0.1:11025; no external relay','fixtureMessagesReceived':len(seen),'parallelValidLogins':len(sessions),'checks':checks,'limits':['Only isolated fixture credentials were changed.','Raw messages and single-use tokens remain private under ignored .runtime/.','This verifies SMTP acceptance and application token behavior, not delivery to a live mailbox.']},indent=2)+'\n')
    print(f'PASS: {len(checks)} gateway requests and{len(seen)} local SMTP messages; evidence {output}')
if __name__=='__main__':main()
