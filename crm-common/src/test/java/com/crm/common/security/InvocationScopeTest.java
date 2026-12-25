package com.crm.common.security;
import com.crm.common.api.ApiException;
import io.jsonwebtoken.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class InvocationScopeTest {
 private final String secret="test-only-64-byte-signing-material-abcdefghijklmnopqrstuvwxyz-0123456789";
 @Test void exactMutationAllowsBoundedReferenceReads(){InvocationScope scope=new InvocationScope("POST","/api/v1/deals","platform-service");assertDoesNotThrow(()->scope.authorize("POST","/api/v1/deals"));assertDoesNotThrow(()->scope.authorize("GET","/api/v1/contacts/12"));assertDoesNotThrow(()->scope.authorize("GET","/api/auth/me"));assertDoesNotThrow(()->scope.authorize("GET","/api/auth/users"));assertThrows(ApiException.class,()->scope.authorize("PUT","/api/v1/deals/12"));assertThrows(ApiException.class,()->scope.authorize("GET","/api/v1/analytics/reports"));}
 @Test void adminCannotBypassTheInvocationScope(){InvocationScope scope=new InvocationScope("POST","/api/v1/leads","workflow-service");Actor actor=new Actor(1,"company-a",Collections.singleton("ROLE_ADMIN"),Collections.emptySet(),"token",null,AccessContext.EMPTY,scope);assertThrows(ApiException.class,()->ModulePolicy.authorize(actor,"POST","/api/v1/platform/organization"));assertDoesNotThrow(()->ModulePolicy.authorize(actor,"POST","/api/v1/leads"));}
 @Test void encodedTraversalConfigAndConversionScopesAreRejected(){for(String path:Arrays.asList("/api/v1/leads/../contacts","/api/v1/leads%2f12","/api/v1/leads/12/convert","/api/v1/platform/records/blueprints","/api/v1/auth/users"))assertThrows(ApiException.class,()->new InvocationScope("POST",path,"platform-service"));}
 private String token(long lifetime,String issuer,boolean fields,SignatureAlgorithm algorithm){JwtBuilder builder=Jwts.builder().setSubject("fixture").setIssuer(issuer).setIssuedAt(new Date()).setExpiration(new Date(System.currentTimeMillis()+lifetime)).claim("uid",1).claim("companyId","company-a").claim("roles",Collections.singletonList("ROLE_ADMIN"));if(fields)builder.claim("scopeMethod","POST").claim("scopePath","/api/v1/leads").claim("delegatedBy","platform-service");return builder.signWith(algorithm,secret.getBytes(StandardCharsets.UTF_8)).compact();}
 @Test void signedDelegationsRetainTheScope(){Actor actor=new TokenCodec(secret).decode(token(60000,"uniq-crm-delegated",true,SignatureAlgorithm.HS512));assertNotNull(actor.getInvocationScope());assertEquals("/api/v1/leads",actor.getInvocationScope().getPath());}
 @Test void delegatedIssuerRequiresValidScopeAndShortLifetime(){TokenCodec codec=new TokenCodec(secret);assertThrows(ApiException.class,()->codec.decode(token(600000,"uniq-crm-delegated",true,SignatureAlgorithm.HS512)));assertThrows(ApiException.class,()->codec.decode(token(60000,"uniq-crm-delegated",false,SignatureAlgorithm.HS512)));assertThrows(ApiException.class,()->codec.decode(token(60000,"other",true,SignatureAlgorithm.HS512)));}
 @Test void weakerSignatureAlgorithmsAreRejected(){assertThrows(ApiException.class,()->new TokenCodec(secret).decode(token(60000,"uniq-crm-delegated",true,SignatureAlgorithm.HS256)));}
 @Test void analyticsDelegationIsOneReadOnlyReportWithBoundedSourceReads(){
  InvocationScope scope=new InvocationScope("GET","/api/v1/analytics/reports/42/run","analytics-service");
  assertDoesNotThrow(()->scope.authorize("GET","/api/v1/analytics/reports/42/run"));
  assertDoesNotThrow(()->scope.authorize("GET","/api/v1/leads"));
  assertDoesNotThrow(()->scope.authorize("GET","/api/auth/me"));
  assertThrows(ApiException.class,()->scope.authorize("GET","/api/v1/analytics/reports/43/run"));
  assertThrows(ApiException.class,()->scope.authorize("POST","/api/v1/leads"));
  assertThrows(ApiException.class,()->new InvocationScope("GET","/api/v1/leads","analytics-service"));
  assertThrows(ApiException.class,()->new InvocationScope("GET","/api/v1/analytics/reports/42/run","platform-service"));
 }
}
