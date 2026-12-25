package com.crm.platform.service;

import com.crm.common.api.*;
import com.crm.common.records.ModuleDefinition;
import com.crm.common.security.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.BooleanSupplier;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;

/** Only first-party record creation using fresh, exact-scoped publisher delegation. */
@Component
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed identity, JSON and validation collaborators are retained intentionally.")
public class WebformRemote {
 private final ObjectMapper json;private final SystemDelegation system;private final ActorVerifier verifier;private final WebformDefinitionValidator validator;
 private final RestTemplate http;private final String gateway,auth;
 public WebformRemote(ObjectMapper json,SystemDelegation system,ActorVerifier verifier,WebformDefinitionValidator validator,Environment environment){this.json=json;this.system=system;this.verifier=verifier;this.validator=validator;gateway=environment.getProperty("CRM_GATEWAY_URL","http://localhost:8080").replaceAll("/$","");auth=environment.getProperty("AUTH_SERVICE_URL",environment.getProperty("crm.auth.url","http://localhost:8081")).replaceAll("/$","");SimpleClientHttpRequestFactory factory=new SimpleClientHttpRequestFactory();factory.setConnectTimeout(3000);factory.setReadTimeout(8000);http=new RestTemplate(factory);http.setErrorHandler(new ResponseErrorHandler(){public boolean hasError(org.springframework.http.client.ClientHttpResponse response){return false;}public void handleError(org.springframework.http.client.ClientHttpResponse response){}});}

 public <T>T publisher(Map<String,Object> publication,Callable<T> work){
  String company=publication.get("company_id").toString(),path=publication.get("api_path").toString();long publisher=((Number)publication.get("publisher_id")).longValue();
  if(!path.matches("/api/v1/(leads|contacts|tickets)"))throw failure(WebformFailure.Kind.BLOCKED,"TARGET_CHANGED","The original form target is no longer available.");
  Map<String,Object> result=system.call(company,()->request(HttpMethod.POST,auth+"/api/auth/internal/delegations",map("companyId",company,"userId",publisher,"method","POST","path",path),ActorContext.current().getBearerToken(),null));
  if(!(result.get("token") instanceof String)||result.get("token").toString().isEmpty())throw failure(WebformFailure.Kind.TRANSIENT,"AUTH_UNAVAILABLE","The publisher's current access could not be checked.");
  Actor actor;
  try{actor=verifier.verify(result.get("token").toString());}catch(ApiException error){throw failure(error.getStatus()==401||error.getStatus()==403?WebformFailure.Kind.BLOCKED:WebformFailure.Kind.TRANSIENT,"PUBLISHER_ACCESS_UNAVAILABLE","The publisher's current access could not be confirmed.");}
  ModuleDefinition target=validator.target(publication.get("target_module").toString());
  if(actor==null||actor.getUserId()!=publisher||!company.equals(actor.getCompanyId())||!actor.isAdmin()||!actor.can(target.getReadPermission())||!actor.can(target.getWritePermission())||!target.getApiPath().equals(path))throw failure(WebformFailure.Kind.BLOCKED,"PUBLISHER_ACCESS_REVOKED","The original publisher is no longer authorized to operate this public form.");
  try(ActorContext.Scope ignored=ActorContext.with(actor)){return work.call();}
  catch(WebformFailure error){throw error;}catch(ApiException error){throw failure(error.getStatus()==401||error.getStatus()==403?WebformFailure.Kind.BLOCKED:WebformFailure.Kind.PERMANENT,"FORM_CONFIGURATION_INVALID","The form or its target fields require administrator review.");}
  catch(Exception error){throw failure(WebformFailure.Kind.TRANSIENT,"FORM_OPERATION_UNCONFIRMED","The form operation could not be confirmed. Retain its receipt.");}
 }

