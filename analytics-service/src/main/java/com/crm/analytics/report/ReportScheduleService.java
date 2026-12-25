package com.crm.analytics.report;

import com.crm.common.api.*;
import com.crm.common.security.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed persistence and report collaborators are retained intentionally.")
public class ReportScheduleService {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final ReportService reports;
    private final ScheduledReportStorage storage;
    private Clock clock = Clock.systemUTC();

    public ReportScheduleService(JdbcTemplate jdbc, PlatformTransactionManager manager,
            ReportService reports, ScheduledReportStorage storage) {
        this.jdbc=jdbc; transaction=new TransactionTemplate(manager); this.reports=reports; this.storage=storage;
    }

    public PageResponse<Map<String,Object>> list(int page,int size) {
        admin(); page(page,size);
        Long total=jdbc.queryForObject("SELECT COUNT(*) FROM report_schedules WHERE company_id=?",Long.class,company());
        List<Map<String,Object>> rows=new ArrayList<>();
        for(Map<String,Object> row:jdbc.queryForList("SELECT * FROM report_schedules WHERE company_id=? ORDER BY created_at DESC,id LIMIT ? OFFSET ?",company(),size,page*size)) rows.add(schedule(row));
        return new PageResponse<>(rows,total==null?0:total,page,size);
    }

    public Map<String,Object> get(String id) { admin(); return schedule(ownedSchedule(id)); }

    public Map<String,Object> save(String id,Map<String,Object> body) {
        admin();
        return transaction.execute(status->{
            lock(); Map<String,Object> old=id==null?null:ownedSchedule(id);
            if(old!=null&&flag(old,"cancelled"))throw new ApiException(409,"SCHEDULE_CANCELLED","Create a new schedule after cancellation.");
            if(old!=null&&body.get("rowVersion")!=null&&!body.get("rowVersion").toString().equals(old.get("row_version").toString()))throw new ApiException(409,"CONFLICT","The schedule changed. Refresh before saving.");
            for(String key:body.keySet())if(!Arrays.asList("name","reportId","frequency","time","timezone","dayOfWeek","enabled","rowVersion","companyId","createdBy","performedBy","respondedBy").contains(key))throw ApiException.invalid("Unknown schedule field.");
            String name=text(value(body,old,"name","name"),160);
            long report=positive(value(body,old,"reportId","report_id"));
            reports.get(report);
            String frequency=text(value(body,old,"frequency","frequency"),10).toUpperCase(Locale.ROOT);
            String zone=text(value(body,old,"timezone","zone_id"),80);
            String time=text(value(body,old,"time","local_time"),5);
            if(!time.matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]"))throw ApiException.invalid("Use a 24-hour HH:mm time.");
            Object rawDay=body.containsKey("dayOfWeek")?body.get("dayOfWeek"):old==null?null:old.get("day_of_week");
            Long checkedDay=rawDay==null?null:positive(rawDay);if(checkedDay!=null&&checkedDay>7)throw ApiException.invalid("Use an ISO weekday from 1 to 7.");Integer day=checkedDay==null?null:checkedDay.intValue();
            if(frequency.equals("DAILY")&&day!=null)throw ApiException.invalid("Daily schedules do not use a weekday.");
            Object rawEnabled=body.containsKey("enabled")?body.get("enabled"):old==null?Boolean.TRUE:old.get("enabled");
            if(!(rawEnabled instanceof Boolean))throw ApiException.invalid("enabled must be a boolean.");
            boolean enabled=Boolean.TRUE.equals(rawEnabled);
            Timestamp next=stamp(ReportScheduleTime.next(frequency,zone,time,day,clock.instant()));
            Timestamp now=now();
            String scheduleId=id==null?UUID.randomUUID().toString():id;
            if(old==null){
                Integer count=jdbc.queryForObject("SELECT COUNT(*) FROM report_schedules WHERE company_id=? AND cancelled=FALSE",Integer.class,company());
                if(count!=null&&count>=100)throw ApiException.invalid("A company supports at most 100 active or paused report schedules.");
                jdbc.update("INSERT INTO report_schedules(id,company_id,owner_id,report_id,name,frequency,zone_id,local_time,day_of_week,enabled,cancelled,next_run_at,row_version,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?,?,FALSE,?,0,?,?)",scheduleId,company(),ActorContext.current().getUserId(),report,name,frequency,zone,time,day,enabled,next,now,now);
            }else jdbc.update("UPDATE report_schedules SET report_id=?,name=?,frequency=?,zone_id=?,local_time=?,day_of_week=?,enabled=?,next_run_at=?,row_version=row_version+1,updated_at=? WHERE id=? AND company_id=?",report,name,frequency,zone,time,day,enabled,next,now,scheduleId,company());
            return schedule(ownedSchedule(scheduleId));
        });
    }

