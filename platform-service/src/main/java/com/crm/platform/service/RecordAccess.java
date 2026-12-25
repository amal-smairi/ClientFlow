package com.crm.platform.service;
import com.crm.common.api.*;import com.crm.common.records.*;import com.crm.common.security.*;import org.springframework.core.env.Environment;import org.springframework.http.*;import org.springframework.http.client.SimpleClientHttpRequestFactory;import org.springframework.stereotype.Service;import org.springframework.web.client.*;import java.util.*;
@Service @edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed collaborators are intentionally retained for dependency injection.")
public class RecordAccess {
 private final PlatformRecords records;private final RestTemplate client;private final String gateway;private final com.crm.common.records.ModuleResolver modules;
 public RecordAccess(PlatformRecords records,Environment env,com.crm.common.records.ModuleResolver modules){this.modules=modules;this.records=records;SimpleClientHttpRequestFactory f=new SimpleClientHttpRequestFactory();f.setConnectTimeout(3000);f.setReadTimeout(5000);client=new RestTemplate(f);gateway=env.getProperty("CRM_GATEWAY_URL","http://localhost:8080");}
 @SuppressWarnings("unchecked") public Map<String,Object> require(String module,long id,boolean write){
 ModuleDefinition d=modules.get(module);Actor actor=ActorContext.current();ActorContext.requirePermission((write?"WRITE_":"READ_")+d.getPermission());Map<String,Object> record;
 if(d.getApiPath().startsWith("/api/v1/platform/records/")&&!ModuleCatalog.isInventory(module))record=records.get(module,id);
 else{HttpHeaders h=new HttpHeaders();h.setBearerAuth(actor.getBearerToken());try{record=client.exchange(gateway+d.getApiPath()+"/"+id,HttpMethod.GET,new HttpEntity<>(h),Map.class).getBody();}catch(HttpClientErrorException e){if(e.getStatusCode()==HttpStatus.NOT_FOUND||e.getStatusCode()==HttpStatus.FORBIDDEN)throw ApiException.notFound();throw new ApiException(503,"RECORD_UNAVAILABLE","The related record is temporarily unavailable.");}catch(RestClientException e){throw new ApiException(503,"RECORD_UNAVAILABLE","The related record is temporarily unavailable.");}}
 if(record==null)throw ApiException.notFound();Object company=record.get("companyId");if(company==null||!actor.getCompanyId().equals(company.toString()))throw ApiException.notFound();
 if(write){
 if(d.getApiPath().startsWith("/api/v1/platform/records/")&&!ModuleCatalog.isInventory(module))records.store().entity(module,id,true);
 else{HttpHeaders h=new HttpHeaders();h.setBearerAuth(actor.getBearerToken());try{Map<?,?> rights=client.exchange(gateway+d.getApiPath()+"/"+id+"/access",HttpMethod.GET,new HttpEntity<>(h),Map.class).getBody();if(rights==null||!Boolean.TRUE.equals(rights.get("canWrite")))throw ApiException.forbidden();}catch(HttpStatusCodeException e){throw new ApiException(e.getRawStatusCode(),"RECORD_ACCESS_REJECTED","You cannot modify this record.");}catch(RestClientException e){throw new ApiException(503,"RECORD_UNAVAILABLE","Record access could not be checked.");}}
 }

 return record;
 }
}
