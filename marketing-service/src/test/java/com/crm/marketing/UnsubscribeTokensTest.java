package com.crm.marketing;
import com.crm.marketing.delivery.UnsubscribeTokens;
import com.crm.common.api.ApiException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
class UnsubscribeTokensTest {
 private final String secret="test-signing-secret-with-at-least-sixty-four-bytes-for-unsubscribe-tests";
 @Test void tokensArePurposeSignedAndBoundToCompanyCampaignMember(){UnsubscribeTokens tokens=new UnsubscribeTokens(secret,new ObjectMapper());String token=tokens.issue("a",7,11);UnsubscribeTokens.Claims claims=tokens.verify(token);assertEquals("a",claims.companyId);assertEquals(7,claims.campaignId);assertEquals(11,claims.memberId);String[] pieces=token.split("\\.");String changed=(pieces[0].startsWith("A")?"B":"A")+pieces[0].substring(1)+"."+pieces[1];assertThrows(ApiException.class,()->tokens.verify(changed));assertThrows(ApiException.class,()->tokens.verify("not-a-token"));}
 @Test void expiredLinksAndOtherSigningPurposesAreRejected(){Clock issued=Clock.fixed(Instant.parse("2026-11-24T00:00:00Z"),ZoneOffset.UTC);UnsubscribeTokens tokens=new UnsubscribeTokens(secret,new ObjectMapper(),issued);String token=tokens.issue("a",7,11);UnsubscribeTokens later=new UnsubscribeTokens(secret,new ObjectMapper(),Clock.offset(issued,Duration.ofDays(366)));assertThrows(ApiException.class,()->later.verify(token));UnsubscribeTokens other=new UnsubscribeTokens(secret+"different",new ObjectMapper(),issued);assertThrows(ApiException.class,()->other.verify(token));}
}
