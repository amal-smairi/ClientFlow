package com.crm.marketing;
import com.crm.common.api.ApiException;
import com.crm.common.events.DomainEvents;
import com.crm.common.security.*;
import com.crm.marketing.entity.*;
import com.crm.marketing.service.CampaignService;
import com.crm.marketing.delivery.*;
import com.crm.marketing.client.CampaignSourceClient;
import com.crm.marketing.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
@DataJpaTest(properties={"spring.datasource.url=jdbc:h2:mem:campaigns;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","spring.jpa.database-platform=org.hibernate.dialect.H2Dialect","spring.jpa.hibernate.ddl-auto=validate","spring.jpa.show-sql=false","eureka.client.enabled=false","crm.outbox.enabled=false"})
@AutoConfigureTestDatabase(replace=AutoConfigureTestDatabase.Replace.NONE)
@Import({CampaignService.class,CampaignMembershipService.class,CampaignSendService.class,UnsubscribeService.class,CampaignJourneyTest.Config.class})
class CampaignJourneyTest {
 @TestConfiguration static class Config {@Bean SystemDelegation delegation(){return new SystemDelegation(new TokenCodec("test-signing-secret-with-at-least-sixty-four-bytes-for-unsubscribe-tests"),"marketing-service");}@Bean UnsubscribeTokens tokens(){return new UnsubscribeTokens("test-signing-secret-with-at-least-sixty-four-bytes-for-unsubscribe-tests",new ObjectMapper());}@Bean DomainEvents events(JdbcTemplate jdbc){return new DomainEvents(jdbc,new ObjectMapper());}}
 @Autowired UnsubscribeService unsubscribe;@Autowired UnsubscribeTokens tokens;@Autowired CampaignSuppressionRepository suppressions;
 @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
 @Autowired CampaignService campaigns;@Autowired CampaignMembershipService memberships;@Autowired CampaignSendService sends;@Autowired CampaignDeliveryRepository deliveries;
 @MockBean CampaignSourceClient source;
 private ActorContext.Scope scope;
 @BeforeEach void actor(){scope=ActorContext.with(actor("a",7,false));}
 @AfterEach void close(){scope.close();}
 private Actor actor(String company,long id,boolean admin){return new Actor(id,company,Collections.singleton(admin?"ROLE_ADMIN":"ROLE_USER"),new HashSet<>(Arrays.asList("READ_CAMPAIGNS","WRITE_CAMPAIGNS","DELETE_CAMPAIGNS","READ_CUSTOMERS")),null);}
 private Map<String,Object> body(){Map<String,Object> b=new LinkedHashMap<>();b.put("name","Launch followup");b.put("type","EMAIL");b.put("status","DRAFT");return b;}
 private Map<String,Object> contact(long id,String email){Map<String,Object> b=new LinkedHashMap<>();b.put("id",id);b.put("companyId","a");b.put("email",email);b.put("firstName","Sri");return b;}
 @Test void membershipsPreserveOptOutAndQueueOnlyActiveDeduplicatedTargets(){Campaign c=campaigns.create(body());when(source.record("contacts",11L)).thenReturn(contact(11L,"sri@example.invalid"));when(source.record("contacts",12L)).thenReturn(contact(12L,"sri@example.invalid"));when(source.record("contacts",13L)).thenReturn(contact(13L,"other@example.invalid"));List<CampaignMember> members=memberships.add(c.getId(),"contacts",Arrays.asList(11L,12L,13L));memberships.status(c.getId(),members.get(2).getId(),"UNSUBSCRIBED");assertEquals("UNSUBSCRIBED",memberships.add(c.getId(),"contacts",Collections.singletonList(13L)).get(0).getStatus());campaigns.status(c.getId(),"ACTIVE");Map<String,Object> content=new LinkedHashMap<>();content.put("subject","Launch news");content.put("body","Thank you");Map<String,Object> first=sends.queue(c.getId(),"launch-1",content),retry=sends.queue(c.getId(),"launch-1",content);assertEquals(first.get("id"),retry.get("id"));List<CampaignDelivery> queued=deliveries.findByRunIdAndCompanyIdOrderById((Long)first.get("id"),"a");assertEquals(2,queued.size());assertEquals(1,queued.stream().filter(d->"SKIPPED".equals(d.getStatus())).count());assertEquals(1,queued.stream().filter(d->"PENDING".equals(d.getStatus())).count());content.put("body","Changed");assertEquals(409,assertThrows(ApiException.class,()->sends.queue(c.getId(),"launch-1",content)).getStatus());assertEquals(0,c.getSentCount());}
 @Test void ownershipOrganizationAndSoftDeleteAreEnforced(){Campaign c=campaigns.create(body());try(ActorContext.Scope ignored=ActorContext.with(actor("b",7,false))){assertThrows(ApiException.class,()->campaigns.get(c.getId()));assertEquals(0,campaigns.list(0,25,null,null,null).getTotalElements());}try(ActorContext.Scope ignored=ActorContext.with(actor("a",8,false))){assertThrows(ApiException.class,()->campaigns.update(c.getId(),Collections.singletonMap("name","Other owner")));}campaigns.delete(c.getId());assertEquals(0,campaigns.list(0,25,null,null,null).getTotalElements());try(ActorContext.Scope ignored=ActorContext.with(actor("a",1,true))){assertEquals(1,campaigns.recycle().size());campaigns.restore(c.getId());assertEquals(1,campaigns.list(0,25,null,null,null).getTotalElements());}}
 @Test void sendRequiresActiveEmailCampaignAndMembers(){Campaign c=campaigns.create(body());Map<String,Object> content=new LinkedHashMap<>();content.put("subject","News");content.put("body","Hello");assertThrows(ApiException.class,()->sends.queue(c.getId(),"inactive",content));campaigns.status(c.getId(),"ACTIVE");assertThrows(ApiException.class,()->sends.queue(c.getId(),"no-members",content));assertThrows(ApiException.class,()->campaigns.status(c.getId(),"DRAFT"));}
 @Test void signedPublicOptOutSuppressesSameEmailAcrossCompanyCampaigns(){Campaign first=campaigns.create(body()),second=campaigns.create(body());when(source.record("contacts",11L)).thenReturn(contact(11L,"sri@example.invalid"));CampaignMember one=memberships.add(first.getId(),"contacts",Collections.singletonList(11L)).get(0);memberships.add(second.getId(),"contacts",Collections.singletonList(11L));String token=tokens.issue("a",first.getId(),one.getId());try(ActorContext.Scope anonymous=ActorContext.with(null)){assertEquals(true,unsubscribe.preview(token).get("canUnsubscribe"));unsubscribe.unsubscribe(token);assertEquals("UNSUBSCRIBED",unsubscribe.preview(token).get("status"));assertEquals("PENDING",unsubscribe.preview(token).get("globalSuppressionStatus"));assertThrows(ApiException.class,()->unsubscribe.unsubscribe(token+"x"));}assertEquals("UNSUBSCRIBED",memberships.list(second.getId(),0,25).getContent().get(0).get("status"));assertTrue(suppressions.existsByCompanyIdAndEmail("a","sri@example.invalid"));}
 @Test void scheduledSendPersistsDueTimeAndImmutableUnsubscribeLink(){Campaign c=campaigns.create(body());when(source.record("contacts",11L)).thenReturn(contact(11L,"sri@example.invalid"));memberships.add(c.getId(),"contacts",Collections.singletonList(11L));Map<String,Object> content=new LinkedHashMap<>();content.put("subject","Scheduled news");content.put("body","Hello");java.time.LocalDateTime future=java.time.LocalDateTime.now(java.time.ZoneOffset.UTC).plusDays(1).withNano(0);content.put("scheduledAt",future.toString());Map<String,Object> run=sends.queue(c.getId(),"scheduled-1",content);assertEquals("SCHEDULED",run.get("status"));assertEquals(future,run.get("scheduledAt"));assertEquals(Campaign.CampaignStatus.SCHEDULED,c.getStatus());CampaignDelivery delivery=deliveries.findByRunIdAndCompanyIdOrderById((Long)run.get("id"),"a").get(0);assertEquals(future,delivery.getAvailableAt());assertTrue(delivery.getUnsubscribeUrl().startsWith("http://localhost:5173/unsubscribe?token="));assertEquals("a",tokens.verify(delivery.getUnsubscribeUrl().split("token=")[1]).companyId);assertTrue(deliveries.due(java.time.LocalDateTime.now(java.time.ZoneOffset.UTC),org.springframework.data.domain.PageRequest.of(0,25)).isEmpty());}

