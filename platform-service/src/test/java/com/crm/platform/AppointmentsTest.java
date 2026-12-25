package com.crm.platform;
import com.crm.common.api.ApiException;
import com.crm.common.records.ReferenceClient;
import com.crm.common.security.*;
import com.crm.platform.service.PlatformRecords;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:appointment-tests;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE","spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","eureka.client.enabled=false","spring.cloud.discovery.enabled=false","app.jwt.secret=test-only-64-byte-signing-material-abcdefghijklmnopqrstuvwxyz-0123456789","crm.outbox.enabled=false","crm.sample-data.dispatch-enabled=false"})
class AppointmentsTest {
 @Autowired PlatformRecords records;@Autowired JdbcTemplate jdbc;@MockBean ReferenceClient references;ActorContext.Scope scope;
 Map<String,Object> map(Object... values){Map<String,Object> out=new LinkedHashMap<>();for(int i=0;i<values.length;i+=2)out.put(values[i].toString(),values[i+1]);return out;}
 long id(Map<String,Object> row){return ((Number)row.get("id")).longValue();}
 @BeforeEach void before(){jdbc.update("DELETE FROM crm_record_fields");jdbc.update("DELETE FROM crm_records");jdbc.update("DELETE FROM appointment_guards");scope=ActorContext.with(new Actor(1,"company-a",Collections.singleton("ROLE_ADMIN"),Collections.emptySet(),"user"));}
 @AfterEach void after(){scope.close();}
 Map<String,Object> service(){return records.create("services",map("name","Consultation","durationMinutes",30,"price",100,"currency","INR","active",true));}
 Map<String,Object> appointment(long service,String start){return records.create("appointments",map("subject","Fixture booking","serviceId",service,"contactId",12,"assignedTo",2,"startTime",start,"status","BOOKED"));}
 @Test void serviceDurationCreatesCorrectEndAndConflictsPreventDoubleBooking(){long service=id(service());Map<String,Object> first=appointment(service,"2027-01-01T10:00:00Z");assertEquals("2027-01-01T10:30",first.get("endTime"));assertEquals(409,assertThrows(ApiException.class,()->appointment(service,"2027-01-01T10:15:00Z")).getStatus());assertNotNull(appointment(service,"2027-01-01T10:30:00Z"));}
 @Test void cancelledAppointmentsReleaseTheSlot(){long service=id(service());Map<String,Object> first=appointment(service,"2027-01-01T10:00:00Z");first.put("status","CANCELLED");records.update("appointments",id(first),first);assertNotNull(appointment(service,"2027-01-01T10:00:00Z"));assertThrows(ApiException.class,()->records.update("appointments",id(first),first));}
 @Test void inactiveServicesAndPastBookingsAreRejected(){Map<String,Object> service=service();service.put("active",false);records.update("services",id(service),service);assertThrows(ApiException.class,()->appointment(id(service),"2027-01-01T10:00:00Z"));assertThrows(ApiException.class,()->appointment(id(service()),"2020-01-01T10:00:00Z"));}
 @Test void invalidServiceDurationsDoNotPersist(){assertThrows(ApiException.class,()->records.create("services",map("name","Bad","durationMinutes",0,"active",true)));assertThrows(ApiException.class,()->records.create("services",map("name","Bad","durationMinutes",4294967326L,"active",true)));assertThrows(ApiException.class,()->records.create("services",map("name","Bad","durationMinutes","1.5","active",true)));assertEquals(0,records.list("services",0,30,null,null,null).getTotalElements());}
}
