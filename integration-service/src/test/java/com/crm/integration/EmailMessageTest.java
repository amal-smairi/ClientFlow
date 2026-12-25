package com.crm.integration;
import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import com.crm.integration.entity.EmailMessage;
import com.crm.integration.service.EmailMessageService;
import com.crm.integration.repository.EmailMessageRepository;
import com.crm.integration.client.MessageRecordClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
@DataJpaTest(properties={"spring.datasource.url=jdbc:h2:mem:email_messages;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","spring.jpa.database-platform=org.hibernate.dialect.H2Dialect","spring.jpa.hibernate.ddl-auto=validate","spring.jpa.show-sql=false","eureka.client.enabled=false","crm.outbox.enabled=false"})
@AutoConfigureTestDatabase(replace=AutoConfigureTestDatabase.Replace.NONE)
@Import({EmailMessageService.class,EmailMessageTest.Config.class})
class EmailMessageTest {
 @TestConfiguration static class Config {@Bean ObjectMapper mapper(){return new ObjectMapper();}}
 @MockBean MessageRecordClient records;@Autowired EmailMessageService messages;@Autowired EmailMessageRepository repository;
 private ActorContext.Scope scope;
 @BeforeEach void actor(){scope=ActorContext.with(actor("a",7));}
 @AfterEach void close(){scope.close();}
 private Actor actor(String company,long user){return new Actor(user,company,Collections.singleton("ROLE_USER"),Collections.singleton("WRITE_CUSTOMERS"),null);}
 private Map<String,Object> body(){Map<String,Object> body=new LinkedHashMap<>();body.put("to","sri@example.invalid");body.put("subject","Follow up");body.put("body","Thank you for your time");return body;}
 @Test void queueHasDurableScheduleAndIdempotentHistory(){Map<String,Object> body=body();LocalDateTime future=LocalDateTime.now(ZoneOffset.UTC).plusDays(1).withNano(0);body.put("scheduledAt",future.toString());Map<String,Object> first=messages.create("followup-1",body),retry=messages.create("followup-1",body);assertEquals(first.get("id"),retry.get("id"));assertEquals("SCHEDULED",first.get("status"));EmailMessage row=repository.findById((Long)first.get("id")).get();assertEquals(future,row.getAvailableAt());assertTrue(repository.due(LocalDateTime.now(ZoneOffset.UTC),org.springframework.data.domain.PageRequest.of(0,25)).isEmpty());assertEquals(1,messages.list(0,25,null,null).getTotalElements());body.put("subject","Different");assertEquals(409,assertThrows(ApiException.class,()->messages.create("followup-1",body)).getStatus());}
 @Test void historyCancelAndReferencesRespectOwnerAndCompany(){Map<String,Object> body=body();body.put("referenceModule","contacts");body.put("referenceId",11);when(records.record("contacts",11)).thenReturn(Collections.singletonMap("companyId","a"));Map<String,Object> first=messages.create("followup-2",body);long id=(Long)first.get("id");try(ActorContext.Scope ignored=ActorContext.with(actor("a",8))){assertThrows(ApiException.class,()->messages.get(id));assertEquals(0,messages.list(0,25,null,null).getTotalElements());assertThrows(ApiException.class,()->messages.cancel(id));}try(ActorContext.Scope ignored=ActorContext.with(actor("b",7))){assertThrows(ApiException.class,()->messages.get(id));}assertEquals("CANCELLED",messages.cancel(id).get("status"));assertThrows(ApiException.class,()->messages.cancel(id));}
 @Test void invalidReferencesAndFieldsCannotBeQueued(){Map<String,Object> body=body();body.put("referenceModule","contacts");body.put("referenceId",11);when(records.record("contacts",11)).thenReturn(Collections.singletonMap("companyId","b"));assertThrows(ApiException.class,()->messages.create("foreign",body));body.remove("referenceModule");body.remove("referenceId");body.put("subject","Header\r\nInjected");assertThrows(IllegalArgumentException.class,()->messages.create("header",body));}
}
