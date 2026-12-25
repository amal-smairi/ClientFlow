#!/usr/bin/env python3
"""Run public form, live segment and scheduled CSV journeys on isolated MySQL."""
import argparse
from datetime import datetime,timezone
import hashlib
import json
from pathlib import Path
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
    parser.add_argument('--evidence',default=str(ROOT/'docs/implementation/evidence/forms-segments-exports-journey.json'))
    args=parser.parse_args();url=urllib.parse.urlparse(args.base)
    if url.scheme!='http' or url.hostname!='127.0.0.1' or url.port!=18080 or url.username or url.path:parser.error('Use the isolated localhost gateway.')
    fixture=json.loads(Path(args.fixture).read_text());run=uuid.uuid4().hex[:10];checks=[];refs={}
    def request(method,path,body=None,token=None,expected=(200,),headers=None):
        h={'Content-Type':'application/json',**(headers or {})}
        if token:h['Authorization']='Bearer '+token
        data=json.dumps(body).encode() if body is not None else None
        try:
            with urllib.request.urlopen(urllib.request.Request(args.base+path,data=data,headers=h,method=method),timeout=35) as response:status=response.status;raw=response.read();kind=response.headers.get('Content-Type','')
        except urllib.error.HTTPError as error:status=error.code;raw=error.read();kind=error.headers.get('Content-Type','')
        value=json.loads(raw) if raw and 'json' in kind else raw.decode(errors='replace')
        if status not in expected:
            detail={k:value.get(k) for k in ['code','message','error']} if isinstance(value,dict) else str(value)[:200]
            raise AssertionError(f'{method} {path}: expected{expected}, got{status}: {detail}')
        # Public capability tokens are deliberately excluded from shared evidence URLs.
        safe=path
        if '/public/forms/' in safe:safe='/api/v1/public/forms/<private-token>'+('/submissions/<receipt>' if '/submissions/' in safe else '')
        checks.append({'method':method,'path':safe,'status':status});return value
    def login(username,password):return request('POST','/api/auth/login',{'username':username,'password':password})['token']
    def poll(path,token,terminal):
        deadline=time.monotonic()+90
        while True:
            value=request('GET',path,token=token)
            if value['status'] in terminal:return value
            if time.monotonic()>deadline:raise AssertionError('Durable fixture job did not finish before its deadline.')
            time.sleep(1)
    admin=login(fixture['username'],fixture['password'])
    form={'name':'Fixture public form '+run,'module':'leads','fields':{'inputs':[{'key':'firstName'},{'key':'lastName'},{'key':'email','required':True}],'fixedValues':{'industry':'Fixture web inquiry'},'consentText':'Use this fixture information to respond.','submitLabel':'Send request'}}
    draft=request('POST','/api/v1/platform/webforms',form,admin,expected=(201,));form_id=draft['id'];refs['formId']=form_id
    published=request('POST',f'/api/v1/platform/webforms/{form_id}/publish',{'version':draft['version']},admin);public=published['publicApiPath'];refs['publishedVersion']=published['publishedVersion']
    schema=request('GET',public);assert schema['name']==form['name'] and 'fixedValues' not in schema and 'companyId' not in schema and 'module' not in schema
    values={'firstName':'Web'+run,'lastName':'Fixture','email':'web-'+run+'@uniq-acceptance.invalid'};payload={'values':values,'consent':True,'honeyPot':''};headers={'Idempotency-Key':'form-'+run}
    request('POST',public,dict(payload,consent=False),expected=(400,),headers={'Idempotency-Key':'no-consent-'+run})
    request('POST',public,dict(payload,honeyPot='robot'),expected=(400,),headers={'Idempotency-Key':'honey-'+run})
    accepted=request('POST',public,payload,expected=(202,),headers=headers);receipt=accepted['receipt'];refs['submissionReceipt']=receipt
    repeated=request('POST',public,payload,expected=(202,),headers=headers);assert repeated['receipt']==receipt
    request('POST',public,dict(payload,values=dict(values,lastName='Different')),expected=(409,),headers=headers)
    completed=poll(public+'/submissions/'+receipt,None,['COMPLETE','NEEDS_REVIEW']);assert completed['status']=='COMPLETE' and set(completed)=={'receipt','status'}
    receipts=request('GET',f'/api/v1/platform/webforms/{form_id}/submissions',token=admin)['content'];private=next(row for row in receipts if row['receipt']==receipt);assert private['status']=='COMPLETE';lead_id=private['sourceRecordId'];refs['webLeadId']=lead_id
    lead=request('GET','/api/v1/leads/'+str(lead_id),token=admin);assert lead['email']==values['email'] and lead['source']=='WEBFORM' and lead['industry']=='Fixture web inquiry'
    edited=request('PUT',f'/api/v1/platform/records/webforms/{form_id}',{'name':'Changed draft '+run},admin);assert edited['hasUnpublishedChanges'] and edited['enabled']
    assert request('GET',public)['name']==form['name']
    published=request('POST',f'/api/v1/platform/webforms/{form_id}/publish',{'version':edited['version']},admin);assert published['publishedVersion']==2
    assert request('GET',public)['name']=='Changed draft '+run
    criteria={'field':'firstName','operator':'EQ','value':values['firstName']};segment=request('POST','/api/v1/platform/records/segments',{'name':'Fixture segment '+run,'module':'leads','criteria':criteria},admin,expected=(201,));segment_path=f"/api/v1/platform/segments/{segment['id']}/resolve";refs['segmentId']=segment['id']
    query={'page':0,'size':25,'fields':['firstName','lastName','email']};members=request('POST',segment_path,query,admin);assert members['totalElements']==1 and members['content'][0]['id']==lead_id
    request('POST','/api/v1/leads',dict(values,lastName='Second',email='second-'+run+'@uniq-acceptance.invalid',status='NEW'),admin,expected=(201,))
    assert request('POST',segment_path,query,admin)['totalElements']==2
    request('POST','/api/v1/platform/records/segments',{'name':'Invalid segment','module':'leads','criteria':{'field':'annualRevenue','operator':'GT','value':'not a number'}},admin,expected=(400,))
    request('POST',f'/api/v1/platform/webforms/{form_id}/disable',{},admin);request('GET',public,expected=(404,));request('POST',public,payload,expected=(404,),headers={'Idempotency-Key':'disabled-'+run})
    # Persisted CSV job uses the existing source-backed campaign report.
    report=json.loads((ROOT/'docs/implementation/evidence/communication-process-journey.json').read_text())['references']['reportId'];base='/api/v1/analytics';schedule_body={'name':'Fixture export '+run,'reportId':report,'frequency':'DAILY','time':'23:59','timezone':'Asia/Kolkata','dayOfWeek':None,'enabled':False}
    schedule=request('POST',base+'/report-schedules',schedule_body,admin,expected=(201,));refs['scheduleId']=schedule['id'];assert schedule['nextRunAt'].endswith('Z')
    job=request('POST',base+'/report-schedules/'+schedule['id']+'/runs',{},admin,expected=(202,),headers={'Idempotency-Key':'export-'+run})
    replay=request('POST',base+'/report-schedules/'+schedule['id']+'/runs',{},admin,expected=(202,),headers={'Idempotency-Key':'export-'+run});assert replay['id']==job['id'];refs['exportRunId']=job['id']
    result=poll(base+'/scheduled-report-runs/'+job['id'],admin,['COMPLETE','FAILED','BLOCKED','CANCELLED']);assert result['status']=='COMPLETE',result
    csv=request('GET',base+'/scheduled-report-runs/'+job['id']+'/download',token=admin);interactive=request('GET',base+'/reports/'+str(report)+'/export',token=admin);assert csv==interactive and 'INR' in csv and hashlib.sha256(csv.encode()).hexdigest()==result['sha256']
    # Revoking the original owner blocks a real queued job even when a different Admin queues it.
    username='exportowner_'+run;password=secrets.token_urlsafe(18)
    request('POST','/api/auth/register',{'username':username,'password':password,'email':username+'@uniq-acceptance.invalid','fullName':'Export fixture owner','role':'ROLE_ADMIN'},admin,expected=(201,));owner=login(username,password);owner_me=request('GET','/api/auth/me',token=owner)
    restricted=request('POST',base+'/report-schedules',dict(schedule_body,name='Revoked owner '+run),owner,expected=(201,));request('PUT','/api/auth/users/'+str(owner_me['id'])+'/enabled',{'enabled':False},admin)
    blocked=request('POST',base+'/report-schedules/'+restricted['id']+'/runs',{},admin,expected=(202,),headers={'Idempotency-Key':'revoked-'+run});outcome=poll(base+'/scheduled-report-runs/'+blocked['id'],admin,['COMPLETE','FAILED','BLOCKED','CANCELLED']);assert outcome['status']=='BLOCKED' and outcome['rowCount'] is None
    request('GET',base+'/scheduled-report-runs/'+blocked['id']+'/download',token=admin,expected=(409,));request('DELETE',base+'/report-schedules/'+restricted['id'],token=admin,expected=(204,))
    request('DELETE',base+'/report-schedules/'+schedule['id'],token=admin,expected=(204,));request('POST',base+'/report-schedules/'+schedule['id']+'/runs',{},admin,expected=(409,),headers={'Idempotency-Key':'cancelled-'+run})
    output=Path(args.evidence);output.parent.mkdir(parents=True,exist_ok=True);output.write_text(json.dumps({'runId':run,'timestamp':datetime.now(timezone.utc).isoformat(),'status':'PASS','database':'isolated MySQL test schemas','checks':checks,'references':refs,'limits':['No external email/provider delivery is exercised.','Public capability tokens and submitted personal values are excluded from shared evidence.','Schedules are Admin-only local CSV exports.']},indent=2)+'\n')
    print(f'PASS: {len(checks)} gateway requests; evidence {output}')
if __name__=='__main__':main()
