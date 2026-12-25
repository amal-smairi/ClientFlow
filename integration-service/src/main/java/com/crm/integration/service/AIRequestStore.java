package com.crm.integration.service;
import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.*;
import java.sql.Timestamp;
import org.springframework.beans.factory.annotation.Value;

@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The Spring-managed database collaborator is retained intentionally.")
public class AIRequestStore {
 private final JdbcTemplate jdbc;private final int liveDailyLimit;
 public AIRequestStore(JdbcTemplate jdbc,@Value("${crm.ai.live-daily-limit:100}") int liveDailyLimit){this.jdbc=jdbc;this.liveDailyLimit=liveDailyLimit;}
 @javax.annotation.PostConstruct public void validateConfiguration(){if(liveDailyLimit<1||liveDailyLimit>10000)throw new IllegalStateException("AI live daily limit must be between 1 and 10000.");}
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public Map<String,Object> open(String key,String hash,String task,String mode,String model){
  Actor actor=ActorContext.current();jdbc.queryForObject("SELECT id FROM ai_request_guard WHERE id=1 FOR UPDATE",Integer.class);reconcile();List<Map<String,Object>> old=jdbc.queryForList("SELECT * FROM ai_request_receipts WHERE company_id=? AND owner_id=? AND request_key=?",actor.getCompanyId(),actor.getUserId(),key);
  if(!old.isEmpty()){Map<String,Object> row=old.get(0);if(!hash.equals(row.get("request_hash")))throw new ApiException(409,"IDEMPOTENCY_REUSE","The AI request key belongs to different input or provider settings.");Map<String,Object> result=view(row);result.put("newRequest",false);return result;}
  Integer recent=jdbc.queryForObject("SELECT COUNT(*) FROM ai_request_receipts WHERE company_id=? AND owner_id=? AND created_at>=?",Integer.class,actor.getCompanyId(),actor.getUserId(),Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1)));if(recent!=null&&recent>=60)throw new ApiException(429,"AI_RATE_LIMIT","At most 60 new assistance requests per user per minute are supported.");
  if("LIVE".equals(mode)&&liveUsed()>=liveDailyLimit)throw new ApiException(429,"AI_DAILY_LIMIT","The company's live assistance request limit has been reached for this UTC day.");
  String id=UUID.randomUUID().toString();jdbc.update("INSERT INTO ai_request_receipts(id,company_id,owner_id,request_key,request_hash,task,mode,model,status,created_at) VALUES(?,?,?,?,?,?,?,?,'PENDING',CURRENT_TIMESTAMP)",id,actor.getCompanyId(),actor.getUserId(),key,hash,task,mode,model);Map<String,Object> result=get(id);result.put("newRequest",true);return result;
 }
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public Map<String,Object> complete(String id,String status,String text,long input,long output,String error){
  jdbc.update("UPDATE ai_request_receipts SET status=?,output_text=?,input_tokens=?,output_tokens=?,error_message=?,completed_at=CURRENT_TIMESTAMP WHERE id=? AND company_id=? AND owner_id=? AND status='PENDING'",status,text,input,output,error,id,ActorContext.current().getCompanyId(),ActorContext.current().getUserId());return get(id);
 }
 public Map<String,Object> get(String id){Actor actor=ActorContext.current();reconcile();List<Map<String,Object>> rows=jdbc.queryForList("SELECT * FROM ai_request_receipts WHERE id=? AND company_id=?",id,actor.getCompanyId());if(rows.isEmpty())throw ApiException.notFound();Map<String,Object> row=rows.get(0);if(!actor.isAdmin()&&((Number)row.get("owner_id")).longValue()!=actor.getUserId())throw ApiException.forbidden();return view(row);}
 public List<Map<String,Object>> list(){Actor actor=ActorContext.current();reconcile();List<Map<String,Object>> rows=jdbc.queryForList("SELECT * FROM ai_request_receipts WHERE company_id=? AND (?=TRUE OR owner_id=?) ORDER BY created_at DESC LIMIT 100",actor.getCompanyId(),actor.isAdmin(),actor.getUserId());List<Map<String,Object>> out=new ArrayList<>();for(Map<String,Object> row:rows)out.add(view(row));return out;}
 public Map<String,Object> budget(){Map<String,Object> out=new LinkedHashMap<>();int used=liveUsed();out.put("utcDay",LocalDate.now(ZoneOffset.UTC).toString());out.put("liveDailyLimit",liveDailyLimit);out.put("liveRequestsUsed",used);out.put("liveRequestsRemaining",Math.max(0,liveDailyLimit-used));out.put("newRequestsPerUserPerMinute",60);return out;}
 private int liveUsed(){LocalDate day=LocalDate.now(ZoneOffset.UTC);Integer used=jdbc.queryForObject("SELECT COUNT(*) FROM ai_request_receipts WHERE company_id=? AND mode='LIVE' AND created_at>=? AND created_at<?",Integer.class,ActorContext.current().getCompanyId(),Timestamp.valueOf(day.atStartOfDay()),Timestamp.valueOf(day.plusDays(1).atStartOfDay()));return used==null?0:used;}
 private void reconcile(){jdbc.update("UPDATE ai_request_receipts SET status='UNKNOWN',error_message='The request was interrupted before its outcome could be recorded. Review it without automatically resubmitting.',completed_at=CURRENT_TIMESTAMP WHERE company_id=? AND status='PENDING' AND created_at<?",ActorContext.current().getCompanyId(),Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(5)));}
 private Map<String,Object> view(Map<String,Object> row){Map<String,Object> out=new LinkedHashMap<>();out.put("id",row.get("id"));out.put("task",row.get("task"));out.put("mode",row.get("mode"));out.put("model",row.get("model"));out.put("status",row.get("status"));out.put("text",row.get("output_text"));out.put("inputTokens",row.get("input_tokens"));out.put("outputTokens",row.get("output_tokens"));out.put("error",row.get("error_message"));out.put("createdAt",time(row.get("created_at")));out.put("completedAt",time(row.get("completed_at")));return out;}
 private Object time(Object value){return value instanceof Timestamp?((Timestamp)value).toLocalDateTime().toInstant(ZoneOffset.UTC).toString():value;}
}
