package com.crm.analytics.report;

import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed job, report, authorization and storage collaborators.")
public class ScheduledReportWorker {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final ReportScheduleService schedules;
    private final ReportService reports;
    private final ScheduledReportAccess access;
    private final ScheduledReportStorage storage;
    private final boolean enabled;
    private Clock clock=Clock.systemUTC();

    public ScheduledReportWorker(JdbcTemplate jdbc,PlatformTransactionManager manager,
            ReportScheduleService schedules,ReportService reports,ScheduledReportAccess access,
            ScheduledReportStorage storage,Environment environment) {
        this.jdbc=jdbc;transaction=new TransactionTemplate(manager);this.schedules=schedules;
        this.reports=reports;this.access=access;this.storage=storage;
        enabled=environment.getProperty("crm.report-schedules.dispatch-enabled",Boolean.class,true);
    }

    @Scheduled(fixedDelayString="${crm.report-schedules.poll-ms:5000}")
    public void tick(){if(!enabled)return;schedules.enqueueDue();for(int i=0;i<5;i++)if(!processOne())break;}

    public boolean processOne() {
        Map<String,Object> job=claim();if(job==null)return false;
        String filename=null;
        try {
            String company=job.get("company_id").toString();long owner=((Number)job.get("owner_id")).longValue(),report=((Number)job.get("report_id")).longValue();
            Actor actor=access.fresh(company,owner,report);
            Map<String,Object> result;
            try(ActorContext.Scope ignored=ActorContext.with(actor)){result=reports.run(report);}
            byte[] bytes=storage.csv(result);
            // Recheck revocation after source reads and before publishing a persisted export.
            access.fresh(company,owner,report);
            filename=storage.save(bytes);
            if(!complete(job,filename,bytes,result)){storage.remove(filename);}
            return true;
        } catch(RuntimeException error) {
            storage.remove(filename);fail(job,error);return true;
        }
    }

    private Map<String,Object> claim() {
        return transaction.execute(status->{
            lock();Timestamp now=now(),expired=stamp(clock.instant().minusSeconds(120));
            List<Map<String,Object>> rows=jdbc.queryForList("SELECT * FROM scheduled_report_runs WHERE ((status IN('PENDING','RETRY_PENDING') AND available_at<=?) OR (status='RUNNING' AND (claimed_at IS NULL OR claimed_at<=?))) ORDER BY available_at,id LIMIT 1",now,expired);
            if(rows.isEmpty())return null;Map<String,Object> job=rows.get(0);
            if(ReportScheduleService.flag(job,"cancel_requested")){cancel(job.get("id").toString());return null;}
            if(((Number)job.get("attempts")).intValue()>=5){jdbc.update("UPDATE scheduled_report_runs SET status='FAILED',lease_token=NULL,claimed_at=NULL,error_code='REPORT_RETRY_LIMIT',error_message='The export exhausted its retry attempts.',finished_at=? WHERE id=?",now,job.get("id"));return null;}
            String lease=UUID.randomUUID().toString();jdbc.update("UPDATE scheduled_report_runs SET status='RUNNING',attempts=attempts+1,claimed_at=?,lease_token=?,error_code=NULL,error_message=NULL WHERE id=?",now,lease,job.get("id"));
            return jdbc.queryForMap("SELECT * FROM scheduled_report_runs WHERE id=?",job.get("id"));
        });
    }

    private boolean complete(Map<String,Object> job,String filename,byte[] bytes,Map<String,Object> result) {
        Boolean complete=transaction.execute(status->{
            lock();Map<String,Object> current=current(job);if(current==null)return false;
            if(ReportScheduleService.flag(current,"cancel_requested")){cancel(job.get("id").toString());return false;}
            Object total=result.get("totalRows"),source=result.get("sourceRecordCount");
            if(!(total instanceof Number)||!(source instanceof Number))throw new ApiException(503,"REPORT_RESULT_INVALID","Report metadata was incomplete.");
            return jdbc.update("UPDATE scheduled_report_runs SET status='COMPLETE',file_name=?,export_row_count=?,source_record_count=?,byte_count=?,sha256=?,lease_token=NULL,claimed_at=NULL,error_code=NULL,error_message=NULL,finished_at=? WHERE id=? AND lease_token=? AND status='RUNNING'",filename,((Number)total).longValue(),((Number)source).longValue(),bytes.length,storage.hash(bytes),now(),job.get("id"),job.get("lease_token"))==1;
        });return Boolean.TRUE.equals(complete);
    }

    private void fail(Map<String,Object> job,RuntimeException error) {
        transaction.execute(status->{
            lock();Map<String,Object> current=current(job);if(current==null)return null;
            if(ReportScheduleService.flag(current,"cancel_requested")){cancel(job.get("id").toString());return null;}
            int code=error instanceof ApiException?((ApiException)error).getStatus():503;
            boolean denied=code==401||code==403,transientFailure=code>=500||code==408||code==429;
            boolean retry=transientFailure&&((Number)current.get("attempts")).intValue()<5;
            String state=denied?"BLOCKED":retry?"RETRY_PENDING":"FAILED";
            String reason=denied?"REPORT_ACCESS_REVOKED":error instanceof ApiException?((ApiException)error).getCode():"REPORT_EXECUTION_UNAVAILABLE";
            String message=denied?"The original schedule owner must still be an enabled Admin with report access.":retry?"The report source or storage is temporarily unavailable; retry is scheduled.":"The report export failed. Review the report or access configuration before retrying.";
            jdbc.update("UPDATE scheduled_report_runs SET status=?,available_at=?,lease_token=NULL,claimed_at=NULL,error_code=?,error_message=?,finished_at=? WHERE id=?",state,stamp(clock.instant().plusSeconds(retry?Math.min(300,5L*(1L<<Math.min(((Number)current.get("attempts")).intValue(),5))):0)),reason,message,retry?null:now(),job.get("id"));return null;
        });
    }

    private Map<String,Object> current(Map<String,Object> job){List<Map<String,Object>> rows=jdbc.queryForList("SELECT * FROM scheduled_report_runs WHERE id=? AND lease_token=? AND status='RUNNING'",job.get("id"),job.get("lease_token"));return rows.isEmpty()?null:rows.get(0);}
    private void cancel(String id){jdbc.update("UPDATE scheduled_report_runs SET status='CANCELLED',lease_token=NULL,claimed_at=NULL,finished_at=? WHERE id=?",now(),id);}
    private void lock(){jdbc.queryForObject("SELECT id FROM report_schedule_guard WHERE id=1 FOR UPDATE",Integer.class);}
    private Timestamp stamp(Instant instant){return ReportScheduleService.stamp(instant);}
    private Timestamp now(){return stamp(clock.instant());}
}
