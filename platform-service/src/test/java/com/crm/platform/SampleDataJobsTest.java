package com.crm.platform;

import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import com.crm.platform.service.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:sample-job-tests;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE","spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","eureka.client.enabled=false","spring.cloud.discovery.enabled=false","app.jwt.secret=test-only-64-byte-signing-material-abcdefghijklmnopqrstuvwxyz-0123456789","crm.outbox.enabled=false","crm.sample-data.dispatch-enabled=false"})
class SampleDataJobsTest {
    @Autowired SampleDataJobs jobs;
    @Autowired OrganizationService organizations;
    @Autowired JdbcTemplate jdbc;
    ActorContext.Scope scope;
    MockRestServiceServer remote;

    @BeforeEach void before(){
        jdbc.update("DELETE FROM sample_data_jobs");jdbc.update("DELETE FROM organizations");
        scope=ActorContext.with(new Actor(1,"company-a",Collections.singleton("ROLE_ADMIN"),Collections.emptySet(),"user"));
        remote=MockRestServiceServer.createServer((RestTemplate)ReflectionTestUtils.getField(jobs,"http"));
    }
    @AfterEach void after(){scope.close();remote.verify();}
    Map<String,Object> setup(boolean samples){Map<String,Object> input=new LinkedHashMap<>();input.put("name","Fixture Ltd");input.put("phone","5555555555");input.put("currency","INR");input.put("loadSampleData",samples);return organizations.save(input);}
    void response(String service,String body){remote.expect(requestTo("http://localhost:8080/api/v1/setup/sample-data/"+service)).andExpect(method(HttpMethod.POST)).andExpect(jsonPath("$.ownerId").value(1)).andRespond(withSuccess(body,MediaType.APPLICATION_JSON));}

    @Test void noSamplesAreCreatedWithoutExplicitChoice(){setup(false);assertEquals("NOT_REQUESTED",jobs.status().get("status"));assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM sample_data_jobs",Integer.class));}
    @Test void optInQueuesExactlyOneResumableJob(){setup(true);jobs.request("CREATE");assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM sample_data_jobs",Integer.class));assertEquals("PENDING",jobs.status().get("status"));assertEquals("REQUESTED",organizations.current().get("sampleDataState"));}
    @Test void freshSetupIsRequired(){assertThrows(ApiException.class,()->jobs.request("CREATE"));}
    @Test void durableJobCallsBothServicesWithScopedDelegation(){setup(true);response("customer","{\"state\":\"COMPLETE\",\"records\":{\"contactId\":12}}");response("sales","{\"state\":\"COMPLETE\"}");jobs.processDueJobs();assertEquals("COMPLETE",jobs.status().get("status"));assertEquals("LOADED",organizations.current().get("sampleDataState"));jobs.processDueJobs();assertEquals(1,((Number)jobs.status().get("attempts")).intValue());}
    @Test void serviceFailureRemainsRetryableAndNeverClaimsLoaded(){setup(true);remote.expect(requestTo("http://localhost:8080/api/v1/setup/sample-data/customer")).andRespond(withServerError());jobs.processDueJobs();assertEquals("PENDING",jobs.status().get("status"));assertNotNull(jobs.status().get("lastError"));assertEquals("REQUESTED",organizations.current().get("sampleDataState"));}
    @Test void removalStopsAtEditedOrReferencedSamples(){setup(false);jobs.request("REMOVE");response("sales","{\"state\":\"CONFLICT\",\"conflicts\":[{\"module\":\"deals\",\"id\":7,\"reason\":\"Edited sample\"}]}");jobs.processDueJobs();assertEquals("FAILED",jobs.status().get("status"));assertEquals("FAILED",organizations.current().get("sampleDataState"));assertTrue(jobs.status().get("result").toString().contains("Edited sample"));}
    @Test void ordinaryUsersCannotRequestOrInspectSampleJobs(){setup(false);try(ActorContext.Scope user=ActorContext.with(new Actor(2,"company-a",Collections.singleton("ROLE_USER"),Collections.emptySet(),"user"))){assertEquals(403,assertThrows(ApiException.class,()->jobs.request("CREATE")).getStatus());assertThrows(ApiException.class,()->jobs.status());}}
}
