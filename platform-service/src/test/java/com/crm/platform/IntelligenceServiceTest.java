package com.crm.platform;

import com.crm.common.api.ApiException;
import com.crm.common.records.BaselineModuleResolver;
import com.crm.common.security.*;
import com.crm.platform.service.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class IntelligenceServiceTest {
 private DeveloperRecordClient records;
 private JdbcTemplate jdbc;
 private IntelligenceService service;
 private ActorContext.Scope scope;
 private Map<String,Object> map(Object... values){Map<String,Object> out=new LinkedHashMap<>();for(int i=0;i<values.length;i+=2)out.put(values[i].toString(),values[i+1]);return out;}
 private void actor(String permission){if(scope!=null)scope.close();scope=ActorContext.with(new Actor(7,"company-a",Collections.singleton("ROLE_SALES"),Collections.singleton(permission),"current-session"));}
 @BeforeEach void setup(){records=mock(DeveloperRecordClient.class);jdbc=mock(JdbcTemplate.class);service=new IntelligenceService(records,new BaselineModuleResolver(),jdbc,new MockEnvironment());actor("READ_DEALS");}
 @AfterEach void cleanup(){scope.close();}
 @Test void usersWithoutCrmReadAccessCannotRunOrInspectAssistance(){actor("WRITE_DEALS");assertEquals(403,assertThrows(ApiException.class,()->service.summary("deals",12)).getStatus());assertThrows(ApiException.class,()->service.extract("person@example.invalid"));assertThrows(ApiException.class,()->service.usage());verifyNoInteractions(records,jdbc);}
 @Test void deniedSourceRecordsNeverBecomeACompleteOrEmptySummary(){when(records.get("deals",12,null)).thenThrow(ApiException.forbidden());assertEquals(403,assertThrows(ApiException.class,()->service.summary("deals",12)).getStatus());verifyNoInteractions(jdbc);}
 @Test void summariesContainOnlyTheCurrentSourceProjectionAndUsageOmitsItsContents(){when(records.get("deals",12,null)).thenReturn(map("id",12,"name","Caller readable deal","value","9007199254740991.12345678","currency","INR"));Map<String,Object> result=service.summary("deals",12);assertEquals("COMPLETE",result.get("status"));assertTrue(result.get("text").toString().contains("9007199254740991.12345678"));assertFalse(result.get("text").toString().contains("owner email"));verify(jdbc).update(startsWith("INSERT INTO intelligence_usage"),anyString(),eq("company-a"),eq(7L),eq("record-summary"),eq("deals"),eq(12L),eq("COMPLETE"),eq("record-template-v1"));}
 @Test void historicalRatesUseOnlyMatchingReadablePipelineCurrencyAndMinimumOutcomes(){when(records.get(eq("deals"),eq(12L),anyList())).thenReturn(map("id",12,"stage","QUALIFICATION","pipelineId",3,"currency","INR"));List<Map<String,Object>> rows=new ArrayList<>();for(int i=0;i<12;i++)rows.add(map("id",i+100,"stage",i<6?"CLOSED_WON":"CLOSED_LOST","pipelineId",3,"currency","INR"));for(int i=0;i<20;i++)rows.add(map("id",i+200,"stage","CLOSED_WON","pipelineId",4,"currency","USD"));when(records.query(anyMap())).thenReturn(map("content",rows,"totalElements",32,"totalPages",1));Map<String,Object> result=service.prediction(12);assertEquals("INSUFFICIENT_DATA",result.get("status"));assertEquals(12,result.get("sampleCount"));assertNull(result.get("probabilityPercent"));verify(records).get("deals",12,Arrays.asList("stage","pipelineId","currency"));}
 @Test void providerSandboxReceiptRemainsExplicitAndForwardsCurrentSessionWithOriginalKey(){MockRestServiceServer remote=MockRestServiceServer.createServer((RestTemplate)ReflectionTestUtils.getField(service,"http"));remote.expect(requestTo("http://localhost:8088/api/v1/integrations/ai/generate")).andExpect(method(HttpMethod.POST)).andExpect(header("Authorization","Bearer current-session")).andExpect(header("Idempotency-Key","same-request")).andExpect(content().json("{\"task\":\"REWRITE\",\"text\":\"A draft\"}")).andRespond(withSuccess("{\"id\":\"receipt-1\",\"status\":\"SANDBOX_VALIDATED\",\"mode\":\"SANDBOX\",\"text\":null,\"inputTokens\":0,\"outputTokens\":0}",MediaType.APPLICATION_JSON));Map<String,Object> result=service.assist("same-request",map("task","REWRITE","text","A draft","providerKey","untrusted ignored input"));assertEquals("SANDBOX_VALIDATED",result.get("status"));assertNull(result.get("text"));remote.verify();verify(jdbc).update(startsWith("INSERT INTO intelligence_usage"),anyString(),eq("company-a"),eq(7L),eq("provider-assistance"),isNull(),isNull(),eq("SANDBOX_VALIDATED"),eq("OPENAI_RESPONSES"));}
 @Test void sourceFailuresDoNotProduceValidAnomalyMetrics(){when(records.query(anyMap())).thenThrow(new ApiException(503,"SOURCE_UNAVAILABLE","offline"));assertEquals(503,assertThrows(ApiException.class,()->service.anomalies("INR")).getStatus());verifyNoInteractions(jdbc);}
}
