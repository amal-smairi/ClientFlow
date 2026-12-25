package com.crm.platform.service;
import com.crm.common.api.*;
import com.crm.common.security.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed JDBC and transaction collaborators are retained intentionally.")
public class DeveloperUsage {
 private final JdbcTemplate jdbc;private final TransactionTemplate transaction;
 public DeveloperUsage(JdbcTemplate jdbc,PlatformTransactionManager manager){this.jdbc=jdbc;transaction=new TransactionTemplate(manager);}
 public void rateLimit(){Actor actor=ActorContext.current();long minute=System.currentTimeMillis()/60000;try{transaction.execute(status->{Integer exists=jdbc.queryForObject("SELECT COUNT(*) FROM developer_rate_limits WHERE company_id=? AND user_id=? AND window_minute=?",Integer.class,actor.getCompanyId(),actor.getUserId(),minute);if(exists!=null&&exists>0){increment(actor,minute);return null;}jdbc.update("INSERT INTO developer_rate_limits(company_id,user_id,window_minute,used_count) VALUES(?,?,?,1)",actor.getCompanyId(),actor.getUserId(),minute);return null;});}catch(DuplicateKeyException raced){transaction.execute(status->{increment(actor,minute);return null;});}}
 private void increment(Actor actor,long minute){if(jdbc.update("UPDATE developer_rate_limits SET used_count=used_count+1 WHERE company_id=? AND user_id=? AND window_minute=? AND used_count<60",actor.getCompanyId(),actor.getUserId(),minute)!=1)throw new ApiException(429,"DEVELOPER_RATE_LIMIT","Developer tools allow 60 requests per user per minute.");}
 public long begin(String channel,String operation,String module,Long record){Actor actor=ActorContext.current();Map<String,Object> values=new LinkedHashMap<>();values.put("company_id",actor.getCompanyId());values.put("user_id",actor.getUserId());values.put("channel",channel);values.put("operation",operation.substring(0,Math.min(64,operation.length())));values.put("module_key",module);values.put("record_id",record);values.put("status","IN_PROGRESS");values.put("created_at",Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC)));return new SimpleJdbcInsert(jdbc).withTableName("developer_usage").usingGeneratedKeyColumns("id").executeAndReturnKey(values).longValue();}
 public void finish(long id,String status,String code,long started){jdbc.update("UPDATE developer_usage SET status=?,error_code=?,duration_ms=? WHERE id=? AND company_id=? AND user_id=?",status,code,Math.max(0,System.currentTimeMillis()-started),id,ActorContext.current().getCompanyId(),ActorContext.current().getUserId());}
 public void audit(String operation,Long id){long started=System.currentTimeMillis();long entry=begin("CONFIG",operation,null,id);finish(entry,"SUCCESS",null,started);}
 public PageResponse<Map<String,Object>> list(int page,int size){if(page<0||page>100000||size<1||size>100)throw ApiException.invalid("Choose a valid page and size of 1 to 100.");Actor actor=ActorContext.current();String owner=actor.isAdmin()?"":" AND user_id=?";List<Object> args=new ArrayList<>();args.add(actor.getCompanyId());if(!actor.isAdmin())args.add(actor.getUserId());Long count=jdbc.queryForObject("SELECT COUNT(*) FROM developer_usage WHERE company_id=?"+owner,Long.class,args.toArray());args.add(size);args.add(page*size);List<Map<String,Object>> records=new ArrayList<>();for(Map<String,Object> row:jdbc.queryForList("SELECT id,user_id,channel,operation,module_key,record_id,status,error_code,duration_ms,created_at FROM developer_usage WHERE company_id=?"+owner+" ORDER BY id DESC LIMIT ? OFFSET ?",args.toArray())){Map<String,Object> result=new LinkedHashMap<>();for(String column:Arrays.asList("id","channel","operation","status"))result.put(column,row.get(column));result.put("userId",row.get("user_id"));result.put("module",row.get("module_key"));result.put("recordId",row.get("record_id"));result.put("errorCode",row.get("error_code"));result.put("durationMs",row.get("duration_ms"));Object time=row.get("created_at");result.put("createdAt",time instanceof Timestamp?((Timestamp)time).toLocalDateTime():time);records.add(result);}return new PageResponse<>(records,count==null?0:count,page,size);}
}
