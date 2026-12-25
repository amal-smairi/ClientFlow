package com.crm.analytics;

import com.crm.analytics.report.*;
import com.crm.common.security.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReportScheduleJdbcTypesTest {
 private final JdbcTemplate jdbc=mock(JdbcTemplate.class);
 private final PlatformTransactionManager manager=mock(PlatformTransactionManager.class);
 private final ReportScheduleService service=new ReportScheduleService(jdbc,manager,mock(ReportService.class),mock(ScheduledReportStorage.class));
 private final LocalDateTime due=LocalDateTime.parse("2026-11-24T09:00:00.123456");
 private Map<String,Object> map(Object... pairs){Map<String,Object> result=new LinkedHashMap<>();for(int i=0;i<pairs.length;i+=2)result.put(pairs[i].toString(),pairs[i+1]);return result;}
 private Actor admin(){return new Actor(1,"org-a",Collections.singleton("ROLE_ADMIN"),Collections.emptySet(),"current");}

 @Test void mysqlLocalDateTimeFixturesProjectAllScheduleAndRunDates(){
  Map<String,Object> schedule=map("id","schedule","company_id","org-a","owner_id",1L,"report_id",42L,"name","Daily","frequency","DAILY","zone_id","UTC","local_time","09:00","enabled",true,"cancelled",false,"row_version",0L,"next_run_at",due,"created_at",due,"updated_at",due);
  when(jdbc.queryForList("SELECT * FROM report_schedules WHERE id=? AND company_id=?","schedule","org-a")).thenReturn(Collections.singletonList(schedule));
  Map<String,Object> run=map("id","run","schedule_id","schedule","company_id","org-a","owner_id",1L,"report_id",42L,"status","COMPLETE","attempts",1,"scheduled_for",due,"available_at",due,"created_at",due,"finished_at",due);
  when(jdbc.queryForList("SELECT * FROM scheduled_report_runs WHERE id=? AND company_id=?","run","org-a")).thenReturn(Collections.singletonList(run));
  try(ActorContext.Scope ignored=ActorContext.with(admin())){
   Map<String,Object> projected=service.get("schedule");for(String key:Arrays.asList("nextRunAt","createdAt","updatedAt"))assertEquals("2026-11-24T09:00:00.123456Z",projected.get(key));
   Map<String,Object> receipt=service.info("run");for(String key:Arrays.asList("scheduledFor","availableAt","createdAt","finishedAt"))assertEquals("2026-11-24T09:00:00.123456Z",receipt.get(key));
  }
 }

 @Test void recurringEnqueueAcceptsMysqlLocalDateTimeAndBindsUtcTimestamp(){
  when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
  when(jdbc.queryForList(startsWith("SELECT * FROM report_schedules WHERE enabled=TRUE"),any(Timestamp.class))).thenReturn(Collections.singletonList(map("id","schedule","company_id","org-a","owner_id",1L,"report_id",42L,"frequency","DAILY","zone_id","UTC","local_time","09:00","next_run_at",due)));
  ReflectionTestUtils.setField(service,"clock",Clock.fixed(Instant.parse("2026-11-24T10:00:00Z"),ZoneOffset.UTC));
  assertDoesNotThrow(service::enqueueDue);
  org.mockito.invocation.Invocation insert=mockingDetails(jdbc).getInvocations().stream().filter(call->call.getMethod().getName().equals("update")&&call.getArgument(0).toString().startsWith("INSERT INTO scheduled_report_runs")).findFirst().orElseThrow(AssertionError::new);
  assertTrue(Arrays.asList(insert.getArguments()).contains(Timestamp.valueOf(due)));
  verify(manager).commit(any());
 }
}
