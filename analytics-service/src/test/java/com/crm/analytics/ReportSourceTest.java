package com.crm.analytics;
import com.crm.analytics.client.RecordSourceClient;
import com.crm.analytics.report.ReportSource;
import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ReportSourceTest {
 private static Map<String,Object> map(Object... entries){Map<String,Object> map=new LinkedHashMap<>();for(int i=0;i<entries.length;i+=2)map.put(entries[i].toString(),entries[i+1]);return map;}
 private static Set<String> set(String... values){return new HashSet<>(Arrays.asList(values));}

 private final RecordSourceClient client=mock(RecordSourceClient.class);private final ReportSource source=new ReportSource(client);
 private Actor actor(Set<String> permissions){return new Actor(7,"a",set("ROLE_USER"),permissions,null);}
 @Test void rejectsMissingSourcePermissionBeforeFetching(){try(ActorContext.Scope ignored=ActorContext.with(actor(set("VIEW_ANALYTICS")))){assertThrows(ApiException.class,()->source.fetch("contacts",null));verifyNoInteractions(client);}}
 @Test void followsServerPagesWithoutChangingScope(){try(ActorContext.Scope ignored=ActorContext.with(actor(set("READ_CUSTOMERS")))){List<Map<String,Object>> first=new ArrayList<>();for(int i=0;i<100;i++)first.add(map("id",i,"companyId","a"));when(client.page("leads",0,100,"id,asc",null)).thenReturn(map("content",first,"totalElements",101));when(client.page("leads",1,100,"id,asc",null)).thenReturn(map("content",Arrays.asList(map("id",101,"companyId","a")),"totalElements",101));assertEquals(101,source.fetch("leads",null).size());}}
 @Test void rejectsUntrustedOrganizationAndLargeRuns(){try(ActorContext.Scope ignored=ActorContext.with(actor(set("READ_CUSTOMERS")))){when(client.page(anyString(),anyInt(),anyInt(),anyString(),isNull())).thenReturn(map("content",Arrays.asList(map("id",1,"companyId","b")),"totalElements",1));assertEquals("SOURCE_SCOPE_ERROR",assertThrows(ApiException.class,()->source.fetch("leads",null)).getCode());when(client.page(anyString(),anyInt(),anyInt(),anyString(),isNull())).thenReturn(map("content",Arrays.asList(),"totalElements",5001));assertEquals(422,assertThrows(ApiException.class,()->source.fetch("leads",null)).getStatus());}}
 @Test void neverTurnsUpstreamFailureIntoZeroRecords(){try(ActorContext.Scope ignored=ActorContext.with(actor(set("READ_CUSTOMERS")))){when(client.page(anyString(),anyInt(),anyInt(),anyString(),isNull())).thenThrow(new feign.FeignException.ServiceUnavailable("offline",feign.Request.create(feign.Request.HttpMethod.GET,"http://source",Collections.emptyMap(),null,java.nio.charset.StandardCharsets.UTF_8,null),null,Collections.emptyMap()));assertEquals(503,assertThrows(ApiException.class,()->source.fetch("leads",null)).getStatus());}}
}
