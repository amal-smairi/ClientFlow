package com.crm.platform.service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Short database claims surround scoped network work; immutable source keys survive recovery. */
@Component
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed queue, transaction and scoped source collaborators are retained intentionally.")
public class WebformWorker {
 private final JdbcTemplate jdbc;private final WebformService forms;private final WebformRemote remote;private final TransactionTemplate transaction;private final boolean enabled;
 public WebformWorker(JdbcTemplate jdbc,WebformService forms,WebformRemote remote,PlatformTransactionManager manager,Environment environment){this.jdbc=jdbc;this.forms=forms;this.remote=remote;transaction=new TransactionTemplate(manager);enabled=environment.getProperty("crm.webforms.dispatch-enabled",Boolean.class,true);}
 @Scheduled(initialDelayString="${crm.webforms.initial-delay-ms:10000}",fixedDelayString="${crm.webforms.poll-ms:2000}") public void poll(){if(enabled)processDueJobs();}
 public void processDueJobs(){Map<String,Object> submission=claim();if(submission==null)return;String id=submission.get("id").toString(),lease=submission.get("lease_token").toString();
  try{if(!forms.isActiveSubmission(submission))throw new WebformFailure(WebformFailure.Kind.BLOCKED,"FORM_DISABLED","The form is disabled, deleted or its original target is no longer published.");long record=remote.create(submission,()->beforeCreate(submission));finish(id,lease,record,null);}
  catch(WebformFailure error){finish(id,lease,null,error);}
  catch(RuntimeException unavailable){finish(id,lease,null,new WebformFailure(WebformFailure.Kind.TRANSIENT,"SUBMISSION_UNCONFIRMED","The operation could not be confirmed. Retry retains the original source key."));}
 }
 private Map<String,Object> claim(){Timestamp expired=Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC).minusSeconds(120));List<Map<String,Object>> due=jdbc.queryForList("SELECT id FROM webform_submissions WHERE (status IN ('PENDING','RETRYING') AND available_at<=?) OR (status='RUNNING' AND claimed_at<?) ORDER BY created_at,id LIMIT 10",now(),expired);
  for(Map<String,Object> candidate:due){String id=candidate.get("id").toString(),lease=UUID.randomUUID().toString();Map<String,Object> claimed=transaction.execute(status->{int changed=jdbc.update("UPDATE webform_submissions SET status='RUNNING',attempts=attempts+1,lease_token=?,claimed_at=?,updated_at=? WHERE id=? AND ((status IN ('PENDING','RETRYING') AND available_at<=?) OR (status='RUNNING' AND claimed_at<?))",lease,now(),now(),id,now(),expired);return changed==1?forms.load(id):null;});if(claimed!=null)return claimed;}return null;
 }
 private boolean beforeCreate(Map<String,Object> submission){if(!forms.isActiveSubmission(submission))return false;Boolean current=transaction.execute(status->jdbc.update("UPDATE webform_submissions SET request_phase='CREATING',claimed_at=?,updated_at=? WHERE id=? AND lease_token=? AND status='RUNNING'",now(),now(),submission.get("id"),submission.get("lease_token"))==1);return Boolean.TRUE.equals(current);}
 private void finish(String id,String lease,Long record,WebformFailure failure){transaction.execute(status->{List<Map<String,Object>> current=jdbc.queryForList("SELECT * FROM webform_submissions WHERE id=? AND lease_token=? AND status='RUNNING' FOR UPDATE",id,lease);if(current.isEmpty())return null;
  if(record!=null)jdbc.update("UPDATE webform_submissions SET status='COMPLETE',source_record_id=?,lease_token=NULL,claimed_at=NULL,error_code=NULL,error_message=NULL,updated_at=? WHERE id=? AND lease_token=?",record,now(),id,lease);
  else{int attempts=((Number)current.get(0).get("attempts")).intValue();boolean retry=failure.getKind()==WebformFailure.Kind.TRANSIENT&&attempts<5;String state=retry?"RETRYING":failure.getKind()==WebformFailure.Kind.TRANSIENT?"UNKNOWN":failure.getKind()==WebformFailure.Kind.BLOCKED?"BLOCKED":"FAILED";Timestamp available=Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC).plusSeconds(retry?Math.min(120,5L*(1L<<Math.min(attempts,4))):0));jdbc.update("UPDATE webform_submissions SET status=?,available_at=?,lease_token=NULL,claimed_at=NULL,error_code=?,error_message=?,updated_at=? WHERE id=? AND lease_token=?",state,available,failure.getCode(),failure.getMessage(),now(),id,lease);}
  return null;});
 }
 private Timestamp now(){return Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC));}
}
