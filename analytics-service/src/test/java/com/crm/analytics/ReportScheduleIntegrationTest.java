package com.crm.analytics;

import com.crm.analytics.client.RecordSourceClient;
import com.crm.analytics.report.*;
import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import com.fasterxml.jackson.databind.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:report-schedules;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","spring.jpa.database-platform=org.hibernate.dialect.H2Dialect","spring.jpa.hibernate.ddl-auto=validate","eureka.client.enabled=false","spring.cloud.discovery.enabled=false","app.jwt.secret=test-only-64-byte-signing-material-abcdefghijklmnopqrstuvwxyz-0123456789","crm.outbox.enabled=false","crm.report-schedules.dispatch-enabled=false"})
@AutoConfigureMockMvc
class ReportScheduleIntegrationTest {
 private static final Path DIRECTORY=temporary();
 private static final Instant NOW=Instant.parse("2026-11-24T10:00:00Z");
 @DynamicPropertySource static void properties(DynamicPropertyRegistry registry){registry.add("crm.report-schedules.directory",()->DIRECTORY.toString());}
 @Autowired MockMvc mvc;@Autowired JdbcTemplate jdbc;@Autowired ObjectMapper json;@Autowired ReportScheduleService schedules;@Autowired ScheduledReportWorker worker;
 @MockBean ActorVerifier verifier;@MockBean ScheduledReportAccess access;@MockBean RecordSourceClient source;
 private Actor admin;
 private static Path temporary(){try{return Files.createTempDirectory("uniq-scheduled-report-test-");}catch(IOException e){throw new UncheckedIOException(e);}}
 @BeforeEach void setup()throws Exception{
  for(String table:Arrays.asList("scheduled_report_runs","report_schedules","crm_creation_receipts","crm_outbox","crm_audit_entries","reports"))jdbc.update("DELETE FROM "+table);
  try(java.util.stream.Stream<Path> files=Files.list(DIRECTORY)){for(Path file:(Iterable<Path>)files::iterator)Files.delete(file);}
  admin=actor(1,"org-a",true);when(verifier.verify("admin")).thenReturn(admin);when(verifier.verify("user")).thenReturn(actor(2,"org-a",false));when(verifier.verify("foreign")).thenReturn(actor(9,"org-b",true));
  when(access.fresh(eq("org-a"),eq(1L),anyLong())).thenReturn(admin);
  when(source.page(anyString(),anyInt(),anyInt(),anyString(),nullable(String.class))).thenReturn(page("Ada"));
  ReflectionTestUtils.setField(schedules,"clock",Clock.fixed(NOW,ZoneOffset.UTC));ReflectionTestUtils.setField(worker,"clock",Clock.fixed(NOW,ZoneOffset.UTC));
 }
 @AfterAll static void cleanup()throws Exception{try(java.util.stream.Stream<Path> files=Files.walk(DIRECTORY)){for(Path file:(Iterable<Path>)files.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(file);}}
 private Actor actor(long id,String company,boolean isAdmin){return new Actor(id,company,Collections.singleton(isAdmin?"ROLE_ADMIN":"ROLE_SALES"),new HashSet<>(Arrays.asList("VIEW_ANALYTICS","READ_CUSTOMERS")),"fresh");}
 private Map<String,Object> map(Object... pairs){Map<String,Object> result=new LinkedHashMap<>();for(int i=0;i<pairs.length;i+=2)result.put(pairs[i].toString(),pairs[i+1]);return result;}
 private Map<String,Object> page(String firstName){return map("content",Collections.singletonList(map("id",1,"companyId","org-a","firstName",firstName,"lastName","L")),"totalElements",1);}
 private long report(String token)throws Exception{return json.readTree(mvc.perform(post("/api/v1/analytics/reports").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Lead export\",\"data\":{\"module\":\"leads\",\"fields\":[\"firstName\",\"lastName\"]}}")).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("id").asLong();}
 private String schedule(long report)throws Exception{return json.readTree(mvc.perform(post("/api/v1/analytics/report-schedules").header("Authorization","Bearer admin").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(map("name","Daily leads","reportId",report,"frequency","DAILY","timezone","Asia/Kolkata","time","09:00","enabled",true)))).andExpect(status().isCreated()).andExpect(jsonPath("$.nextRunAt").value("2026-11-25T03:30:00Z")).andReturn().getResponse().getContentAsString()).path("id").asText();}
 private String queue(String schedule,String key)throws Exception{return json.readTree(mvc.perform(post("/api/v1/analytics/report-schedules/"+schedule+"/runs").header("Authorization","Bearer admin").header("Idempotency-Key",key)).andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString()).path("id").asText();}
 private JsonNode run(String id)throws Exception{return json.readTree(mvc.perform(get("/api/v1/analytics/scheduled-report-runs/"+id).header("Authorization","Bearer admin")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());}
 private String state(String id)throws Exception{return run(id).path("status").asText();}
 private long fileCount()throws Exception{try(java.util.stream.Stream<Path> files=Files.list(DIRECTORY)){return files.count();}}

 @Test void adminCompanyBoundariesAndStableRunRequestsAreEnforced()throws Exception{
  String schedule=schedule(report("admin")),run=queue(schedule,"manual-run-once");assertEquals(run,queue(schedule,"manual-run-once"));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM scheduled_report_runs",Integer.class));
  mvc.perform(get("/api/v1/analytics/report-schedules").header("Authorization","Bearer user")).andExpect(status().isForbidden());
  mvc.perform(get("/api/v1/analytics/report-schedules/"+schedule).header("Authorization","Bearer foreign")).andExpect(status().isNotFound());
  mvc.perform(get("/api/v1/analytics/scheduled-report-runs/"+run).header("Authorization","Bearer foreign")).andExpect(status().isNotFound());
  mvc.perform(get("/api/v1/analytics/scheduled-report-runs/"+run+"/download").header("Authorization","Bearer foreign")).andExpect(status().isNotFound());
  mvc.perform(get("/api/v1/analytics/scheduled-report-runs/"+run+"/download").header("Authorization","Bearer admin")).andExpect(status().isConflict());
 }
 @Test void completedCsvIsPersistedFormulaSafeAndRequiresCurrentAdmin()throws Exception{
  when(source.page(anyString(),anyInt(),anyInt(),anyString(),nullable(String.class))).thenReturn(page("=2+2"));String run=queue(schedule(report("admin")),"download-real-csv");assertTrue(worker.processOne());assertEquals("COMPLETE",state(run));
  byte[] bytes=mvc.perform(get("/api/v1/analytics/scheduled-report-runs/"+run+"/download").header("Authorization","Bearer admin")).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andReturn().getResponse().getContentAsByteArray();
  assertTrue(new String(bytes,StandardCharsets.UTF_8).contains("\"'=2+2\""));assertEquals(1,run(run).path("rowCount").asInt());assertEquals(bytes.length,run(run).path("byteCount").asInt());assertEquals(1,fileCount());
  when(verifier.verify("admin")).thenReturn(actor(1,"org-a",false));mvc.perform(get("/api/v1/analytics/scheduled-report-runs/"+run+"/download").header("Authorization","Bearer admin")).andExpect(status().isForbidden());
  verify(access,times(2)).fresh(eq("org-a"),eq(1L),anyLong());
 }
 @Test void dueSchedulesQueueOnceAndSkipUnboundedMissedOccurrences()throws Exception{
  String id=schedule(report("admin"));jdbc.update("UPDATE report_schedules SET next_run_at=? WHERE id=?",Timestamp.valueOf("2020-01-01 00:00:00"),id);schedules.enqueueDue();schedules.enqueueDue();assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM scheduled_report_runs",Integer.class));try(ActorContext.Scope ignored=ActorContext.with(admin)){assertEquals("2026-11-25T03:30:00Z",schedules.get(id).get("nextRunAt"));}
 }
 @Test void leaseRecoverySurvivesRestartWithoutPublishingDuplicateFiles()throws Exception{
  String id=queue(schedule(report("admin")),"recover-expired-lease");jdbc.update("UPDATE scheduled_report_runs SET status='RUNNING',attempts=1,lease_token='old-worker',claimed_at=? WHERE id=?",Timestamp.valueOf("2020-01-01 00:00:00"),id);assertTrue(worker.processOne());assertEquals("COMPLETE",state(id));assertEquals(2,run(id).path("attempts").asInt());assertFalse(worker.processOne());assertEquals(1,fileCount());
 }
 @Test void revokedOwnerOrRevocationAfterReadNeverPublishesAnExport()throws Exception{
  String id=queue(schedule(report("admin")),"owner-revoked-run");when(access.fresh(eq("org-a"),eq(1L),anyLong())).thenThrow(ApiException.forbidden());assertTrue(worker.processOne());assertEquals("BLOCKED",state(id));assertEquals(0,fileCount());verifyNoInteractions(source);
  mvc.perform(post("/api/v1/analytics/scheduled-report-runs/"+id+"/retry").header("Authorization","Bearer admin")).andExpect(status().isOk());when(access.fresh(eq("org-a"),eq(1L),anyLong())).thenReturn(admin).thenThrow(ApiException.forbidden());assertTrue(worker.processOne());assertEquals("BLOCKED",state(id));assertEquals(0,fileCount());
 }
 @Test void sourceFailurePersistsRetryAndNeverProducesFalseZeroMetrics()throws Exception{
  String id=queue(schedule(report("admin")),"source-retry-run");when(source.page(anyString(),anyInt(),anyInt(),anyString(),nullable(String.class))).thenThrow(new ApiException(503,"SOURCE_UNAVAILABLE","Private raw source details"));assertTrue(worker.processOne());JsonNode failed=run(id);assertEquals("RETRY_PENDING",failed.path("status").asText());assertTrue(failed.path("rowCount").isNull());assertFalse(failed.toString().contains("Private raw"));assertEquals(0,fileCount());
  jdbc.update("UPDATE scheduled_report_runs SET available_at=? WHERE id=?",Timestamp.valueOf("2020-01-01 00:00:00"),id);doReturn(page("Recovered")).when(source).page(anyString(),anyInt(),anyInt(),anyString(),nullable(String.class));assertTrue(worker.processOne());assertEquals("COMPLETE",state(id));assertEquals(2,run(id).path("attempts").asInt());
 }
 @Test void cancellationBeforeAndDuringGenerationPreventsDownload()throws Exception{
  String schedule=schedule(report("admin")),id=queue(schedule,"cancel-before-run");mvc.perform(post("/api/v1/analytics/scheduled-report-runs/"+id+"/cancel").header("Authorization","Bearer admin")).andExpect(status().isOk());assertFalse(worker.processOne());assertEquals("CANCELLED",state(id));verifyNoInteractions(access);
  String active=queue(schedule,"cancel-during-run");when(source.page(anyString(),anyInt(),anyInt(),anyString(),nullable(String.class))).thenAnswer(invocation->{jdbc.update("UPDATE scheduled_report_runs SET cancel_requested=TRUE WHERE id=?",active);return page("Cancelled");});assertTrue(worker.processOne());assertEquals("CANCELLED",state(active));assertEquals(0,fileCount());
  mvc.perform(delete("/api/v1/analytics/report-schedules/"+schedule).header("Authorization","Bearer admin")).andExpect(status().isNoContent());mvc.perform(post("/api/v1/analytics/report-schedules/"+schedule+"/runs").header("Authorization","Bearer admin").header("Idempotency-Key","cancelled-schedule")).andExpect(status().isConflict());
 }
 @Test void staleWorkerCannotOverwriteTheNewLeaseCompletedExport()throws Exception{
  String id=queue(schedule(report("admin")),"fenced-worker-run");CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1);AtomicInteger calls=new AtomicInteger();
  when(source.page(anyString(),anyInt(),anyInt(),anyString(),nullable(String.class))).thenAnswer(invocation->{if(calls.incrementAndGet()==1){entered.countDown();assertTrue(release.await(10,TimeUnit.SECONDS));return page("Old worker");}return page("New worker");});
  ExecutorService pool=Executors.newSingleThreadExecutor();try{Future<Boolean> old=pool.submit(()->worker.processOne());assertTrue(entered.await(10,TimeUnit.SECONDS));ReflectionTestUtils.setField(worker,"clock",Clock.fixed(NOW.plusSeconds(180),ZoneOffset.UTC));assertTrue(worker.processOne());release.countDown();assertTrue(old.get(10,TimeUnit.SECONDS));}finally{release.countDown();pool.shutdownNow();}
  assertEquals("COMPLETE",state(id));assertEquals(1,fileCount());String csv=mvc.perform(get("/api/v1/analytics/scheduled-report-runs/"+id+"/download").header("Authorization","Bearer admin")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();assertTrue(csv.contains("New worker"));assertFalse(csv.contains("Old worker"));
 }
 @Test void oversizedCsvFailsWithoutACompletedReceipt()throws Exception{
  String id=queue(schedule(report("admin")),"oversized-export-run");when(source.page(anyString(),anyInt(),anyInt(),anyString(),nullable(String.class))).thenReturn(page("x".repeat(5*1024*1024)));assertTrue(worker.processOne());assertEquals("FAILED",state(id));assertEquals("REPORT_EXPORT_LIMIT",run(id).path("errorCode").asText());assertEquals(0,fileCount());
 }
}
