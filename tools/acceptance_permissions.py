#!/usr/bin/env python3
"""Check every exposed module's permission boundary using five real CRM roles."""
import argparse
from datetime import datetime,timezone
import json
from pathlib import Path
import secrets
import urllib.error
import urllib.parse
import urllib.request
import uuid

ROOT=Path(__file__).resolve().parents[1]
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base',default='http://127.0.0.1:18080')
    parser.add_argument('--fixture',default=str(ROOT/'.runtime/uniq_test_r_uniq_acceptance/browser-fixture.json'))
    parser.add_argument('--evidence',default=str(ROOT/'docs/implementation/evidence/role-permission-matrix.json'))
    args=parser.parse_args()
    parsed=urllib.parse.urlparse(args.base)
    if parsed.scheme!='http' or parsed.hostname!='127.0.0.1' or parsed.port!=18080 or parsed.username or parsed.path:
        parser.error('Use the isolated localhost gateway on port18080.')
    fixture=json.loads(Path(args.fixture).read_text());run=uuid.uuid4().hex[:10];checks=[];actor_role='SETUP'
    def request(method,path,body=None,token=None,expected=(200,)):
        headers={'Content-Type':'application/json'}
        if token:headers['Authorization']='Bearer '+token
        data=json.dumps(body).encode() if body is not None else None
        try:
            with urllib.request.urlopen(urllib.request.Request(args.base+path,data=data,headers=headers,method=method),timeout=30) as response:
                status=response.status;raw=response.read();kind=response.headers.get('Content-Type','')
        except urllib.error.HTTPError as error:
            status=error.code;raw=error.read();kind=error.headers.get('Content-Type','')
        value=json.loads(raw) if raw and 'json' in kind else raw.decode(errors='replace')
        if status not in expected:
            error={k:value.get(k) for k in ['code','message','error']} if isinstance(value,dict) else str(value)[:100]
            raise AssertionError(f'{actor_role}: {method} {path} expected{expected}, got{status}: {error}')
        checks.append({'role':actor_role,'method':method,'path':path,'status':status})
        return value
    def login(username,password):return request('POST','/api/auth/login',{'username':username,'password':password})['token']
    admin=login(fixture['username'],fixture['password']);catalog=request('GET','/api/v1/platform/modules',token=admin)
    roles={'ADMIN':admin}
    for role in ['SALES','MARKETING','SUPPORT','USER']:
        name=role.lower()+'_'+run;password=secrets.token_urlsafe(18)
        request('POST','/api/auth/register',{'username':name,'password':password,'email':name+'@uniq-acceptance.invalid','fullName':'Role boundary '+role,'role':'ROLE_'+role},admin,expected=(201,))
        roles[role]=login(name,password)
    core=json.loads((ROOT/'docs/implementation/evidence/core-journey.json').read_text())['references'];communications=json.loads((ROOT/'docs/implementation/evidence/communication-process-journey.json').read_text())['references']
    known={'leads':core['leadId'],'contacts':core['contactId'],'accounts':core['accountId'],'deals':core['dealId'],'tasks':core['taskId'],'products':core['productId'],'quotes':core['quoteId'],'sales-orders':core['orderId'],'invoices':core['invoiceId'],'campaigns':communications['campaignId'],'cases':communications['caseId']}
    matrix=[]
    for role,token in roles.items():
        actor_role=role;me=request('GET','/api/auth/me',token=token);permissions=set(me.get('permissions',[]));admin_role='ROLE_ADMIN' in me.get('roles',[])
        if role=='ADMIN':assert admin_role
        else:assert not admin_role
        visible=request('GET','/api/v1/platform/modules',token=token);visible_keys={m['key'] for m in visible}
        for module in catalog:
            key=module['key'];base=module['apiPath'];read=admin_role or module['readPermission'] in permissions;write=admin_role or module['writePermission'] in permissions;delete=admin_role or module['deletePermission'] in permissions
            assert (key in visible_keys)==(read or write),(role,key,'module catalog permission mismatch')
            request('GET',base+'?page=0&size=1',token=token,expected=(200,) if read else (403,))
            if not write and module.get('capabilities',{}).get('update',True):
                request('PUT',base+'/'+str(known.get(key,9223372036854775806)),{},token,expected=(403,) if key in known else (403,404))
            if not delete and module.get('capabilities',{}).get('delete',True):
                request('DELETE',base+'/'+str(known.get(key,9223372036854775806)),token=token,expected=(403,) if key in known else (403,404))
            matrix.append({'role':role,'module':key,'readAllowed':read,'writeModuleAllowed':write,'deleteModuleAllowed':delete})
        if not admin_role:
            for path in ['/api/v1/auth/profiles','/api/v1/auth/organization-roles','/api/v1/platform/developer/settings']:
                request('GET',path,token=token,expected=(403,))
            request('PUT','/api/v1/platform/organization',{'name':'Unauthorized attempt'},token,expected=(403,))
            request('PUT','/api/auth/users/'+str(me['id'])+'/role',{'role':'ROLE_ADMIN'},token,expected=(403,))
    output=Path(args.evidence);output.parent.mkdir(parents=True,exist_ok=True)
    output.write_text(json.dumps({'runId':run,'timestamp':datetime.now(timezone.utc).isoformat(),'status':'PASS','database':'isolated MySQL test schemas','checks':checks,'matrix':matrix,'limits':['This checks module and administrative boundaries; ownership/hierarchy/sharing/field-level cases have separate backend and journey evidence.','Denied mutation probes use real core journey IDs when available; unseeded modules use nonexistent IDs and accept restricted/not-found responses.','Export controls are not inferred from read permission tests.']},indent=2)+'\n')
    print(f'PASS: {len(checks)} gateway requests across {len(matrix)} role/module combinations; evidence {output}')
if __name__=='__main__':main()
