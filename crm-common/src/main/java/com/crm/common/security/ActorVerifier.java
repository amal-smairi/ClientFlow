package com.crm.common.security;
import com.crm.common.api.ApiException;
import org.springframework.http.*;import org.springframework.web.client.*;
import java.util.Map;
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring/JPA manages the shared collaborators; retaining their references is intentional.")
public class ActorVerifier {
 private final TokenCodec codec;private final RestTemplate client;private final String authUrl;
 public ActorVerifier(TokenCodec codec,RestTemplate client,String authUrl){this.codec=codec;this.client=client;this.authUrl=authUrl.replaceAll("/$","");}
 public Actor verify(String token){
 Actor signed=codec.decode(token);if(signed.isService())return signed;
 HttpHeaders headers=new HttpHeaders();headers.setBearerAuth(token);
 try{
 Map<?,?> current=client.exchange(authUrl+"/api/auth/me",HttpMethod.GET,new HttpEntity<>(headers),Map.class).getBody();
 if(current==null||!(current.get("id") instanceof Number)||((Number)current.get("id")).longValue()!=signed.getUserId()||!signed.getCompanyId().equals(current.get("companyId"))||Boolean.FALSE.equals(current.get("enabled")))throw new ApiException(401,"INVALID_SESSION","Sign in again.");
 return new Actor(signed.getUserId(),signed.getCompanyId(),TokenCodec.strings(current.get("roles")),TokenCodec.strings(current.get("permissions")),token,null,new AccessContext(current),signed.getInvocationScope());
 }catch(HttpClientErrorException e){throw new ApiException(401,"INVALID_SESSION","Sign in again.");}
 catch(RestClientException e){throw new ApiException(503,"AUTH_UNAVAILABLE","Authentication is temporarily unavailable. Please retry.");}
 }
}