 @Autowired org.springframework.transaction.PlatformTransactionManager transactionManager;
 @Test void repeatedCreateRequestKeyCreatesOneRecord() throws Throwable {
  com.crm.common.api.IdempotentCreationAspect aspect=new com.crm.common.api.IdempotentCreationAspect(jdbc,transactionManager);
  org.aspectj.lang.ProceedingJoinPoint call=mock(org.aspectj.lang.ProceedingJoinPoint.class);
  when(call.proceed()).thenAnswer(invocation->campaigns.create(body()));
  try {
   request("import:sample:1","{\"name\":\"one\"}");Object first=aspect.create(call);long id=((Campaign)first).getId();
   request("import:sample:1","{\"name\":\"one\"}");com.crm.common.api.CreationReplay replay=assertThrows(com.crm.common.api.CreationReplay.class,()->aspect.create(call));assertEquals(id,replay.getRecordId());verify(call,times(1)).proceed();
   assertEquals(1,campaigns.list(0,25,null,null,null).getTotalElements());
   request("import:sample:1","{\"name\":\"different\"}");assertEquals(409,assertThrows(ApiException.class,()->aspect.create(call)).getStatus());
   assertTrue(com.crm.marketing.controller.CampaignController.class.getMethod("create",Map.class).isAnnotationPresent(com.crm.common.api.IdempotentCreate.class));
  } finally {org.springframework.web.context.request.RequestContextHolder.resetRequestAttributes();}
 }
 private void request(String key,String json){org.springframework.mock.web.MockHttpServletRequest request=new org.springframework.mock.web.MockHttpServletRequest("POST","/api/v1/campaigns");request.addHeader("Idempotency-Key",key);request.setContent(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(new org.springframework.web.context.request.ServletRequestAttributes(request));}

}
