package com.crm.customer.dto;
import java.util.Map;
@lombok.Data
public class LeadConversionRequest {
 private Long accountId;
 private Long contactId;
 private boolean createDeal;
 private Map<String,Object> deal;
 public Map<String,Object> getDeal(){return deal==null?null:new java.util.LinkedHashMap<>(deal);}
 public void setDeal(Map<String,Object> value){deal=value==null?null:new java.util.LinkedHashMap<>(value);}
 private Long ownerId;
}
