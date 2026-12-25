package com.crm.customer;
import com.crm.common.security.*;
import com.crm.common.events.DomainEvents;
import com.crm.customer.client.*;
import com.crm.customer.service.ActivityReminderDispatcher;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import javax.persistence.*;
import java.util.*;
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class CustomerJourneyTest {
 @Autowired MockMvc mvc;
 @Autowired ObjectMapper json;
 @Autowired JdbcTemplate jdbc;
 @Autowired DomainEvents events;
 @Autowired SystemDelegation delegation;
 @Autowired PlatformTransactionManager manager;
 @PersistenceContext EntityManager em;
 @MockBean ActorVerifier verifier;
 @MockBean SalesConversionClient sales;
 @MockBean OwnerDirectoryClient directory;
 @BeforeEach void setup(){for(String table:Arrays.asList("customer_sample_manifest","crm_creation_receipts","crm_record_shares","crm_outbox","crm_audit_entries","lead_conversion_jobs","customer_account_migration_review","lead_history","notes","activities","customers","leads","accounts"))jdbc.update("DELETE FROM "+table);
  when(verifier.verify("service")).thenReturn(new Actor(0,"org-a",Collections.singleton("ROLE_SERVICE"),Collections.emptySet(),"test","platform-service"));when(verifier.verify("admin")).thenReturn(actor(1,"org-a",true));when(verifier.verify("sales")).thenReturn(actor(2,"org-a",false));when(verifier.verify("other")).thenReturn(actor(9,"org-b",true));
  Map<String,Object> owner=new HashMap<>();owner.put("id",2);owner.put("enabled",true);owner.put("companyId","org-a");when(directory.users()).thenReturn(Collections.singletonList(owner));
 }
 private Actor actor(long id,String company,boolean admin){return new Actor(id,company,Collections.singleton(admin?"ROLE_ADMIN":"ROLE_SALES"),new HashSet<>(Arrays.asList("READ_CUSTOMERS","WRITE_CUSTOMERS","READ_DEALS","WRITE_DEALS")),"test");}
 private JsonNode create(String module,String token,String body)throws Exception{return json.readTree(mvc.perform(post("/api/v1/"+module).header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());}
 private String lead(){return "{\"firstName\":\"Ada\",\"lastName\":\"Lovelace\",\"company\":\"Analytical Engines\",\"email\":\"ada@example.test\"}";}
 @Test void authenticationTenantScopeAndOwnerChecks()throws Exception{
  mvc.perform(get("/api/v1/leads")).andExpect(status().isUnauthorized());long id=create("leads","admin",lead()).path("id").asLong();create("leads","other",lead());
  mvc.perform(get("/api/v1/leads").header("Authorization","Bearer sales")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
  mvc.perform(put("/api/v1/leads/"+id).header("Authorization","Bearer sales").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"QUALIFIED\"}")).andExpect(status().isForbidden());
  mvc.perform(get("/api/v1/leads").param("companyId","org-b").header("Authorization","Bearer sales")).andExpect(status().isForbidden());
  mvc.perform(post("/api/v1/leads").header("Authorization","Bearer sales").contentType(MediaType.APPLICATION_JSON).content("{\"firstName\":\"A\",\"lastName\":\"B\",\"assignedTo\":1}")).andExpect(status().isForbidden());
 }
 @Test void legacyRowsWithoutAuthoritativeCompanyCannotBeFetchedById()throws Exception{
  long leadId=create("leads","sales",lead()).path("id").asLong();
  long contactId=create("contacts","sales","{\"firstName\":\"Legacy\",\"lastName\":\"Unassigned\"}").path("id").asLong();
  jdbc.update("UPDATE leads SET company_id=NULL WHERE id=?",leadId);
  jdbc.update("UPDATE customers SET company_id=NULL WHERE id=?",contactId);
  mvc.perform(get("/api/v1/leads/"+leadId).header("Authorization","Bearer admin")).andExpect(status().isNotFound());
  mvc.perform(get("/api/v1/contacts/"+contactId).header("Authorization","Bearer admin")).andExpect(status().isNotFound());
 }
 @Test void leadQualificationHistoryFiltersAndInvalidConditions()throws Exception{
  long id=create("leads","sales",lead()).path("id").asLong();mvc.perform(put("/api/v1/leads/"+id).header("Authorization","Bearer sales").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"QUALIFIED\",\"score\":82}")).andExpect(status().isOk());
  mvc.perform(get("/api/v1/leads").header("Authorization","Bearer sales").param("filter","{\"field\":\"score\",\"operator\":\"GTE\",\"value\":80}")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
  mvc.perform(get("/api/v1/leads").header("Authorization","Bearer sales").param("filter","{\"field\":\"companyId\",\"operator\":\"EQ\",\"value\":\"org-b\"}")).andExpect(status().isBadRequest());
  mvc.perform(put("/api/v1/leads/"+id).header("Authorization","Bearer sales").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CONVERTED\"}")).andExpect(status().isBadRequest());
  mvc.perform(get("/api/leads/"+id+"/history").header("Authorization","Bearer sales")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
 }
 @Test void conversionWithoutDealIsAtomicAndIdempotent()throws Exception{
  long id=create("leads","sales",lead()).path("id").asLong();String request="{\"createDeal\":false}";
  JsonNode first=convert(id,"convert-0001",request);assertEquals("COMPLETE",first.path("status").asText());JsonNode again=convert(id,"convert-0001",request);assertEquals(first,again);
  assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM customers",Integer.class));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM accounts",Integer.class));assertTrue(jdbc.queryForObject("SELECT is_converted FROM leads WHERE id=?",Boolean.class,id));
  mvc.perform(put("/api/v1/leads/"+id).header("Authorization","Bearer sales").contentType(MediaType.APPLICATION_JSON).content("{\"score\":90}")).andExpect(status().isConflict());verifyNoInteractions(sales);
 }
 @Test void remoteFailureKeepsLeadOpenAndRetryReusesLocalRecords()throws Exception{
  long id=create("leads","sales",lead()).path("id").asLong();when(sales.createDeal(anyString(),anyMap())).thenThrow(new IllegalStateException("sandbox offline")).thenReturn(Collections.singletonMap("id",77L));
  String request="{\"createDeal\":true,\"deal\":{\"title\":\"Engine\",\"value\":1200,\"stage\":\"NEW\",\"expectedCloseDate\":\"2027-01-31\"}}";
  JsonNode failed=convert(id,"convert-0002",request);assertEquals("FAILED",failed.path("status").asText());assertFalse(jdbc.queryForObject("SELECT is_converted FROM leads WHERE id=?",Boolean.class,id));
  JsonNode complete=convert(id,"convert-0002",request);assertEquals("COMPLETE",complete.path("status").asText());assertEquals(77,complete.path("dealId").asInt());assertEquals(failed.path("contactId"),complete.path("contactId"));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM customers",Integer.class));verify(sales,times(2)).createDeal(eq("lead-conversion:"+complete.path("operationId").asLong()),anyMap());
 }
 @Test void conversionConflictingRequestOrForeignContactIsRejected()throws Exception{
  long lead=create("leads","sales",lead()).path("id").asLong();long foreign=create("contacts","other","{\"firstName\":\"Foreign\",\"lastName\":\"Contact\"}").path("id").asLong();
  mvc.perform(post("/api/v1/leads/"+lead+"/convert").header("Authorization","Bearer sales").header("Idempotency-Key","convert-0003").contentType(MediaType.APPLICATION_JSON).content("{\"contactId\":"+foreign+"}")).andExpect(status().isNotFound());
  convert(lead,"convert-0003","{}");mvc.perform(post("/api/v1/leads/"+lead+"/convert").header("Authorization","Bearer sales").header("Idempotency-Key","another-key").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isConflict());
 }
 @Test void meetingsRequireOrderedTimesAndTaskCompletionCreatesOnlyOneRecurrence()throws Exception{
  mvc.perform(post("/api/v1/meetings").header("Authorization","Bearer sales").contentType(MediaType.APPLICATION_JSON).content("{\"subject\":\"Demo\",\"startTime\":\"2027-01-31T10:00:00Z\",\"endTime\":\"2027-01-31T09:00:00Z\"}")).andExpect(status().isBadRequest());
  long task=create("tasks","sales","{\"subject\":\"Monthly follow up\",\"dueDate\":\"2027-01-31\",\"recurrence\":\"MONTHLY\"}").path("id").asLong();
  for(int i=0;i<2;i++)mvc.perform(put("/api/v1/tasks/"+task).header("Authorization","Bearer sales").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\"}")).andExpect(status().isOk());
  assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM activities",Integer.class));assertEquals("2027-02-28",jdbc.queryForObject("SELECT due_date FROM activities WHERE id<>?",java.sql.Date.class,task).toString());
  mvc.perform(get("/api/v1/calls/"+task).header("Authorization","Bearer sales")).andExpect(status().isNotFound());
 }
 @Test void reminderClaimCommitsOneOutboxEventAcrossRepeatedPolls()throws Exception{
  long id=create("tasks","sales","{\"subject\":\"Call now\",\"reminderAt\":\"2020-01-01T09:00:00Z\"}").path("id").asLong();ActivityReminderDispatcher dispatcher=new ActivityReminderDispatcher();ReflectionTestUtils.setField(dispatcher,"em",em);ReflectionTestUtils.setField(dispatcher,"events",events);ReflectionTestUtils.setField(dispatcher,"delegation",delegation);TransactionTemplate tx=new TransactionTemplate(manager);tx.execute(s->{dispatcher.dispatch();return null;});tx.execute(s->{dispatcher.dispatch();return null;});
  assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM crm_outbox WHERE trigger_event='REMINDER_DUE'",Integer.class));assertNotNull(jdbc.queryForObject("SELECT reminder_sent_at FROM activities WHERE id=?",java.sql.Timestamp.class,id));
 }
 @Test void notesHaveScopedParentAndAuthorAndLegacyDeleteSoftDeletes()throws Exception{
  long id=create("contacts","sales","{\"firstName\":\"Ada\",\"lastName\":\"L\"}").path("id").asLong();mvc.perform(post("/api/v1/contacts/"+id+"/notes").header("Authorization","Bearer sales").contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"Follow up\",\"createdBy\":9}")).andExpect(status().isCreated()).andExpect(jsonPath("$.createdBy").value(2));
  mvc.perform(delete("/api/customers/"+id).header("Authorization","Bearer admin")).andExpect(status().isNoContent());assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM customers",Integer.class));mvc.perform(get("/api/customers").param("companyId","org-a").header("Authorization","Bearer sales")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));mvc.perform(get("/api/v1/contacts/recycle-bin").header("Authorization","Bearer admin")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));mvc.perform(post("/api/v1/contacts/"+id+"/restore").header("Authorization","Bearer admin")).andExpect(status().isOk()).andExpect(jsonPath("$.deleted").value(false));
 }
 @Test void simultaneousConversionRequestsCreateOneContactAndAccount()throws Exception{
  long id=create("leads","sales",lead()).path("id").asLong();java.util.concurrent.ExecutorService pool=java.util.concurrent.Executors.newFixedThreadPool(2);
  try{java.util.concurrent.CountDownLatch start=new java.util.concurrent.CountDownLatch(1);java.util.concurrent.Callable<JsonNode> request=()->{start.await();return convert(id,"concurrent-conversion","{}");};java.util.concurrent.Future<JsonNode> a=pool.submit(request),b=pool.submit(request);start.countDown();JsonNode first=a.get(10,java.util.concurrent.TimeUnit.SECONDS),second=b.get(10,java.util.concurrent.TimeUnit.SECONDS);assertEquals(first.path("operationId"),second.path("operationId"));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM customers",Integer.class));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM accounts",Integer.class));mvc.perform(get("/api/v1/lead-conversions/"+first.path("operationId").asLong()).header("Authorization","Bearer sales")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETE"));}finally{pool.shutdownNow();}
 }
 @Test void sampleCreationRequiresExplicitAdministratorOrScopedServiceCallAndIsIdempotent()throws Exception{
  assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM customers WHERE is_sample=TRUE",Integer.class));mvc.perform(post("/api/v1/setup/sample-data/customer").header("Authorization","Bearer sales").contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"CREATE\"}")).andExpect(status().isForbidden());JsonNode first=samples("service","CREATE"),second=samples("service","CREATE");assertEquals("COMPLETE",first.path("state").asText());assertEquals(first.path("records"),second.path("records"));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM customers WHERE is_sample=TRUE",Integer.class));assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM leads WHERE is_sample=TRUE",Integer.class));assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM crm_outbox WHERE trigger_event='CREATED'",Integer.class));assertEquals(5,jdbc.queryForObject("SELECT COUNT(*) FROM crm_outbox WHERE trigger_event='SAMPLE_CREATED'",Integer.class));
 }
 @Test void sampleRemovalKeepsRealRecordsAndSoftDeletesOnlyUnchangedMarkedSamples()throws Exception{
  long real=create("contacts","admin","{\"firstName\":\"Real\",\"lastName\":\"Customer\"}").path("id").asLong();JsonNode created=samples("admin","CREATE");when(sales.samples(anyMap())).thenReturn(new HashMap<String,Object>(){{put("state","COMPLETE");put("conflicts",Collections.emptyList());}});JsonNode removed=samples("admin","REMOVE");assertEquals("COMPLETE",removed.path("state").asText());assertEquals("REMOVED",removed.path("sampleState").asText());assertFalse(jdbc.queryForObject("SELECT is_deleted FROM customers WHERE id=?",Boolean.class,real));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM customers WHERE is_sample=TRUE AND is_deleted=TRUE",Integer.class));JsonNode repeated=samples("admin","REMOVE");assertEquals(removed.path("records"),repeated.path("records"));assertEquals(created.path("records"),removed.path("records"));
 }
 @Test void changedSampleOrExternalReferencesPreventCleanup()throws Exception{
  JsonNode seeded=samples("admin","CREATE");long id=seeded.path("records").path("leadId").asLong();mvc.perform(put("/api/v1/leads/"+id).header("Authorization","Bearer admin").contentType(MediaType.APPLICATION_JSON).content("{\"score\":99}")).andExpect(status().isOk());assertEquals("CONFLICT",samples("admin","REMOVE").path("state").asText());assertFalse(jdbc.queryForObject("SELECT is_deleted FROM leads WHERE id=?",Boolean.class,id));verifyNoInteractions(sales);
 }
 @Test void unavailableSalesReferenceCheckRetainsSampleData()throws Exception{
  JsonNode seeded=samples("admin","CREATE");when(sales.samples(anyMap())).thenThrow(new IllegalStateException("offline"));mvc.perform(post("/api/v1/setup/sample-data/customer").header("Authorization","Bearer admin").contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"REMOVE\"}")).andExpect(status().isServiceUnavailable());assertFalse(jdbc.queryForObject("SELECT is_deleted FROM customers WHERE id=?",Boolean.class,seeded.path("records").path("contactId").asLong()));
 }
 @Test void conversionRejectsHiddenSourceFieldsAndNonWritableTargetFieldsWithoutCreatingRows()throws Exception{
  long id=create("leads","sales",lead()).path("id").asLong();Map<String,Object> fields=json.readValue("{\"fieldPermissions\":{\"leads\":{\"email\":{\"read\":false,\"write\":false}}}}",Map.class);when(verifier.verify("restricted")).thenReturn(accessActor(2,fields));mvc.perform(post("/api/v1/leads/"+id+"/convert").header("Authorization","Bearer restricted").header("Idempotency-Key","hidden-source").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM customers",Integer.class));assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM accounts",Integer.class));
  fields=json.readValue("{\"fieldPermissions\":{\"contacts\":{\"email\":{\"read\":true,\"write\":false}}}}",Map.class);when(verifier.verify("restricted")).thenReturn(accessActor(2,fields));mvc.perform(post("/api/v1/leads/"+id+"/convert").header("Authorization","Bearer restricted").header("Idempotency-Key","hidden-target").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM customers",Integer.class));assertFalse(jdbc.queryForObject("SELECT is_converted FROM leads WHERE id=?",Boolean.class,id));
 }
 @Test void hierarchyAndExplicitSharesScopeReadsAndPermitUnchangedOwnerEcho()throws Exception{
  long owned=create("leads","sales",lead()).path("id").asLong();long privateId=create("leads","admin","{\"firstName\":\"Private\",\"lastName\":\"Admin\"}").path("id").asLong();Map<String,Object> hierarchy=json.readValue("{\"managedUserIds\":[2],\"moduleSharing\":{\"leads\":{\"read\":\"HIERARCHY\",\"write\":\"HIERARCHY\"}}}",Map.class);when(verifier.verify("manager")).thenReturn(accessActor(3,hierarchy));mvc.perform(get("/api/v1/leads").header("Authorization","Bearer manager")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));mvc.perform(put("/api/v1/leads/"+owned).header("Authorization","Bearer manager").contentType(MediaType.APPLICATION_JSON).content("{\"score\":88,\"assignedTo\":2}")).andExpect(status().isOk());
  Map<String,Object> privateAccess=json.readValue("{\"moduleSharing\":{\"leads\":{\"read\":\"OWNER\",\"write\":\"OWNER\"}}}",Map.class);when(verifier.verify("private")).thenReturn(accessActor(2,privateAccess));mvc.perform(get("/api/v1/leads/"+privateId).header("Authorization","Bearer private")).andExpect(status().isNotFound());jdbc.update("INSERT INTO crm_record_shares(company_id,module_key,record_id,user_id,access_level,created_by,created_at) VALUES('org-a','leads',?,2,'WRITE',1,CURRENT_TIMESTAMP)",privateId);mvc.perform(put("/api/v1/leads/"+privateId).header("Authorization","Bearer private").contentType(MediaType.APPLICATION_JSON).content("{\"score\":55,\"assignedTo\":1}")).andExpect(status().isOk());
 }
 @Test void hiddenFieldsCannotBeReadFilteredOrChangedThroughEchoedForms()throws Exception{
  long id=create("leads","sales",lead()).path("id").asLong();Map<String,Object> restrictions=json.readValue("{\"fieldPermissions\":{\"leads\":{\"email\":{\"read\":false,\"write\":false},\"score\":{\"read\":true,\"write\":false}}}}",Map.class);when(verifier.verify("restricted")).thenReturn(accessActor(2,restrictions));mvc.perform(get("/api/v1/leads/"+id).header("Authorization","Bearer restricted")).andExpect(status().isOk()).andExpect(jsonPath("$.email").doesNotExist());mvc.perform(get("/api/v1/leads").header("Authorization","Bearer restricted").param("filter","{\"field\":\"email\",\"operator\":\"EQ\",\"value\":\"ada@example.test\"}")).andExpect(status().isBadRequest());mvc.perform(put("/api/v1/leads/"+id).header("Authorization","Bearer restricted").contentType(MediaType.APPLICATION_JSON).content("{\"score\":80}")).andExpect(status().isForbidden());mvc.perform(put("/api/v1/leads/"+id).header("Authorization","Bearer restricted").contentType(MediaType.APPLICATION_JSON).content("{\"score\":0,\"firstName\":\"Updated\"}")).andExpect(status().isOk());
 }
 private Actor accessActor(long id,Map<String,Object> access){return new Actor(id,"org-a",Collections.singleton("ROLE_SALES"),new HashSet<>(Arrays.asList("READ_CUSTOMERS","WRITE_CUSTOMERS","READ_DEALS","WRITE_DEALS")),"test",null,new AccessContext(access));}
 @Test void creationReceiptReplaysOnlyItsIdAndRejectsChangedBodyAfterAResponseIsLost()throws Exception{
  String key="import:sample-run:1";JsonNode first=json.readTree(mvc.perform(post("/api/v1/leads").header("Authorization","Bearer sales").header("Idempotency-Key",key).contentType(MediaType.APPLICATION_JSON).content(lead())).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());mvc.perform(post("/api/v1/leads").header("Authorization","Bearer sales").header("Idempotency-Key",key).contentType(MediaType.APPLICATION_JSON).content(lead())).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(first.path("id").asInt())).andExpect(jsonPath("$.idempotentReplay").value(true)).andExpect(jsonPath("$.email").doesNotExist());assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM leads",Integer.class));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM crm_creation_receipts",Integer.class));mvc.perform(post("/api/v1/leads").header("Authorization","Bearer sales").header("Idempotency-Key",key).contentType(MediaType.APPLICATION_JSON).content(lead().replace("Ada","Changed"))).andExpect(status().isConflict());
 }
 @Test void failedCreationRollsBackItsReceiptAndCanBeCorrectedWithTheSameKey()throws Exception{
  mvc.perform(post("/api/v1/contacts").header("Authorization","Bearer sales").header("Idempotency-Key","import:sample-run:2").contentType(MediaType.APPLICATION_JSON).content("{\"firstName\":\"Missing last name\"}")).andExpect(status().isBadRequest());assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM crm_creation_receipts",Integer.class));mvc.perform(post("/api/v1/contacts").header("Authorization","Bearer sales").header("Idempotency-Key","import:sample-run:2").contentType(MediaType.APPLICATION_JSON).content("{\"firstName\":\"Recovered\",\"lastName\":\"Import\"}")).andExpect(status().isCreated());assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM customers",Integer.class));
 }
 @Test void failedConversionCanResumeFromItsPersistedOperationWithoutTheBrowserRequestKey()throws Exception{
  long id=create("leads","sales",lead()).path("id").asLong();when(sales.createDeal(anyString(),anyMap())).thenThrow(new IllegalStateException("offline")).thenReturn(Collections.singletonMap("id",88L));JsonNode failed=convert(id,"resume-conversion","{\"createDeal\":true,\"deal\":{\"value\":100,\"expectedCloseDate\":\"2027-01-01\"}}");mvc.perform(get("/api/v1/leads/"+id+"/conversion").header("Authorization","Bearer sales")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FAILED"));mvc.perform(post("/api/v1/lead-conversions/"+failed.path("operationId").asLong()+"/retry").header("Authorization","Bearer sales")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETE")).andExpect(jsonPath("$.dealId").value(88));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM customers",Integer.class));
 }
 @Test void genericActivityAliasCannotBypassTaskFieldOrSharingRestrictions()throws Exception{
  long id=create("tasks","sales","{\"subject\":\"Private task\"}").path("id").asLong();Map<String,Object> scope=json.readValue("{\"moduleSharing\":{\"tasks\":{\"read\":\"OWNER\",\"write\":\"OWNER\"}}}",Map.class);when(verifier.verify("restricted")).thenReturn(accessActor(2,scope));mvc.perform(get("/api/v1/activities").header("Authorization","Bearer restricted")).andExpect(status().isForbidden());mvc.perform(get("/api/v1/tasks/"+id).header("Authorization","Bearer restricted")).andExpect(status().isOk());
 }
 private JsonNode samples(String token,String action)throws Exception{return json.readTree(mvc.perform(post("/api/v1/setup/sample-data/customer").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON).content("{\"action\":\""+action+"\"}")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());}
 private JsonNode convert(long id,String key,String request)throws Exception{return json.readTree(mvc.perform(post("/api/v1/leads/"+id+"/convert").header("Authorization","Bearer sales").header("Idempotency-Key",key).contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());}
}
