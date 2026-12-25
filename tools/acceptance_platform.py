#!/usr/bin/env python3
"""Verify platform workflows only against the separately restored local fixtures."""
import argparse
from datetime import datetime, timedelta, timezone
from decimal import Decimal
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
    parser.add_argument('--evidence',default=str(ROOT/'docs/implementation/evidence/platform-journey.json'))
    args=parser.parse_args()
    if not args.base.startswith('http://127.0.0.1:18'):
        parser.error('Only the isolated localhost acceptance stack is supported.')
    fixture=json.loads(Path(args.fixture).read_text());run=uuid.uuid4().hex[:10];checks=[];refs={}
    def request(method,path,body=None,token=None,expected=(200,),headers=None,raw=None):
        h={'Content-Type':'application/json',**(headers or {})}
        if token:h['Authorization']='Bearer '+token
        data=raw if raw is not None else json.dumps(body).encode() if body is not None else None
        req=urllib.request.Request(args.base+path,data=data,headers=h,method=method)
        try:
            with urllib.request.urlopen(req,timeout=35) as response:
                status=response.status;payload=response.read();kind=response.headers.get('Content-Type','')
        except urllib.error.HTTPError as error:
            status=error.code;payload=error.read();kind=error.headers.get('Content-Type','')
        result=json.loads(payload) if payload and 'json' in kind else payload.decode(errors='replace')
        if status not in expected:
            detail={k:result.get(k) for k in ['code','message','error']} if isinstance(result,dict) else str(result)[:300]
            raise AssertionError(f'{method} {path}: expected{expected}, got{status}: {detail}')
        checks.append({'method':method,'path':path,'status':status})
        return result
    def login(username,password):return request('POST','/api/auth/login',{'username':username,'password':password})['token']
    admin=login(fixture['username'],fixture['password']);me=request('GET','/api/auth/me',token=admin)
    # A real ordinary user owns the durable import; no stored administrator token is used by its worker.
    username='platform_'+run;password=secrets.token_urlsafe(18)
    request('POST','/api/auth/register',{'username':username,'password':password,'email':username+'@uniq-acceptance.invalid','fullName':'Platform Fixture','role':'ROLE_SALES'},admin,expected=(201,))
    sales=login(username,password)
    email='import-'+run+'@uniq-acceptance.invalid'
    rows=[{'firstName':'Import','lastName':run,'status':'NEW','email':email},{'firstName':'Duplicate','lastName':run,'status':'NEW','email':email},{'firstName':'Invalid','lastName':run,'status':'NEW','email':'not-an-email'}]
    body={'module':'leads','rows':rows,'duplicateMode':'SKIP','matchFields':['email']};key='platform-import-'+run
    queued=request('POST','/api/v1/platform/imports',body,sales,expected=(200,201,202),headers={'Idempotency-Key':key});job=queued['id'];refs['importId']=job
    repeated=request('POST','/api/v1/platform/imports',body,sales,expected=(200,201,202),headers={'Idempotency-Key':key});assert repeated['id']==job
    deadline=time.monotonic()+90
    while True:
        status=request('GET','/api/v1/platform/imports/'+job,token=sales)
        if status['status'] in ['COMPLETE','COMPLETED_WITH_ERRORS','BLOCKED','CANCELLED']:break
        if time.monotonic()>deadline:raise AssertionError('Durable import did not finish before deadline.')
        time.sleep(1)
    assert status['status']=='COMPLETED_WITH_ERRORS',status
    assert status['counts']['created']==1 and status['counts']['skipped']==1 and status['counts']['failed']==1,status['counts']
    items=request('GET','/api/v1/platform/imports/'+job+'/items',token=sales)['content'];lead=next(row['recordId'] for row in items if row['status']=='CREATED');refs['importedLeadId']=lead
    lead_row=request('GET','/api/v1/leads/'+str(lead),token=sales);sales_me=request('GET','/api/auth/me',token=sales);assert lead_row['assignedTo']==sales_me['id']
    # Saved controls retain their status after a round trip and reject invalid typed values.
    saved=request('POST','/api/v1/platform/views/leads',{'name':'Fixture view '+run,'configuration':{'columns':['firstName','lastName','status'],'sort':'createdAt,desc','compact':True,'wrap':False,'filterValue':'NEW'}},sales)
    assert saved['configuration']['filterValue']=='NEW' and saved['configuration']['filter']['value']=='NEW'
    request('POST','/api/v1/platform/views/leads',{'name':'Invalid '+run,'configuration':{'filter':{'field':'annualRevenue','operator':'GT','value':'invalid'}}},sales,expected=(400,))
    # Publish a custom schema, create actual records, and prove a partial update preserves defaults/values.
    module='x-fixtures-'+run
    definition={'key':module,'label':'Fixture Assets '+run,'group':'Sales','permission':'CUSTOMERS','fields':[{'key':'name','label':'Asset name','type':'text','required':True},{'key':'amount','label':'Amount','type':'currency','default':'25.50','min':0,'max':1000},{'key':'status','label':'Status','type':'select','options':['NEW','DONE'],'default':'NEW'}]}
    draft=request('POST','/api/v1/platform/metadata/modules',{'definition':definition},admin,expected=(201,));published=request('POST','/api/v1/platform/metadata/modules/'+module+'/publish',{'version':draft['version']},admin);assert published['runtimeStatus']=='IMPLEMENTED'
    base='/api/v1/platform/records/'+module
    asset=request('POST',base,{'name':'Fixture asset','amount':'200.12500001','status':'DONE'},sales,expected=(201,));asset_id=asset['id'];refs.update(module=module,assetId=asset_id)
    updated=request('PUT',base+'/'+str(asset_id),{'name':'Renamed asset','version':asset['version']},sales);assert updated['status']=='DONE' and Decimal(updated['amount'])==Decimal('200.12500001')
    filtered=request('GET',base+'?'+urllib.parse.urlencode({'filter':json.dumps({'field':'amount','operator':'GT','value':'200.12'})}),token=sales);assert filtered['totalElements']==1
    request('POST','/api/v1/platform/metadata/modules',{'definition':dict(definition,key='x-denied-'+run)},sales,expected=(403,))
    # Tags and related content are linked to the actual source record and keep ownership checks.
    tag=request('POST','/api/v1/platform/tags',{'module':'leads','name':'Fixture '+run,'color':'#c17859'},sales)
    related='/api/v1/platform/records/leads/'+str(lead)
    tagged=request('PUT',related+'/tags',{'tagIds':[tag['id']]},sales);assert tagged[0]['id']==tag['id']
    request('POST',related+'/notes',{'content':'Durable platform fixture note'},sales,expected=(200,201))
    boundary='uniq-fixture-'+run;file_text='UniQ CRM attachment fixture '+run+'\n'
    multipart=('--'+boundary+'\r\nContent-Disposition: form-data; name="file"; filename="../../fixture.txt"\r\nContent-Type: text/plain\r\n\r\n'+file_text+'\r\n--'+boundary+'--\r\n').encode()
    attachment=request('POST',related+'/attachments',token=sales,expected=(200,201),headers={'Content-Type':'multipart/form-data; boundary='+boundary},raw=multipart)
    assert attachment['name']=='fixture.txt'
    assert request('GET',related+'/attachments/'+str(attachment['id'])+'/content',token=sales)==file_text
    timeline=request('GET',related+'/timeline',token=sales)
    assert any(row['action']=='CREATED' for row in timeline) and any(row['action']=='ATTACHMENT_ADDED' for row in timeline) and any(row['action']=='TAGS_UPDATED' for row in timeline)
    assert len({row['id'] for row in timeline})==len(timeline)
    # A real service appointment uses the host directory, canonical contact and overlap guard.
    contact=request('POST','/api/v1/contacts',{'firstName':'Appointment','lastName':run,'status':'ACTIVE'},admin,expected=(201,))
    service=request('POST','/api/v1/platform/records/services',{'name':'Fixture consultation '+run,'durationMinutes':30,'price':'125.50','currency':'INR','active':True},admin,expected=(201,))
    start=(datetime.now(timezone.utc)+timedelta(days=7)).replace(second=0,microsecond=0)
    appointment={'subject':'Fixture appointment '+run,'serviceId':service['id'],'contactId':contact['id'],'assignedTo':me['id'],'startTime':start.isoformat(),'status':'BOOKED'}
    booked=request('POST','/api/v1/platform/records/appointments',appointment,admin,expected=(201,));assert booked['endTime'];refs['appointmentId']=booked['id']
    request('POST','/api/v1/platform/records/appointments',appointment,admin,expected=(409,))
    request('PUT','/api/v1/platform/records/appointments/'+str(booked['id']),{'status':'CANCELLED'},admin)
    # Scoped declarative queries and current MCP transport operate without SQL/source evaluation.
    query={'module':module,'fields':['name','amount'],'filter':{'field':'status','operator':'EQ','value':'DONE'}}
    queried=request('POST','/api/v1/platform/developer/query',query,sales);assert queried['totalElements']==1 and 'status' not in queried['content'][0]
    protocol='2026-07-28';params={'name':'crm.query','arguments':query,'_meta':{'io.modelcontextprotocol/protocolVersion':protocol,'io.modelcontextprotocol/clientCapabilities':{},'io.modelcontextprotocol/clientInfo':{'name':'UniQ acceptance','version':'1'}}}
    rpc=request('POST','/api/v1/platform/developer/mcp',{'jsonrpc':'2.0','id':run,'method':'tools/call','params':params},sales,headers={'Accept':'application/json, text/event-stream','MCP-Protocol-Version':protocol,'Mcp-Method':'tools/call','Mcp-Name':'crm.query','Origin':'http://localhost:5173'});assert rpc['result']['isError'] is False and rpc['result']['structuredContent']['totalElements']==1
    # Built-ins disclose provenance and data sufficiency. Sandbox AI never invents generated text.
    summary=request('POST','/api/v1/platform/intelligence/summary',{'module':'leads','recordId':lead},sales);assert summary['engine']=='record-template-v1' and summary['source']['id']==lead
    extracted=request('POST','/api/v1/platform/intelligence/extract',{'text':'Call +91 98765 43210 or email fixture@example.invalid.'},sales);assert extracted['reviewRequired'] and extracted['candidates']['emails']==['fixture@example.invalid']
    request('PUT','/api/v1/integrations/connections/LLM',{'enabled':True,'mode':'SANDBOX'},admin)
    assistance={'task':'REWRITE','text':'Follow up on the quotation.'};headers={'Idempotency-Key':'ai-fixture-'+run}
    receipt=request('POST','/api/v1/platform/intelligence/assist',assistance,sales,headers=headers);assert receipt['status']=='SANDBOX_VALIDATED' and receipt['text'] is None and receipt['inputTokens']==0
    replay=request('POST','/api/v1/platform/intelligence/assist',assistance,sales,headers=headers);assert replay['id']==receipt['id'];refs['aiReceiptId']=receipt['id']
    request('POST','/api/v1/platform/intelligence/assist',dict(assistance,text='Different input'),sales,headers=headers,expected=(409,))
    # Numeric resource bounds reject exponential payloads before expanding/re-encoding them.
    request('POST',base,None,sales,expected=(400,),raw=b'{"name":"Bad number","amount":1e2147483647}')
    result={'runId':run,'timestamp':datetime.now(timezone.utc).isoformat(),'status':'PASS','database':'isolated restored MySQL 8.0 test schemas','checks':checks,'references':refs,'limits':['No original CRM or Zoho data changed.','Provider assistance validated in sandbox with no live requests.','Custom schemas do not imply custom-field support in core services or imports.']}
    output=Path(args.evidence);output.parent.mkdir(parents=True,exist_ok=True);output.write_text(json.dumps(result,indent=2)+'\n')
    print(f'PASS: {len(checks)} gateway requests; evidence {output}')

if __name__=='__main__':main()
