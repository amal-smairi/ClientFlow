package com.crm.workflow;

import com.crm.common.api.PageResponse;
import com.crm.common.security.*;
import com.crm.workflow.process.*;
import com.crm.workflow.service.CriteriaEvaluator;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.*;
import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties={"spring.datasource.url=jdbc:h2:mem:process-workqueue;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","spring.jpa.database-platform=org.hibernate.dialect.H2Dialect","spring.jpa.hibernate.ddl-auto=validate","spring.jpa.show-sql=false","eureka.client.enabled=false","crm.outbox.enabled=false"})
@AutoConfigureTestDatabase(replace=AutoConfigureTestDatabase.Replace.NONE)
@Import({ProcessDefinitionService.class,ProcessRuntime.class,ProcessQueue.class,ProcessAccess.class,ProcessValidator.class,CriteriaEvaluator.class,ProcessWorkqueueTest.Config.class})
class ProcessWorkqueueTest {
 @TestConfiguration static class Config {@Bean ObjectMapper mapper(){return new ObjectMapper();}}
 @MockBean ProcessSourceClient source;@MockBean ProcessDirectoryClient directory;
 @Autowired ProcessRuntime runtime;@Autowired ProcessInstanceRepository instances;@Autowired ProcessParticipantRepository participants;@Autowired ProcessDefinitionRepository definitions;
 private ActorContext.Scope scope;
 @BeforeEach void setup(){scope=ActorContext.with(actor("a",7,true,"READ_CUSTOMERS"));}
 @AfterEach void close(){scope.close();}
 private Actor actor(String company,long uid,boolean admin,String... permissions){return new Actor(uid,company,Collections.singleton(admin?"ROLE_ADMIN":"ROLE_USER"),new HashSet<>(Arrays.asList(permissions)),null);}
 private ProcessInstance instance(String company,long user,String module,String kind,String status){ProcessDefinition definition=new ProcessDefinition();definition.setCompanyId(company);definition.setName("Queue fixture");definition.setKind(kind);definition.setModule(module);definition.setDefinition("{}");definition.setCreatedBy(user);definitions.saveAndFlush(definition);ProcessInstance row=new ProcessInstance();row.setCompanyId(company);row.setDefinitionId(definition.getId());row.setPublishedVersion(1);row.setKind(kind);row.setModule(module);row.setRecordId(11L);row.setCreatedBy(user);row.setIdempotencyKey(UUID.randomUUID().toString());row.setContextJson("{}");row.setStatus(status);row.setState("New");return instances.saveAndFlush(row);}
 @Test void adminMineAndActiveApplyToRowsAndFullCountBeforePagination(){ProcessInstance mine=instance("a",7,"leads","BLUEPRINT","ACTIVE");instance("a",7,"leads","BLUEPRINT","ACTION_FAILED");instance("a",7,"leads","BLUEPRINT","COMPLETED");instance("a",7,"leads","BLUEPRINT","CANCELLED");instance("a",8,"leads","BLUEPRINT","ACTIVE");instance("b",7,"leads","BLUEPRINT","ACTIVE");instance("a",7,"leads","CADENCE","RUNNING");PageResponse<Map<String,Object>> first=runtime.list("BLUEPRINT",0,1,true,true);assertEquals(2,first.getTotalElements());assertEquals(2,first.getTotalPages());assertEquals(1,first.getContent().size());PageResponse<Map<String,Object>> second=runtime.list("BLUEPRINT",1,1,true,true);assertEquals(mine.getId(),second.getContent().get(0).get("id"));assertEquals(2,second.getTotalElements());assertEquals(5,runtime.list("BLUEPRINT",0,25).getTotalElements());}
 @Test void mineNeverIncludesAnotherCreatorsParticipantOrBroadensSourcePermission(){ProcessInstance another=instance("a",8,"leads","BLUEPRINT","ACTIVE");ProcessParticipant participant=new ProcessParticipant();participant.setInstanceId(another.getId());participant.setUserId(7L);participants.saveAndFlush(participant);instance("a",7,"leads","BLUEPRINT","ACTIVE");instance("a",7,"deals","BLUEPRINT","ACTIVE");try(ActorContext.Scope member=ActorContext.with(actor("a",7,false,"READ_CUSTOMERS"))){assertEquals(1,runtime.list("BLUEPRINT",0,25,true,true).getTotalElements());assertEquals(2,runtime.list("BLUEPRINT",0,25,false,true).getTotalElements());}try(ActorContext.Scope denied=ActorContext.with(actor("a",7,false,"READ_CAMPAIGNS"))){assertEquals(0,runtime.list("BLUEPRINT",0,25,true,true).getTotalElements());}try(ActorContext.Scope foreign=ActorContext.with(actor("b",7,false,"READ_CUSTOMERS"))){assertEquals(0,runtime.list("BLUEPRINT",0,25,true,true).getTotalElements());}}
}
