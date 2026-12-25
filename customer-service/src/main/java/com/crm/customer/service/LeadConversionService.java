package com.crm.customer.service;
import java.util.*;
import com.crm.customer.client.SalesConversionClient;
import com.crm.customer.dto.LeadConversionRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
@Service
public class LeadConversionService {
 @Autowired private ConversionTransactions transactions;
 @Autowired private SalesConversionClient sales;
 @Autowired private com.fasterxml.jackson.databind.ObjectMapper json;
 public Map<String,Object> retry(long operationId){Map<String,Object> original=transactions.retryRequest(operationId);return convert(((Number)original.get("leadId")).longValue(),original.get("key").toString(),json.convertValue(original.get("request"),LeadConversionRequest.class));}
 @SuppressWarnings("unchecked") public Map<String,Object> convert(long leadId,String key,LeadConversionRequest request) {
  Map<String,Object> prepared=transactions.prepare(leadId,key,request);long id=((Number)prepared.get("id")).longValue();
  if(!Boolean.TRUE.equals(prepared.get("dispatch")))return transactions.result(id);
  Long dealId=null;
  if(Boolean.TRUE.equals(prepared.get("createDeal"))) {
   try {Map<String,Object> response=sales.createDeal("lead-conversion:"+id,(Map<String,Object>)prepared.get("deal"));Object value=response.get("id");if(!(value instanceof Number))return transactions.failed(id);dealId=((Number)value).longValue();}
   catch(RuntimeException e){return transactions.failed(id);}
  }
  return transactions.complete(id,dealId);
 }
}
