package com.crm.platform;
import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import com.crm.platform.service.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.*;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class RecordTimelineTest {
 private JdbcTemplate jdbc;private RecordAccess access;private RecordTimeline timeline;private ActorContext.Scope scope;private MockRestServiceServer remote;
 private Map<String,Object> map(Object... fields){Map<String,Object> out=new LinkedHashMap<>();for(int i=0;i<fields.length;i+=2)out.put(fields[i].toString(),fields[i+1]);return out;}
 @BeforeEach void setup(){jdbc=mock(JdbcTemplate.class);access=mock(RecordAccess.class);timeline=new RecordTimeline(jdbc,access,new MockEnvironment());scope=ActorContext.with(new Actor(7,"company-a",Collections.singleton("ROLE_ADMIN"),Collections.emptySet(),"current-user"));remote=MockRestServiceServer.createServer((RestTemplate)ReflectionTestUtils.getField(timeline,"http"));}
 @AfterEach void after(){remote.verify();scope.close();}
 @SuppressWarnings("unchecked") private void local(List<Map<String,Object>> rows){doReturn(rows).when(jdbc).query(anyString(),any(RowMapper.class),eq("company-a"),anyString(),eq(12L));}
 @Test void sourceChangesAndPlatformAttachmentsAreMergedOrderedAndUniquelyIdentified(){local(Collections.singletonList(map("id",1,"action","ATTACHMENT_ADDED","createdAt",LocalDateTime.parse("2026-11-24T10:00:00"))));remote.expect(requestTo("http://localhost:8080/api/v1/leads/12/timeline")).andExpect(header("Authorization","Bearer current-user")).andRespond(withSuccess("[{\"id\":1,\"action\":\"CREATED\",\"createdAt\":\"2026-11-24T09:59:59\"},{\"id\":2,\"action\":\"UPDATED\",\"createdAt\":\"2026-11-24T15:30:01+05:30\"}]",MediaType.APPLICATION_JSON));List<Map<String,Object>> result=timeline.read("leads",12);assertEquals(3,result.size());assertEquals("customer:2",result.get(0).get("id"));assertEquals("2026-11-24T10:00:01Z",result.get(0).get("createdAt"));assertEquals("platform:1",result.get(1).get("id"));assertEquals("customer:1",result.get(2).get("id"));verify(access).require("leads",12,false);}
 @Test void failedSourceNeverBecomesASuccessfulPartialTimeline(){local(Collections.singletonList(map("id",1,"createdAt","2026-11-24T10:00:00")));remote.expect(requestTo("http://localhost:8080/api/v1/deals/12/timeline")).andRespond(withServerError());assertEquals(503,assertThrows(ApiException.class,()->timeline.read("deals",12)).getStatus());}
 @Test void inventoryUsesItsSourceRouteWhileCustomModulesStayLocal(){local(Collections.emptyList());remote.expect(requestTo("http://localhost:8080/api/v1/platform/records/quotes/12/source-timeline")).andRespond(withSuccess("[{\"id\":1,\"action\":\"CREATED\",\"createdAt\":\"2026-11-24T10:00:00\"}]",MediaType.APPLICATION_JSON));assertEquals("inventory:1",timeline.read("quotes",12).get(0).get("id"));assertTrue(timeline.read("x-assets",12).isEmpty());}
 @Test void recordAccessIsProvedBeforeEitherAuditSourceIsRead(){when(access.require("leads",12,false)).thenThrow(ApiException.notFound());assertEquals(404,assertThrows(ApiException.class,()->timeline.read("leads",12)).getStatus());verifyNoInteractions(jdbc);}
}