    public void cancelSchedule(String id) {
        admin(); transaction.execute(status->{lock();ownedSchedule(id);jdbc.update("UPDATE report_schedules SET cancelled=TRUE,enabled=FALSE,next_run_at=NULL,row_version=row_version+1,updated_at=? WHERE id=? AND company_id=?",now(),id,company());
            jdbc.update("UPDATE scheduled_report_runs SET cancel_requested=TRUE,status=CASE WHEN status='RUNNING' THEN status ELSE 'CANCELLED' END,finished_at=CASE WHEN status='RUNNING' THEN finished_at ELSE ? END WHERE schedule_id=? AND company_id=? AND status IN('PENDING','RETRY_PENDING','RUNNING')",now(),id,company());return null;});
    }

    public Map<String,Object> queue(String id,String key) {
        admin(); if(key==null||!key.matches("[A-Za-z0-9][A-Za-z0-9:._-]{7,127}"))throw ApiException.invalid("A stable Idempotency-Key of 8 to 128 characters is required.");
        return transaction.execute(status->{lock();Map<String,Object> schedule=ownedSchedule(id);if(flag(schedule,"cancelled"))throw new ApiException(409,"SCHEDULE_CANCELLED","This schedule is cancelled.");reports.get(((Number)schedule.get("report_id")).longValue());
            List<Map<String,Object>> previous=jdbc.queryForList("SELECT * FROM scheduled_report_runs WHERE company_id=? AND owner_id=? AND request_key=?",company(),schedule.get("owner_id"),key);
            if(!previous.isEmpty()){if(!id.equals(previous.get(0).get("schedule_id")))throw new ApiException(409,"IDEMPOTENCY_REUSE","This key belongs to another schedule.");return run(previous.get(0));}
            String run=insertRun(schedule,now(),key);return run(ownedRun(run));});
    }

    /** One catch-up occurrence per schedule; missed days do not create an unbounded backlog. */
    public void enqueueDue() {
        transaction.execute(status->{lock();List<Map<String,Object>> due=jdbc.queryForList("SELECT * FROM report_schedules WHERE enabled=TRUE AND cancelled=FALSE AND next_run_at<=? ORDER BY next_run_at,id LIMIT 10",now());
            for(Map<String,Object> schedule:due){insertRun(schedule,ReportScheduleTime.jdbcTimestamp(schedule.get("next_run_at")),null);Timestamp next=stamp(ReportScheduleTime.next(schedule.get("frequency").toString(),schedule.get("zone_id").toString(),schedule.get("local_time").toString(),nullableInt(schedule.get("day_of_week")),clock.instant()));jdbc.update("UPDATE report_schedules SET next_run_at=?,updated_at=? WHERE id=?",next,now(),schedule.get("id"));}return null;});
    }

    public PageResponse<Map<String,Object>> runs(String id,int page,int size) {
        admin();page(page,size);ownedSchedule(id);Long total=jdbc.queryForObject("SELECT COUNT(*) FROM scheduled_report_runs WHERE schedule_id=? AND company_id=?",Long.class,id,company());List<Map<String,Object>> rows=new ArrayList<>();for(Map<String,Object> row:jdbc.queryForList("SELECT * FROM scheduled_report_runs WHERE schedule_id=? AND company_id=? ORDER BY created_at DESC,id LIMIT ? OFFSET ?",id,company(),size,page*size))rows.add(run(row));return new PageResponse<>(rows,total==null?0:total,page,size);
    }

    public Map<String,Object> info(String id) {admin();return run(ownedRun(id));}

    public Map<String,Object> cancelRun(String id) {
        admin(); return transaction.execute(status->{lock();Map<String,Object> old=ownedRun(id);String state=old.get("status").toString();if(state.equals("COMPLETE"))throw new ApiException(409,"EXPORT_COMPLETE","The export has already completed.");if(!Arrays.asList("FAILED","BLOCKED","CANCELLED").contains(state))jdbc.update("UPDATE scheduled_report_runs SET cancel_requested=TRUE,status=?,finished_at=? WHERE id=?",state.equals("RUNNING")?"RUNNING":"CANCELLED",state.equals("RUNNING")?null:now(),id);return run(ownedRun(id));});
    }

    public Map<String,Object> retry(String id) {
        admin();return transaction.execute(status->{lock();Map<String,Object> job=ownedRun(id),schedule=ownedSchedule(job.get("schedule_id").toString());if(flag(schedule,"cancelled"))throw new ApiException(409,"SCHEDULE_CANCELLED","Create a new schedule after cancellation.");if(!Arrays.asList("FAILED","BLOCKED").contains(job.get("status")))throw new ApiException(409,"EXPORT_NOT_RETRYABLE","Only failed or blocked exports may be retried.");jdbc.update("UPDATE scheduled_report_runs SET status='PENDING',attempts=0,cancel_requested=FALSE,lease_token=NULL,claimed_at=NULL,available_at=?,error_code=NULL,error_message=NULL,finished_at=NULL WHERE id=?",now(),id);return run(ownedRun(id));});
    }

