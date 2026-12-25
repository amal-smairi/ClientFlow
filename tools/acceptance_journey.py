#!/usr/bin/env python3
"""Exercise the real gateway against an explicitly isolated acceptance company."""
import argparse
from datetime import datetime, timezone
from decimal import Decimal
import json
from pathlib import Path
import secrets
import urllib.error
import urllib.request
import uuid

ROOT=Path(__file__).resolve().parents[1]

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base",default="http://127.0.0.1:18080")
    parser.add_argument("--fixture",default=str(ROOT/".runtime/uniq_acceptance/browser-fixture.json"))
    parser.add_argument("--evidence",default=str(ROOT/"docs/implementation/evidence/core-journey.json"))
    args=parser.parse_args()
    if not args.base.startswith("http://127.0.0.1:18"):
        parser.error("This fixture runner accepts only the isolated localhost test-stack ports.")
    fixture=json.loads(Path(args.fixture).read_text());run=uuid.uuid4().hex[:10];checks=[];refs={}

    def request(method,path,body=None,token=None,expected=(200,),headers=None):
        fields={"Content-Type":"application/json",**(headers or {})}
        if token:fields["Authorization"]="Bearer "+token
        data=json.dumps(body).encode() if body is not None else None
        req=urllib.request.Request(args.base+path,data=data,headers=fields,method=method)
        try:
            with urllib.request.urlopen(req,timeout=30) as response:
                status=response.status;raw=response.read();kind=response.headers.get("Content-Type","")
        except urllib.error.HTTPError as error:
            status=error.code;raw=error.read();kind=error.headers.get("Content-Type","")
        result=json.loads(raw) if raw and "json" in kind else raw.decode(errors="replace")
        if status not in expected:raise AssertionError(f"{method} {path}: expected {expected}, got {status}: {result}")
        checks.append({"method":method,"path":path,"status":status})
        return result

    def login(user,password):return request("POST","/api/auth/login",{"username":user,"password":password})["token"]
    admin=login(fixture["username"],fixture["password"])
    assert request("GET","/api/auth/bootstrap")["registrationOpen"] is False
    company=request("GET","/api/v1/platform/organization",token=admin)
    assert company["onboardingCompleted"] is True,"Complete the fixture onboarding before the journey."
    assert company["name"]=="UniQ Acceptance Fixtures"
    assert company["sampleDataState"]=="NOT_REQUESTED","This journey never opts in to sample records."
    username="sales_"+run;password=secrets.token_urlsafe(18)
    request("POST","/api/auth/register",{"username":username,"password":password,"email":username+"@uniq-acceptance.invalid","fullName":"Fixture Sales","role":"ROLE_SALES"},admin,expected=(201,))
    sales=login(username,password)
    request("PUT","/api/auth/users/1/role",{"role":"ROLE_ADMIN"},sales,expected=(403,))
    lead=request("POST","/api/v1/leads",{"firstName":"Asha","lastName":"Fixture "+run,"company":"Fixture Components "+run,"email":"asha-"+run+"@uniq-acceptance.invalid","status":"QUALIFIED","source":"Acceptance fixture"},sales,expected=(201,))
    refs["leadId"]=lead["id"]
    request("GET",f"/api/v1/leads/{lead['id']}",token=sales)
    payload={"createDeal":True,"deal":{"title":"Fixture opportunity "+run,"value":312.50,"currency":"INR","stage":"NEW","expectedCloseDate":"2026-12-31"}}
    key="acceptance-convert-"+run
    converted=request("POST",f"/api/v1/leads/{lead['id']}/convert",payload,sales,headers={"Idempotency-Key":key})
    assert converted["status"]=="COMPLETE",converted
    again=request("POST",f"/api/v1/leads/{lead['id']}/convert",payload,sales,headers={"Idempotency-Key":key})
    assert (again["contactId"],again["accountId"],again["dealId"])==(converted["contactId"],converted["accountId"],converted["dealId"])
    refs.update({field:converted[field] for field in ("contactId","accountId","dealId")})
    task=request("POST","/api/v1/tasks",{"subject":"Fixture follow-up "+run,"status":"NOT_STARTED","priority":"HIGH","customerId":converted["contactId"],"dueDate":"2026-12-01"},sales,expected=(201,))
    request("PUT",f"/api/v1/tasks/{task['id']}",{"status":"COMPLETED"},sales)
    request("POST",f"/api/v1/leads/{lead['id']}/notes",{"content":"Acceptance fixture note"},sales,expected=(201,))
    request("GET",f"/api/v1/leads/{lead['id']}/timeline",token=sales)
    request("PUT",f"/api/v1/deals/{converted['dealId']}",{"stage":"CLOSED_WON"},sales)
    deal=request("GET",f"/api/v1/deals/{converted['dealId']}",token=sales)
    assert deal["stage"]=="CLOSED_WON" and deal["probability"]==100
    product=request("POST","/api/v1/platform/records/products",{"name":"Fixture Product "+run,"code":"FIX-"+run,"unitPrice":100,"quantityInStock":10,"active":True},admin,expected=(201,))
    quote=request("POST","/api/v1/platform/records/quotes",{"subject":"Fixture Quote "+run,"status":"DRAFT","currency":"INR","contactId":converted["contactId"],"accountId":converted["accountId"],"dealId":converted["dealId"],"lineItems":[{"productId":product["id"],"quantity":2,"listPrice":100,"discountPercent":10,"taxPercent":18}]},admin,expected=(201,))
    assert Decimal(str(quote["grandTotal"]))==Decimal("212.40")
    order=request("POST",f"/api/v1/platform/records/quotes/{quote['id']}/convert",{"targetModule":"sales-orders"},admin)
    same=request("POST",f"/api/v1/platform/records/quotes/{quote['id']}/convert",{"targetModule":"sales-orders"},admin)
    assert same["id"]==order["id"]
    invoice=request("POST",f"/api/v1/platform/records/sales-orders/{order['id']}/convert",{"targetModule":"invoices"},admin)
    assert Decimal(str(invoice["grandTotal"]))==Decimal("212.40")
    order["status"]="FULFILLED"
    request("PUT",f"/api/v1/platform/records/sales-orders/{order['id']}",order,admin)
    stock=request("GET",f"/api/v1/platform/records/products/{product['id']}",token=admin)
    assert Decimal(str(stock["quantityInStock"]))==Decimal(8)
    request("PUT",f"/api/v1/platform/records/sales-orders/{order['id']}",order,admin,expected=(400,409))
    request("POST","/api/v1/platform/records/quotes",{"subject":"Invalid percentage","status":"DRAFT","currency":"INR","lineItems":[{"productId":product["id"],"quantity":1,"listPrice":100,"discountPercent":101}]},admin,expected=(400,))
    request("GET",f"/api/v1/platform/records/invoices/{invoice['id']}",token=admin)
    refs.update(productId=product["id"],quoteId=quote["id"],orderId=order["id"],invoiceId=invoice["id"],taskId=task["id"])
    result={"runId":run,"timestamp":datetime.now(timezone.utc).isoformat(),"database":"isolated MySQL 8.0 test schemas","status":"PASS","journey":"onboarding -> lead -> conversion -> follow-up -> won deal -> quote -> order -> invoice","checks":checks,"references":refs,"limits":["No existing company databases or Zoho records were changed.","External delivery is not exercised by this core journey."]}
    output=Path(args.evidence);output.parent.mkdir(parents=True,exist_ok=True);output.write_text(json.dumps(result,indent=2)+"\n")
    print(f"PASS: {len(checks)} gateway requests; evidence {output}")

if __name__=="__main__":main()