 public long create(Map<String,Object> submission,BooleanSupplier beforeCreate){return publisher(submission,()->{
  Map<String,Object> snapshot=validator.decode(submission.get("snapshot_json").toString());Map<String,Object> values=validator.decode(submission.get("values_json").toString());Map<String,Object> original=validator.decode(submission.get("payload_json").toString());
  Map<String,Object> current=validator.sourcePayload(snapshot,values);if(!encode(new TreeMap<>(original)).equals(encode(new TreeMap<>(current))))throw failure(WebformFailure.Kind.BLOCKED,"TARGET_SCHEMA_CHANGED","The target schema changed. The immutable submission requires review.");
  if(!beforeCreate.getAsBoolean())throw failure(WebformFailure.Kind.BLOCKED,"FORM_DISABLED","The form is disabled or this submission is being recovered by another worker.");
  Map<String,Object> result=request(HttpMethod.POST,gateway+submission.get("api_path"),original,ActorContext.current().getBearerToken(),"webform:"+submission.get("id"));
  try{long id=new java.math.BigDecimal(Objects.toString(result.get("id"),"")).longValueExact();if(id<1)throw new ArithmeticException();return id;}catch(ArithmeticException|NumberFormatException error){throw failure(WebformFailure.Kind.TRANSIENT,"SOURCE_RESPONSE_INVALID","The created record could not be confirmed. Retrying retains the original key.");}
 });}

 private Map<String,Object> request(HttpMethod method,String url,Object body,String bearer,String key){
  if(bearer==null||bearer.isEmpty())throw failure(WebformFailure.Kind.BLOCKED,"PUBLISHER_ACCESS_REVOKED","A current publisher authorization is required.");
  try{return http.execute(URI.create(url),method,request->{request.getHeaders().setBearerAuth(bearer);request.getHeaders().setContentType(MediaType.APPLICATION_JSON);if(key!=null)request.getHeaders().set("Idempotency-Key",key);if(body!=null)request.getBody().write(encode(body).getBytes(StandardCharsets.UTF_8));},response->{
   int status=response.getRawStatusCode();if(status<200||status>=300){if(status==401||status==403)throw failure(WebformFailure.Kind.BLOCKED,"PUBLISHER_ACCESS_REVOKED","The original publisher's access no longer permits this operation.");if(status==408||status==409||status==429||status>=500)throw failure(WebformFailure.Kind.TRANSIENT,"SOURCE_UNAVAILABLE","The record operation could not be confirmed. Retrying retains the original key.");throw failure(WebformFailure.Kind.PERMANENT,"SOURCE_VALIDATION_FAILED","The submitted values or related configuration require administrator review.");}
   byte[] bytes=read(response.getBody(),65536);try{JsonPayload.validate(bytes,65536,32);Map<String,Object> result=json.readValue(bytes,new TypeReference<Map<String,Object>>(){});if(result==null)throw new IOException("Missing result");return result;}catch(IOException|ApiException malformed){throw failure(WebformFailure.Kind.TRANSIENT,"SOURCE_RESPONSE_INVALID","The record operation could not be confirmed. Retrying retains the original key.");}
  });}catch(WebformFailure error){throw error;}catch(RestClientException|IllegalArgumentException error){throw failure(WebformFailure.Kind.TRANSIENT,"SOURCE_UNAVAILABLE","The record operation could not be confirmed. Retrying retains the original key.");}
 }
 private byte[] read(InputStream input,int limit)throws IOException{ByteArrayOutputStream output=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int read;while((read=input.read(buffer))!=-1){if(output.size()+read>limit)throw failure(WebformFailure.Kind.TRANSIENT,"SOURCE_RESPONSE_INVALID","The record response exceeded its supported size.");output.write(buffer,0,read);}return output.toByteArray();}
 private String encode(Object value){try{return json.writeValueAsString(value);}catch(com.fasterxml.jackson.core.JsonProcessingException error){throw failure(WebformFailure.Kind.PERMANENT,"SUBMISSION_INVALID","The immutable submission could not be read.");}}
 private WebformFailure failure(WebformFailure.Kind kind,String code,String message){return new WebformFailure(kind,code,message);}
 private static Map<String,Object> map(Object... values){Map<String,Object> out=new LinkedHashMap<>();for(int i=0;i<values.length;i+=2)out.put(values[i].toString(),values[i+1]);return out;}
}
