package com.crm.support;
import com.crm.common.api.ApiException;
import com.crm.common.events.DomainEvents;
import com.crm.common.security.*;
import com.crm.support.entity.*;
import com.crm.support.service.TicketService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
@DataJpaTest(properties={"spring.datasource.url=jdbc:h2:mem:cases;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","spring.jpa.database-platform=org.hibernate.dialect.H2Dialect","spring.jpa.hibernate.ddl-auto=validate","spring.jpa.show-sql=false","eureka.client.enabled=false","crm.outbox.enabled=false"})
@AutoConfigureTestDatabase(replace=AutoConfigureTestDatabase.Replace.NONE)
@Import({TicketService.class,CaseJourneyTest.Config.class})
class CaseJourneyTest {
 @TestConfiguration static class Config {@Bean DomainEvents events(JdbcTemplate jdbc){return new DomainEvents(jdbc,new ObjectMapper());}}
 @org.springframework.boot.test.mock.mockito.MockBean com.crm.support.service.SupportReferenceVerifier references;
 @Autowired TicketService service;@Autowired JdbcTemplate jdbc;
 private ActorContext.Scope scope;
 @BeforeEach void actor(){scope=ActorContext.with(actor("a",7,false));}
 @AfterEach void close(){scope.close();}
 private Actor actor(String company,long id,boolean admin){return new Actor(id,company,Collections.singleton(admin?"ROLE_ADMIN":"ROLE_USER"),new HashSet<>(Arrays.asList("READ_TICKETS","WRITE_TICKETS","DELETE_TICKETS")),null);}
 private Map<String,Object> body(){Map<String,Object> b=new LinkedHashMap<>();b.put("subject","Unable to access portal");b.put("description","Portal login returns an error");b.put("status","OPEN");b.put("priority","URGENT");return b;}
 @Test void caseResponseResolutionAndReopenPreserveSlaAndAudit(){Ticket t=service.create(body());assertEquals(7L,t.getCreatedBy());assertEquals(7L,t.getAssignedTo());assertEquals(t.getCreatedAt().plusHours(4),t.getSlaDeadline());assertEquals(t.getCreatedAt().plusHours(1),t.getFirstResponseDeadline());TicketResponse r=service.addResponse(t.getId(),"We are investigating");assertEquals(7L,r.getRespondedBy());assertEquals("AGENT",r.getResponderType());assertEquals(r.getCreatedAt(),t.getFirstResponseTime());assertEquals(Ticket.TicketStatus.IN_PROGRESS,t.getStatus());service.status(t.getId(),"RESOLVED");assertNotNull(t.getResolvedAt());assertNotNull(t.getResolutionTime());assertEquals("MET",t.getSlaStatus());service.status(t.getId(),"CLOSED");assertThrows(ApiException.class,()->service.addResponse(t.getId(),"Cannot add closed response"));service.status(t.getId(),"OPEN");assertNull(t.getResolvedAt());assertNull(t.getResolutionTime());assertEquals(1,service.responses(t.getId()).size());assertTrue(service.timeline(t.getId()).size()>=5);assertTrue(jdbc.queryForObject("select count(*) from crm_outbox where company_id='a'",Integer.class)>=5);}
 @Test void rejectsOtherOrganizationAndOtherOwnersChanges(){Ticket t=service.create(body());try(ActorContext.Scope ignored=ActorContext.with(actor("b",7,false))){assertThrows(ApiException.class,()->service.get(t.getId()));assertEquals(0,service.list(0,25,null,null,null).getTotalElements());}try(ActorContext.Scope ignored=ActorContext.with(actor("a",8,false))){assertThrows(ApiException.class,()->service.update(t.getId(),Collections.singletonMap("subject","Taken over")));assertThrows(ApiException.class,()->service.addResponse(t.getId(),"Not owner"));}}
 @Test void softDeleteRestoreAndTypedFiltersAreReal(){Ticket t=service.create(body());assertEquals(1,service.list(0,25,null,null,"{\"field\":\"priority\",\"operator\":\"EQ\",\"value\":\"URGENT\"}").getTotalElements());service.delete(t.getId());assertEquals(0,service.list(0,25,null,null,null).getTotalElements());try(ActorContext.Scope ignored=ActorContext.with(actor("a",1,true))){assertEquals(1,service.recycle().size());service.restore(t.getId());assertEquals(1,service.list(0,25,null,null,null).getTotalElements());}}
 @Test void malformedFiltersAndInvalidTransitionsFail(){Ticket t=service.create(body());assertThrows(ApiException.class,()->service.status(t.getId(),"CLOSED"));assertThrows(ApiException.class,()->service.list(0,25,null,null,"{\"field\":\"companyId\",\"operator\":\"EQ\",\"value\":\"b\"}"));assertThrows(ApiException.class,()->service.addResponse(t.getId()," "));}
 @Autowired org.springframework.transaction.PlatformTransactionManager transactionManager;
 @Test void repeatedCreateRequestKeyCreatesOneRecord() throws Throwable {
  com.crm.common.api.IdempotentCreationAspect aspect=new com.crm.common.api.IdempotentCreationAspect(jdbc,transactionManager);
  org.aspectj.lang.ProceedingJoinPoint call=mock(org.aspectj.lang.ProceedingJoinPoint.class);
  when(call.proceed()).thenAnswer(invocation->service.create(body()));
  try {
   request("import:sample:1","{\"name\":\"one\"}");Object first=aspect.create(call);long id=((Ticket)first).getId();
   request("import:sample:1","{\"name\":\"one\"}");com.crm.common.api.CreationReplay replay=assertThrows(com.crm.common.api.CreationReplay.class,()->aspect.create(call));assertEquals(id,replay.getRecordId());verify(call,times(1)).proceed();
   assertEquals(1,service.list(0,25,null,null,null).getTotalElements());
   request("import:sample:1","{\"name\":\"different\"}");assertEquals(409,assertThrows(ApiException.class,()->aspect.create(call)).getStatus());
   assertTrue(com.crm.support.controller.TicketController.class.getMethod("create",Map.class).isAnnotationPresent(com.crm.common.api.IdempotentCreate.class));
  } finally {org.springframework.web.context.request.RequestContextHolder.resetRequestAttributes();}
 }
 private void request(String key,String json){org.springframework.mock.web.MockHttpServletRequest request=new org.springframework.mock.web.MockHttpServletRequest("POST","/api/v1/tickets");request.addHeader("Idempotency-Key",key);request.setContent(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(new org.springframework.web.context.request.ServletRequestAttributes(request));}

}
