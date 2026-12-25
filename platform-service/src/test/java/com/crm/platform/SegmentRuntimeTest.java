package com.crm.platform;

import com.crm.common.security.*;
import com.crm.platform.service.*;
import com.fasterxml.jackson.databind.*;
import java.net.URLDecoder;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:segment-runtime-tests;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE","spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","eureka.client.enabled=false","spring.cloud.discovery.enabled=false","app.jwt.secret=test-only-64-byte-signing-material-abcdefghijklmnopqrstuvwxyz-0123456789","crm.outbox.enabled=false","crm.sample-data.dispatch-enabled=false","crm.imports.dispatch-enabled=false","crm.webforms.dispatch-enabled=false"})
class SegmentRuntimeTest {
 @Autowired PlatformRecords records;@Autowired DeveloperRecordClient source;@Autowired JdbcTemplate jdbc;@Autowired ObjectMapper json;@Autowired MockMvc mvc;@MockBean ActorVerifier verifier;
 private ActorContext.Scope scope;private MockRestServiceServer remote;
 @BeforeEach void setup(){jdbc.update("DELETE FROM crm_record_shares");jdbc.update("DELETE FROM crm_record_fields");jdbc.update("DELETE FROM crm_records");Actor user=actor(Collections.emptyMap(),true);when(verifier.verify("owner")).thenReturn(user);scope=ActorContext.with(user);remote=MockRestServiceServer.createServer((RestTemplate)ReflectionTestUtils.getField(source,"http"));}
 @AfterEach void close(){remote.verify();scope.close();}
 private Actor actor(Map<String,Object> access,boolean sourcePermission){Set<String> permissions=new HashSet<>(Arrays.asList("READ_CAMPAIGNS","WRITE_CAMPAIGNS"));if(sourcePermission)permissions.add("READ_CUSTOMERS");return new Actor(2,"company-a",Collections.singleton("ROLE_MARKETING"),permissions,"owner",null,new AccessContext(access));}
 private long saved(){Map<String,Object> row=records.create("segments",map("name","Large accounts","module","accounts","criteria",map("operator","AND","conditions",Arrays.asList(map("field","name","operator","CONTAINS","value","Acme"),map("field","annualRevenue","operator","GTE","value","100.01")))));return ((Number)row.get("id")).longValue();}
 @Test void resolutionQueriesLiveSourceWithOriginalBearerTypedFilterPaginationAndProjection()throws Exception{long id=saved();remote.expect(request->{assertEquals("/api/v1/accounts",request.getURI().getPath());assertEquals("Bearer owner",request.getHeaders().getFirst("Authorization"));Map<String,List<String>> params=UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams();assertEquals("2",params.get("page").get(0));assertEquals("2",params.get("size").get(0));JsonNode criteria=json.readTree(URLDecoder.decode(params.get("filter").get(0),"UTF-8"));assertEquals("AND",criteria.path("operator").asText());assertEquals("100.01",criteria.path("conditions").get(1).path("value").asText());}).andRespond(withSuccess("{\"content\":[{\"id\":41,\"name\":\"Acme\",\"annualRevenue\":\"123.45\",\"companyId\":\"company-a\",\"unrequested\":\"private\"}],\"totalElements\":9,\"totalPages\":5}",MediaType.APPLICATION_JSON));mvc.perform(post("/api/v1/platform/segments/"+id+"/resolve").header("Authorization","Bearer owner").contentType(MediaType.APPLICATION_JSON).content("{\"page\":2,\"size\":2,\"fields\":[\"name\",\"annualRevenue\"]}")).andExpect(status().isOk()).andExpect(jsonPath("$.number").value(2)).andExpect(jsonPath("$.totalElements").value(9)).andExpect(jsonPath("$.content[0].id").value(41)).andExpect(jsonPath("$.content[0].annualRevenue").value("123.45")).andExpect(jsonPath("$.content[0].unrequested").doesNotExist()).andExpect(jsonPath("$.content[0].companyId").doesNotExist());assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM crm_records WHERE module_key='accounts'",Integer.class));}
 @Test void changedSourceResultsAreNotSavedSampleMembers()throws Exception{long id=saved();remote.expect(request->assertEquals("Bearer owner",request.getHeaders().getFirst("Authorization"))).andRespond(withSuccess("{\"content\":[{\"id\":51,\"name\":\"Acme\",\"companyId\":\"company-a\"}],\"totalElements\":1,\"totalPages\":1}",MediaType.APPLICATION_JSON));resolve(id).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));remote.verify();remote.reset();remote.expect(request->assertEquals("Bearer owner",request.getHeaders().getFirst("Authorization"))).andRespond(withSuccess("{\"content\":[],\"totalElements\":0,\"totalPages\":0}",MediaType.APPLICATION_JSON));resolve(id).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));}
 @Test void revokedSourceFieldOrModulePermissionRejectsBeforeFetchingMembers()throws Exception{long id=saved();when(verifier.verify("owner")).thenReturn(actor(map("fieldPermissions",map("accounts",map("annualRevenue",map("read",false)))),true));resolve(id).andExpect(status().isForbidden());mvc.perform(get("/api/v1/platform/records/segments/"+id).header("Authorization","Bearer owner")).andExpect(status().isOk()).andExpect(jsonPath("$.criteria").doesNotExist()).andExpect(jsonPath("$.configurationRestricted").value(true));when(verifier.verify("owner")).thenReturn(actor(Collections.emptyMap(),false));resolve(id).andExpect(status().isForbidden());}
 @Test void sourceFailureIsAnErrorAndForeignCompanyRowsAreRejected()throws Exception{long id=saved();remote.expect(request->{}).andRespond(withServerError());resolve(id).andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.content").doesNotExist());remote.verify();remote.reset();remote.expect(request->{}).andRespond(withSuccess("{\"content\":[{\"id\":99,\"name\":\"Foreign\",\"companyId\":\"company-b\"}],\"totalElements\":1,\"totalPages\":1}",MediaType.APPLICATION_JSON));resolve(id).andExpect(status().isServiceUnavailable());}
 @Test void callersCannotOverrideSavedCriteriaOrQueryAnotherTenantSegment()throws Exception{long id=saved();mvc.perform(post("/api/v1/platform/segments/"+id+"/resolve").header("Authorization","Bearer owner").contentType(MediaType.APPLICATION_JSON).content("{\"module\":\"leads\",\"filter\":{}}" )).andExpect(status().isBadRequest());when(verifier.verify("owner")).thenReturn(new Actor(2,"company-b",Collections.singleton("ROLE_ADMIN"),Collections.emptySet(),"owner"));resolve(id).andExpect(status().isNotFound());}
 private org.springframework.test.web.servlet.ResultActions resolve(long id)throws Exception{return mvc.perform(post("/api/v1/platform/segments/"+id+"/resolve").header("Authorization","Bearer owner").contentType(MediaType.APPLICATION_JSON).content("{\"fields\":[\"name\"]}"));}
 private static Map<String,Object> map(Object... values){Map<String,Object> out=new LinkedHashMap<>();for(int i=0;i<values.length;i+=2)out.put(values[i].toString(),values[i+1]);return out;}
}
