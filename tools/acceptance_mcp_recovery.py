#!/usr/bin/env python3
"""Simulate one lost create acknowledgement in a private MySQL MCP fixture."""
import argparse
from datetime import datetime,timezone
import json
from pathlib import Path
import re
import subprocess
import urllib.error
import urllib.parse
import urllib.request
import uuid

ROOT=Path(__file__).resolve().parents[1]
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--fixture',default=str(ROOT/'.runtime/uniq_test_r_uniq_acceptance/browser-fixture.json'))
    parser.add_argument('--defaults-file',default=str(ROOT/'.runtime/uniq_test_r_uniq_acceptance/mysql-client.cnf'))
    parser.add_argument('--mysql',default='/opt/homebrew/opt/mysql@8.0/bin/mysql')
    args=parser.parse_args();fixture=json.loads(Path(args.fixture).read_text());run=uuid.uuid4().hex[:10];base='http://127.0.0.1:18080';checks=[]
    def request(method,path,body=None,token=None,headers=None):
        h={'Content-Type':'application/json',**(headers or {})}
        if token:h['Authorization']='Bearer '+token
        data=json.dumps(body).encode() if body is not None else None
        try:
            with urllib.request.urlopen(urllib.request.Request(base+path,data=data,headers=h,method=method),timeout=30) as response:status=response.status;value=json.loads(response.read())
        except urllib.error.HTTPError as error:raise AssertionError(f'{method} {path} failed HTTP{error.code}; sensitive bodies withheld.') from None
        checks.append({'method':method,'path':path,'status':status});return value
    token=request('POST','/api/auth/login',{'username':fixture['username'],'password':fixture['password']})['token'];me=request('GET','/api/auth/me',token=token);settings='/api/v1/platform/developer/settings';before=request('GET',settings,token=token)
    request('PUT',settings,{'enabled':True,'mutationsEnabled':True,'rowVersion':before['rowVersion']},token)
    operation=None
    try:
        data={'firstName':'MCP recovery','lastName':run,'email':'mcp-'+run+'@uniq-acceptance.invalid','status':'NEW'};arguments={'module':'leads','data':data,'idempotencyKey':'mcp-recovery-'+run};protocol='2026-07-28'
        envelope={'jsonrpc':'2.0','id':run,'method':'tools/call','params':{'name':'crm.create_record','arguments':arguments,'_meta':{'io.modelcontextprotocol/protocolVersion':protocol,'io.modelcontextprotocol/clientCapabilities':{},'io.modelcontextprotocol/clientInfo':{'name':'Recovery fixture','version':'1'}}}}
        headers={'Accept':'application/json, text/event-stream','MCP-Protocol-Version':protocol,'Mcp-Method':'tools/call','Mcp-Name':'crm.create_record','Origin':'http://localhost:5173'}
        def create():
            result=request('POST','/api/v1/platform/developer/mcp',envelope,token,headers)
            assert not result['result']['isError'],result['result'].get('content')
            return result['result']['structuredContent']
        first=create();operation=first['operationId'];company=me['companyId'];assert re.fullmatch('[a-f0-9-]{36}',operation) and re.fullmatch('[A-Za-z0-9-]{1,36}',company)
        # Only this newly-created, uniquely named test receipt is changed. The
        # canonical source row/creation receipt stay committed, emulating a lost ack.
        sql="UPDATE developer_mutations SET status='PENDING',record_id=NULL,error_code='SIMULATED_ACK_LOSS',updated_at=UTC_TIMESTAMP(6)-INTERVAL 1 MINUTE WHERE id='"+operation+"' AND company_id='"+company+"' AND request_key='mcp-recovery-"+run+"'; SELECT ROW_COUNT();"
        cmd=[args.mysql,'--defaults-file='+str(Path(args.defaults_file).resolve()),'--batch','--skip-column-names','--database=uniq_test_r_uniq_acceptance_platform','--execute',sql]
        changed=subprocess.check_output(cmd,text=True).strip();assert changed=='1','The fixture receipt was not uniquely selected.'
        recovered=create();assert recovered['id']==first['id'] and recovered['status']=='COMPLETE'
        query=urllib.parse.urlencode({'filter':json.dumps({'field':'email','operator':'EQ','value':data['email']})});rows=request('GET','/api/v1/leads?'+query,token=token);assert rows['totalElements']==1
        final=request('GET','/api/v1/platform/developer/operations/'+operation,token=token);assert final['status']=='COMPLETE'
    finally:
        current=request('GET',settings,token=token);request('PUT',settings,{'enabled':before['enabled'],'mutationsEnabled':before['mutationsEnabled'],'rowVersion':current['rowVersion']},token)
    evidence={'runId':run,'timestamp':datetime.now(timezone.utc).isoformat(),'status':'PASS','database':'isolated MySQL test schemas','scenario':'Committed source create with simulated lost acknowledgement; same-key MCP retry recovers exactly one source record.','operationId':operation,'checks':checks,'limits':['Fault injection changes only the private fixture receipt, not existing CRM data.','Developer settings are restored after the check.']}
    path=ROOT/'docs/implementation/evidence/mcp-recovery-journey.json';path.write_text(json.dumps(evidence,indent=2)+'\n');print(f'PASS: {len(checks)} gateway requests; exact source creation recovered once; evidence {path}')
if __name__=='__main__':main()
