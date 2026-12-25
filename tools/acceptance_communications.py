#!/usr/bin/env python3
"""Sandbox communication, cases, reports and Blueprint checks on the test gateway."""
import json
from pathlib import Path
import time
from datetime import datetime,timezone
import urllib.request,urllib.error
import uuid
ROOT=Path(__file__).resolve().parents[1]
base="http://127.0.0.1:18080"
fixture=json.loads((ROOT/".runtime/uniq_acceptance/browser-fixture.json").read_text())
refs=json.loads((ROOT/"docs/implementation/evidence/core-journey.json").read_text())["references"]
checks=[];run=uuid.uuid4().hex[:10]
def request(method,path,body=None,token=None,expected=(200,),key=None):
 headers={"Content-Type":"application/json"}
 if token:headers["Authorization"]="Bearer "+token
 if key:headers["Idempotency-Key"]=key
 req=urllib.request.Request(base+path,data=json.dumps(body).encode() if body is not None else None,headers=headers,method=method)
 try:
  with urllib.request.urlopen(req,timeout=20) as response:status=response.status;raw=response.read();kind=response.headers.get("Content-Type","")
 except urllib.error.HTTPError as error:status=error.code;raw=error.read();kind=error.headers.get("Content-Type","")
 result=json.loads(raw) if raw and "json" in kind else raw.decode(errors="replace")
 if status not in expected:raise AssertionError(f"{method} {path}: {status}: {result}")
 checks.append({"method":method,"path":path,"status":status});return result
def poll(path,token,done):
 deadline=time.monotonic()+45
 while time.monotonic()<deadline:
  value=request("GET",path,token=token)
  if done(value):return value
  time.sleep(2)
 raise AssertionError("The durable operation did not reach its acceptance state: "+path)
admin=request("POST","/api/auth/login",{"username":fixture["username"],"password":fixture["password"]})["token"]
connection=request("PUT","/api/v1/integrations/connections/SMTP",{"mode":"SANDBOX","enabled":True},admin)
assert connection["state"]=="SANDBOX_READY"
request("POST","/api/v1/integrations/connections/SMTP/test",{},admin)
campaign=request("POST","/api/v1/campaigns",{"name":"Acceptance campaign "+run,"type":"EMAIL","status":"DRAFT","budget":100},admin,expected=(201,))
request("PUT",f"/api/v1/campaigns/{campaign['id']}",{"status":"ACTIVE"},admin)
members=request("POST",f"/api/v1/campaigns/{campaign['id']}/members",{"module":"contacts","recordIds":[refs["contactId"]]},admin,expected=(201,))
assert len(members)==1
send=request("POST",f"/api/v1/campaigns/{campaign['id']}/send",{"subject":"Sandbox acceptance","body":"An isolated fixture; no external delivery."},admin,expected=(202,),key="campaign-"+run)
same=request("POST",f"/api/v1/campaigns/{campaign['id']}/send",{"subject":"Sandbox acceptance","body":"An isolated fixture; no external delivery."},admin,expected=(202,),key="campaign-"+run)
assert same["id"]==send["id"]
receipt=poll(f"/api/v1/campaigns/{campaign['id']}/runs/{send['id']}",admin,lambda value:value.get("counts",{}).get("SANDBOX_VALIDATED",0)==1)
assert receipt["counts"].get("SENT",0)==0
print("Campaign sandbox receipt verified.",flush=True)
message=request("POST","/api/v1/integrations/messages",{"to":"individual-"+run+"@uniq-acceptance.invalid","subject":"Sandbox message","body":"Isolated receipt check","referenceModule":"contacts","referenceId":refs["contactId"]},admin,expected=(202,),key="message-"+run)
delivered=poll(f"/api/v1/integrations/messages/{message['id']}",admin,lambda value:value.get("status")=="SANDBOX_VALIDATED")
assert delivered["deliveryId"] is not None
print("Individual message receipt verified.",flush=True)
case=request("POST","/api/v1/tickets",{"subject":"Fixture case "+run,"description":"Acceptance request","status":"OPEN","priority":"HIGH","customerId":refs["contactId"]},admin,expected=(201,))
request("POST",f"/api/v1/tickets/{case['id']}/responses",{"message":"Fixture response"},admin,expected=(200,201))
request("PUT",f"/api/v1/tickets/{case['id']}",{"status":"RESOLVED"},admin)
closed=request("PUT",f"/api/v1/tickets/{case['id']}",{"status":"CLOSED"},admin)
assert closed["resolvedAt"] and closed["slaDeadline"]
definition={"module":"deals","groupBy":["currency"],"aggregate":{"operation":"SUM","field":"value"},"timezone":"Asia/Kolkata"}
report=request("POST","/api/v1/analytics/reports",{"name":"Acceptance revenue "+run,"type":"SUMMARY","data":json.dumps(definition)},admin,expected=(200,201))
result=request("POST",f"/api/v1/analytics/reports/{report['id']}/run",{},admin)
assert result["sourceRecordCount"]>=1 and result["totalRows"]>=1
csv=request("GET",f"/api/v1/analytics/reports/{report['id']}/export",token=admin)
assert "INR" in csv
process=request("POST","/api/v1/workflows/processes",{"name":"Acceptance Blueprint "+run,"kind":"BLUEPRINT","module":"leads","definition":{"states":["New","Reviewed"],"initialState":"New","transitions":[{"key":"review","from":"New","to":"Reviewed","roles":["ROLE_ADMIN"]}]}},admin,expected=(201,))
published=request("POST",f"/api/v1/workflows/processes/{process['id']}/publish",{"version":process["version"]},admin)
instance=request("POST",f"/api/v1/workflows/processes/{process['id']}/instances",{"recordId":refs["leadId"],"idempotencyKey":"blueprint-"+run},admin,expected=(202,))
done=request("POST",f"/api/v1/workflows/instances/{instance['id']}/transition",{"key":"review","expectedVersion":instance["version"]},admin)
assert done["state"]=="Reviewed" and done["status"]=="COMPLETED"
assert request("GET",f"/api/v1/leads/{refs['leadId']}",token=admin)["status"]=="CONVERTED"
evidence={"status":"PASS","runId":run,"timestamp":datetime.now(timezone.utc).isoformat(),"database":"isolated MySQL","checks":checks,"references":{"campaignId":campaign["id"],"messageId":message["id"],"caseId":case["id"],"reportId":report["id"],"processId":process["id"],"instanceId":instance["id"]},"delivery":"SANDBOX_VALIDATED; no live external delivery"}
output=ROOT/"docs/implementation/evidence/communication-process-journey.json";output.write_text(json.dumps(evidence,indent=2)+"\n")
print(f"PASS: {len(checks)} gateway requests; evidence {output}")
