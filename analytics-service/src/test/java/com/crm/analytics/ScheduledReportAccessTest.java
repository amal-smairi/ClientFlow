package com.crm.analytics;

import com.crm.analytics.report.ScheduledReportAccess;
import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.*;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class ScheduledReportAccessTest {
 private final TokenCodec codec=new TokenCodec("test-only-64-byte-signing-material-abcdefghijklmnopqrstuvwxyz-0123456789");
 private final ActorVerifier verifier=mock(ActorVerifier.class);
 private final ScheduledReportAccess access=new ScheduledReportAccess(new SystemDelegation(codec,"analytics-service"),verifier,new MockEnvironment());
 private Actor actor(String company,boolean admin){return new Actor(7,company,Collections.singleton(admin?"ROLE_ADMIN":"ROLE_SALES"),Collections.singleton("VIEW_ANALYTICS"),"ephemeral");}
 @Test void requestsOnlyTheExactReportReadAsTheOriginalUserWithoutReusingAnOldBearer()throws Exception{
  MockRestServiceServer http=MockRestServiceServer.createServer((RestTemplate)ReflectionTestUtils.getField(access,"http"));
  http.expect(request->{Actor signed=codec.decode(request.getHeaders().getFirst("Authorization").substring(7));assertEquals("analytics-service",signed.getServiceName());assertEquals("org-a",signed.getCompanyId());Map<?,?> body=new ObjectMapper().readValue(request.getBody().toString(),Map.class);assertEquals("GET",body.get("method"));assertEquals("/api/v1/analytics/reports/42/run",body.get("path"));assertEquals(7,body.get("userId"));}).andRespond(withSuccess("{\"token\":\"ephemeral\",\"expiresIn\":60}",MediaType.APPLICATION_JSON));
  when(verifier.verify("ephemeral")).thenReturn(actor("org-a",true));assertTrue(access.fresh("org-a",7,42).isAdmin());assertNull(ActorContext.optional());http.verify();
 }
 @Test void disabledOrForeignOrNonAdminOwnersAreRejectedBeforeGeneration(){
  MockRestServiceServer http=MockRestServiceServer.createServer((RestTemplate)ReflectionTestUtils.getField(access,"http"));
  http.expect(request->{}).andRespond(withStatus(HttpStatus.FORBIDDEN));assertEquals(403,assertThrows(ApiException.class,()->access.fresh("org-a",7,42)).getStatus());http.verify();
  for(Actor current:Arrays.asList(actor("org-b",true),actor("org-a",false))){http.reset();http.expect(request->{}).andRespond(withSuccess("{\"token\":\"ephemeral\"}",MediaType.APPLICATION_JSON));when(verifier.verify("ephemeral")).thenReturn(current);assertEquals(403,assertThrows(ApiException.class,()->access.fresh("org-a",7,42)).getStatus());http.verify();}
 }
}
