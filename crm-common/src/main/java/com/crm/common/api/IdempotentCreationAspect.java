package com.crm.common.api;
import com.crm.common.security.*;
import java.io.*;import java.security.*;import java.util.*;import javax.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;import org.aspectj.lang.annotation.*;
import org.springframework.beans.BeanWrapperImpl;import org.springframework.core.annotation.Order;import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;import org.springframework.transaction.PlatformTransactionManager;import org.springframework.transaction.support.TransactionTemplate;import org.springframework.web.context.request.*;

@Aspect @Order(100)
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed transaction and database collaborators are retained intentionally.")
public class IdempotentCreationAspect {
 private final JdbcTemplate jdbc;private final TransactionTemplate transaction;
 public IdempotentCreationAspect(JdbcTemplate jdbc,PlatformTransactionManager manager){this.jdbc=jdbc;transaction=new TransactionTemplate(manager);}
 @Around("@annotation(com.crm.common.api.IdempotentCreate)")
 public Object create(ProceedingJoinPoint call)throws Throwable {
  RequestAttributes attributes=RequestContextHolder.getRequestAttributes();if(!(attributes instanceof ServletRequestAttributes))return call.proceed();
  HttpServletRequest request=((ServletRequestAttributes)attributes).getRequest();String key=request.getHeader("Idempotency-Key");if(key==null||key.isEmpty())return call.proceed();
  if(!key.matches("[A-Za-z0-9][A-Za-z0-9:._/-]{0,127}"))throw ApiException.invalid("Invalid Idempotency-Key.");if(!"POST".equals(request.getMethod()))throw ApiException.invalid("Creation receipts apply only to POST requests.");
  Actor actor=ActorContext.current();String path=request.getRequestURI(),hash=hash(request);
  return transaction.execute(status->{
   List<Map<String,Object>> previous=jdbc.queryForList("SELECT request_hash,record_id FROM crm_creation_receipts WHERE company_id=? AND user_id=? AND request_path=? AND request_key=?",actor.getCompanyId(),actor.getUserId(),path,key);
   if(!previous.isEmpty()){Map<String,Object> receipt=previous.get(0);if(!hash.equals(receipt.get("request_hash")))throw new ApiException(409,"IDEMPOTENCY_REUSE","This request key was already used with different data.");if(!(receipt.get("record_id") instanceof Number))throw new ApiException(409,"CREATION_IN_PROGRESS","This creation is still in progress. Retry with the same request key.");throw new CreationReplay(((Number)receipt.get("record_id")).longValue());}
   jdbc.update("INSERT INTO crm_creation_receipts(company_id,user_id,request_path,request_key,request_hash,created_at) VALUES(?,?,?,?,?,CURRENT_TIMESTAMP)",actor.getCompanyId(),actor.getUserId(),path,key,hash);
   Object result;try{result=call.proceed();}catch(RuntimeException|Error e){throw e;}catch(Throwable e){throw new IllegalStateException("Record creation failed",e);}
   Object body=result instanceof ResponseEntity?((ResponseEntity<?>)result).getBody():result;Object id=body instanceof Map?((Map<?,?>)body).get("id"):body==null?null:new BeanWrapperImpl(body).getPropertyValue("id");if(!(id instanceof Number))throw new IllegalStateException("Record creation must return its generated ID.");
   jdbc.update("UPDATE crm_creation_receipts SET record_id=? WHERE company_id=? AND user_id=? AND request_path=? AND request_key=?",((Number)id).longValue(),actor.getCompanyId(),actor.getUserId(),path,key);return result;
  });
 }
 private String hash(HttpServletRequest request)throws IOException {
  try{ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;try(InputStream input=request.getInputStream()){while((n=input.read(buffer))!=-1){if(bytes.size()+n>1048576)throw new ApiException(413,"PAYLOAD_TOO_LARGE","Request exceeds 1 MB.");bytes.write(buffer,0,n);}}com.fasterxml.jackson.databind.ObjectMapper mapper=new com.fasterxml.jackson.databind.ObjectMapper().enable(com.fasterxml.jackson.databind.DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);Object payload=canonical(mapper.readValue(bytes.toByteArray(),Object.class));byte[] encoded=mapper.writeValueAsBytes(payload);byte[] digest=MessageDigest.getInstance("SHA-256").digest(encoded);StringBuilder out=new StringBuilder();for(byte value:digest)out.append(String.format(Locale.ROOT,"%02x",value&255));return out.toString();}catch(NoSuchAlgorithmException e){throw new IllegalStateException("SHA-256 is unavailable",e);}
 }
 private Object canonical(Object value){if(value instanceof Map){Map<String,Object> sorted=new TreeMap<>();for(Map.Entry<?,?> entry:((Map<?,?>)value).entrySet())sorted.put(entry.getKey().toString(),canonical(entry.getValue()));return sorted;}if(value instanceof List){List<Object> out=new ArrayList<>();for(Object item:(List<?>)value)out.add(canonical(item));return out;}if(value instanceof Number)return new java.math.BigDecimal(value.toString()).stripTrailingZeros();return value;}
}