    public byte[] download(String id) {
        admin();Map<String,Object> job=ownedRun(id);if(!"COMPLETE".equals(job.get("status")))throw new ApiException(409,"EXPORT_NOT_READY","The export has not completed.");return storage.read(Objects.toString(job.get("file_name"),null),((Number)job.get("byte_count")).longValue(),Objects.toString(job.get("sha256"),""));
    }

    private String insertRun(Map<String,Object> schedule,Timestamp scheduled,String key) {
        String id=UUID.randomUUID().toString();jdbc.update("INSERT INTO scheduled_report_runs(id,company_id,schedule_id,report_id,owner_id,request_key,status,scheduled_for,available_at,created_at) VALUES(?,?,?,?,?,?,'PENDING',?,?,?)",id,schedule.get("company_id"),schedule.get("id"),schedule.get("report_id"),schedule.get("owner_id"),key,scheduled,now(),now());return id;
    }
    private Map<String,Object> ownedSchedule(String id){return owned("report_schedules",id);}
    private Map<String,Object> ownedRun(String id){return owned("scheduled_report_runs",id);}
    private Map<String,Object> owned(String table,String id){List<Map<String,Object>> rows=jdbc.queryForList("SELECT * FROM "+table+" WHERE id=? AND company_id=?",id,company());if(rows.isEmpty())throw ApiException.notFound();return rows.get(0);}
    private Map<String,Object> schedule(Map<String,Object> row){Map<String,Object> out=map("id",row.get("id"),"name",row.get("name"),"reportId",row.get("report_id"),"ownerId",row.get("owner_id"),"frequency",row.get("frequency"),"timezone",row.get("zone_id"),"time",row.get("local_time"),"dayOfWeek",row.get("day_of_week"),"enabled",row.get("enabled"),"cancelled",row.get("cancelled"),"rowVersion",row.get("row_version"));out.put("nextRunAt",iso(row.get("next_run_at")));out.put("createdAt",iso(row.get("created_at")));out.put("updatedAt",iso(row.get("updated_at")));return out;}
    private Map<String,Object> run(Map<String,Object> row){Map<String,Object> out=map("id",row.get("id"),"scheduleId",row.get("schedule_id"),"reportId",row.get("report_id"),"ownerId",row.get("owner_id"),"status",row.get("status"),"attempts",row.get("attempts"),"errorCode",row.get("error_code"),"error",row.get("error_message"),"rowCount",row.get("export_row_count"),"sourceRecordCount",row.get("source_record_count"),"byteCount",row.get("byte_count"),"sha256",row.get("sha256"),"downloadAvailable","COMPLETE".equals(row.get("status")));for(String[] field:new String[][]{{"scheduledFor","scheduled_for"},{"availableAt","available_at"},{"createdAt","created_at"},{"finishedAt","finished_at"}})out.put(field[0],iso(row.get(field[1])));return out;}
    private Object value(Map<String,Object> body,Map<String,Object> old,String field,String column){return body.containsKey(field)?body.get(field):old==null?null:old.get(column);}
    private String text(Object value,int maximum){if(!(value instanceof String)||value.toString().trim().isEmpty()||value.toString().length()>maximum)throw ApiException.invalid("Check the schedule name, frequency, timezone and time.");return value.toString().trim();}
    private long positive(Object value){try{long id=new java.math.BigDecimal(Objects.toString(value,"")).longValueExact();if(id<1)throw new ArithmeticException();return id;}catch(RuntimeException bad){throw ApiException.invalid("Choose a valid report or weekday.");}}
    private Integer nullableInt(Object value){return value==null?null:((Number)value).intValue();}
    private void page(int page,int size){if(page<0||page>100000||size<1||size>100)throw ApiException.invalid("Choose page size 1 to 100.");}
    private void lock(){jdbc.queryForObject("SELECT id FROM report_schedule_guard WHERE id=1 FOR UPDATE",Integer.class);}
    private void admin(){ActorContext.requireAdmin();ActorContext.requirePermission("VIEW_ANALYTICS");}
    private String company(){return ActorContext.current().getCompanyId();}
    static boolean flag(Map<String,Object> row,String key){return Boolean.TRUE.equals(row.get(key));}
    private Timestamp now(){return stamp(clock.instant());}
    static Timestamp stamp(Instant value){return Timestamp.valueOf(LocalDateTime.ofInstant(value,ZoneOffset.UTC));}
    private Object iso(Object value){return ReportScheduleTime.iso(value);}
    private Map<String,Object> map(Object... fields){Map<String,Object> result=new LinkedHashMap<>();for(int i=0;i<fields.length;i+=2)result.put(fields[i].toString(),fields[i+1]);return result;}
}
