package com.crm.customer.service;

import com.crm.common.api.ApiException;
import com.crm.common.events.DomainEvents;
import com.crm.common.records.JpaRecords;
import com.crm.common.records.ModuleCatalog;
import com.crm.common.security.ActorContext;
import com.crm.customer.dto.LeadConversionRequest;
import com.crm.customer.entity.*;
import com.crm.customer.repository.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.persistence.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;

/** Local, committed steps of the conversion saga. No remote call holds a DB lock. */
@Service
@Transactional
public class ConversionTransactions {
 @PersistenceContext private EntityManager em;
 @Autowired private LeadRepository leads;
 @Autowired private LeadConversionJobRepository jobs;
 @Autowired private CustomerRecords records;
 @Autowired private DomainEvents events;
 @Autowired private ObjectMapper json;

 public Map<String,Object> prepare(long leadId,String key,LeadConversionRequest request) {
  ActorContext.requirePermission("WRITE_CUSTOMERS");
  if(key==null||!key.matches("[A-Za-z0-9:_.-]{8,100}"))throw ApiException.invalid("Supply an Idempotency-Key with 8 to 100 letters, digits, colons, dots, underscores or hyphens.");
  String company=ActorContext.current().getCompanyId();
  Lead lead=leads.findLocked(leadId).orElseThrow(ApiException::notFound);
  if(lead.isDeleted()||!company.equals(lead.getCompanyId()))throw ApiException.notFound();
  records.find("leads",leadId);new JpaRecords<>(em,Lead.class,ModuleCatalog.get("leads")).writable(lead);requireWrite("leads","status");
  long owner=request.getOwnerId()==null?ActorContext.current().getUserId():request.getOwnerId();LeadConversionJob prior=jobs.findByCompanyIdAndLeadId(company,leadId).orElse(null);if(prior==null||!Long.valueOf(owner).equals(prior.getOwnerId()))records.validateOwner(owner);
  Map<String,Object> values=new TreeMap<>();values.put("accountId",request.getAccountId());values.put("contactId",request.getContactId());values.put("createDeal",request.isCreateDeal());values.put("ownerId",owner);
  Map<String,Object> deal=new TreeMap<>();
  if(request.isCreateDeal()) {
   ActorContext.requirePermission("WRITE_DEALS");
   if(request.getDeal()!=null)for(String field:Arrays.asList("title","value","stage","expectedCloseDate","pipelineId","currency","description"))if(request.getDeal().containsKey(field))deal.put(field,request.getDeal().get(field));
   if(!deal.containsKey("title")){requireRead("leads","firstName",lead.getFirstName());requireRead("leads","lastName",lead.getLastName());deal.put("title",lead.getFirstName()+" "+lead.getLastName()+" opportunity");}
   for(Map.Entry<String,Object> entry:deal.entrySet())if(entry.getValue()!=null)requireWrite("deals",entry.getKey());
   deal.putIfAbsent("stage","NEW");
   if(!deal.containsKey("value")||deal.get("value")==null)throw ApiException.invalid("A deal value is required.");
   BigDecimal amount=(BigDecimal)JpaRecords.convert(BigDecimal.class,deal.get("value"));if(amount.signum()<0)throw ApiException.invalid("Deal value cannot be negative.");deal.put("value",amount.stripTrailingZeros());
   if(deal.get("expectedCloseDate")==null)throw ApiException.invalid("An expected close date is required.");
   deal.put("expectedCloseDate",JpaRecords.convert(LocalDate.class,deal.get("expectedCloseDate")).toString());
   if(Objects.toString(deal.get("title"),"").trim().isEmpty()||deal.get("title").toString().length()>200)throw ApiException.invalid("A deal title must contain 1 to 200 characters.");
  }
  values.put("deal",deal);String encoded=encode(values),hash=hash(encoded);
  LeadConversionJob sameKey=jobs.findByCompanyIdAndIdempotencyKey(company,key).orElse(null);
  if(sameKey!=null&&!sameKey.getLeadId().equals(leadId))throw conflict("This request key belongs to another lead.");
  LeadConversionJob job=prior;
  if(job!=null) {
   if(!job.getIdempotencyKey().equals(key)||!job.getRequestHash().equals(hash))throw conflict("A conversion already exists. Retry its original request and key.");
   if("COMPLETE".equals(job.getStatus()))return state(job,false);
   if("IN_PROGRESS".equals(job.getStatus())&&job.getAttemptedAt()!=null&&job.getAttemptedAt().isAfter(LocalDateTime.now(ZoneOffset.UTC).minusSeconds(30)))return state(job,false);
   job.setStatus("IN_PROGRESS");job.setError(null);job.setAttemptedAt(LocalDateTime.now(ZoneOffset.UTC));job.setUpdatedAt(job.getAttemptedAt());return state(job,true);
  }
  if(lead.isConverted())throw conflict("This lead was already converted. Review its linked contact.");
  Long accountId=request.getAccountId();
  if(accountId!=null)records.find("accounts",accountId);
  if(request.getContactId()!=null) {
   Customer contact=(Customer)records.find("contacts",request.getContactId());requireRead("contacts","accountId",contact.getAccountId());
   if(accountId!=null&&contact.getAccountId()!=null&&!accountId.equals(contact.getAccountId()))throw ApiException.invalid("The selected contact belongs to a different account.");
   if(accountId==null)accountId=contact.getAccountId();if(accountId!=null)records.find("accounts",accountId);
  }
  if(accountId==null&&lead.getCompany()!=null&&!lead.getCompany().trim().isEmpty()) {
   requireRead("leads","company",lead.getCompany());List<Account> matches=em.createQuery("select a from Account a where a.companyId=:company and a.name=:name and a.isDeleted=false",Account.class).setParameter("company",company).setParameter("name",lead.getCompany().trim()).getResultList();
   if(matches.size()>1)throw ApiException.invalid("Several accounts match this company. Select one explicitly.");
   if(matches.size()==1){accountId=matches.get(0).getId();records.find("accounts",accountId);}
   else {Map<String,Object> account=new LinkedHashMap<>();copy(account,"accounts","name","leads","company",lead.getCompany().trim());putOwner("accounts",account,owner);copy(account,"accounts","website","leads","website",lead.getWebsite());copy(account,"accounts","industry","leads","industry",lead.getIndustry());copy(account,"accounts","annualRevenue","leads","annualRevenue",lead.getAnnualRevenue());accountId=((Account)records.create("accounts",account)).getId();}
  }
  Long contactId=request.getContactId();
  if(contactId==null) {
   Map<String,Object> contact=new LinkedHashMap<>();copy(contact,"contacts","firstName","leads","firstName",lead.getFirstName());copy(contact,"contacts","lastName","leads","lastName",lead.getLastName());copy(contact,"contacts","email","leads","email",lead.getEmail());copy(contact,"contacts","phone","leads","phone",lead.getPhone());copy(contact,"contacts","jobTitle","leads","title",lead.getTitle());copy(contact,"contacts","source","leads","source",lead.getSource());if(accountId!=null)requireWrite("contacts","accountId");contact.put("accountId",accountId);putOwner("contacts",contact,owner);contact.put("status","ACTIVE");contactId=((Customer)records.create("contacts",contact)).getId();
  } else {
   Customer contact=(Customer)records.find("contacts",contactId);
   if(contact.getAccountId()==null&&accountId!=null)records.update("contacts",contactId,Collections.singletonMap("accountId",accountId));
  }
  job=new LeadConversionJob();job.setCompanyId(company);job.setLeadId(leadId);job.setIdempotencyKey(key);job.setRequestHash(hash);job.setRequestJson(encoded);job.setOwnerId(owner);job.setAccountId(accountId);job.setContactId(contactId);job.setStatus("IN_PROGRESS");job.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));job.setUpdatedAt(job.getCreatedAt());job.setAttemptedAt(job.getCreatedAt());em.persist(job);em.flush();return state(job,true);
 }
 private Map<String,Object> state(LeadConversionJob job,boolean dispatch) {
  Map<String,Object> result=new LinkedHashMap<>();result.put("id",job.getId());result.put("dispatch",dispatch);
  Map<String,Object> request=decode(job.getRequestJson());result.put("createDeal",request.get("createDeal"));
  Map<String,Object> deal=new LinkedHashMap<>((Map<String,Object>)request.get("deal"));if(Boolean.TRUE.equals(request.get("createDeal"))){requireWrite("deals","customerId");if(job.getAccountId()!=null)requireWrite("deals","accountId");}deal.put("customerId",job.getContactId());deal.put("accountId",job.getAccountId());putOwner("deals",deal,job.getOwnerId());result.put("deal",deal);return result;
 }
 public Map<String,Object> complete(long operationId,Long dealId) {
  LeadConversionJob job=locked(operationId);if("COMPLETE".equals(job.getStatus()))return response(job);
  Lead lead=leads.findLocked(job.getLeadId()).orElseThrow(ApiException::notFound);
  lead.setConverted(true);lead.setStatus(Lead.LeadStatus.CONVERTED);lead.setConvertedCustomerId(job.getContactId());lead.setConvertedAccountId(job.getAccountId());lead.setConvertedDealId(dealId);
  job.setDealId(dealId);job.setStatus("COMPLETE");job.setError(null);job.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
  records.history(lead,"STATUS",null,"CONVERTED");events.publish("leads",lead.getId(),"CONVERTED",response(job));return response(job);
 }
 public Map<String,Object> failed(long id) {LeadConversionJob job=locked(id);if(!"COMPLETE".equals(job.getStatus())){job.setStatus("FAILED");job.setError("The deal could not be confirmed. Retry the same request and key; existing account and contact records will be reused.");job.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));}return response(job);}
 @Transactional(readOnly=true) public Map<String,Object> result(long id) {LeadConversionJob job=jobs.findById(id).orElseThrow(ApiException::notFound);check(job);return response(job);}
 private LeadConversionJob locked(long id){LeadConversionJob job=jobs.findLocked(id).orElseThrow(ApiException::notFound);check(job);return job;}
 private void check(LeadConversionJob job){if(!ActorContext.current().getCompanyId().equals(job.getCompanyId()))throw ApiException.notFound();ActorContext.requirePermission("READ_CUSTOMERS");records.find("leads",job.getLeadId());}
 @Transactional(readOnly=true) public Map<String,Object> byLead(long leadId){records.find("leads",leadId);LeadConversionJob job=jobs.findByCompanyIdAndLeadId(ActorContext.current().getCompanyId(),leadId).orElseThrow(ApiException::notFound);return response(job);}
 @Transactional(readOnly=true) public Map<String,Object> retryRequest(long id){LeadConversionJob job=jobs.findById(id).orElseThrow(ApiException::notFound);check(job);Map<String,Object> result=new LinkedHashMap<>();result.put("leadId",job.getLeadId());result.put("key",job.getIdempotencyKey());result.put("request",decode(job.getRequestJson()));return result;}
 private void copy(Map<String,Object> target,String targetModule,String targetField,String sourceModule,String sourceField,Object value){if(value!=null){requireRead(sourceModule,sourceField,value);requireWrite(targetModule,targetField);target.put(targetField,value);}}
 private void putOwner(String module,Map<String,Object> values,long owner){if(owner!=ActorContext.current().getUserId()||ActorContext.current().canWriteField(module,"assignedTo"))values.put("assignedTo",owner);}
 private void requireRead(String module,String field,Object value){if(value!=null&&!ActorContext.current().canReadField(module,field))throw new ApiException(403,"CONVERSION_FIELD_FORBIDDEN","This conversion copies a field that your profile cannot read.");}
 private void requireWrite(String module,String field){if(!ActorContext.current().canWriteField(module,field))throw new ApiException(403,"CONVERSION_FIELD_FORBIDDEN","This conversion changes a field that your profile cannot write.");}
 private Map<String,Object> response(LeadConversionJob job){Map<String,Object> result=new LinkedHashMap<>();result.put("operationId",job.getId());result.put("status",job.getStatus());result.put("accountId",job.getAccountId());result.put("contactId",job.getContactId());result.put("dealId",job.getDealId());if(job.getError()!=null)result.put("error",job.getError());return result;}
 private ApiException conflict(String message){return new ApiException(409,"CONVERSION_CONFLICT",message);}
 private String encode(Object value){try{return json.writeValueAsString(value);}catch(JsonProcessingException e){throw ApiException.invalid("The conversion request cannot be encoded.");}}
 private Map<String,Object> decode(String value){try{return json.readValue(value,new TypeReference<Map<String,Object>>(){});}catch(JsonProcessingException e){throw new IllegalStateException("Stored conversion request is invalid",e);}}
 private String hash(String value){try{byte[] digest=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));StringBuilder result=new StringBuilder();for(byte b:digest)result.append(String.format("%02x",b&255));return result.toString();}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
}
