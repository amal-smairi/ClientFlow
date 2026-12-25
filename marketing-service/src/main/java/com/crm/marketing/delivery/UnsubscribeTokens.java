package com.crm.marketing.delivery;
import com.crm.common.api.ApiException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.beans.factory.annotation.*;
import org.springframework.stereotype.Component;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
@Component
public final class UnsubscribeTokens {
 private final byte[] key;private final ObjectMapper mapper;private final Clock clock;
 @Autowired public UnsubscribeTokens(@Value("${app.jwt.secret:}") String secret,ObjectMapper mapper){this(secret,mapper,Clock.systemUTC());}
 public UnsubscribeTokens(String secret,ObjectMapper mapper,Clock clock){if(secret==null||secret.getBytes(StandardCharsets.UTF_8).length<64)throw new IllegalArgumentException("A configured signing key is required for unsubscribe links.");this.key=sign(secret.getBytes(StandardCharsets.UTF_8),"UniQCRM campaign unsubscribe v1".getBytes(StandardCharsets.UTF_8));this.mapper=mapper.copy();this.clock=clock;}
 public String issue(String company,long campaign,long member){Map<String,Object> payload=new LinkedHashMap<>();payload.put("purpose","CAMPAIGN_UNSUBSCRIBE");payload.put("companyId",company);payload.put("campaignId",campaign);payload.put("memberId",member);payload.put("expiresAt",Instant.now(clock).plus(Duration.ofDays(365)).getEpochSecond());try{String encoded=Base64.getUrlEncoder().withoutPadding().encodeToString(mapper.writeValueAsBytes(payload));return encoded+"."+Base64.getUrlEncoder().withoutPadding().encodeToString(sign(key,encoded.getBytes(StandardCharsets.US_ASCII)));}catch(com.fasterxml.jackson.core.JsonProcessingException e){throw new IllegalStateException(e);}}
 public Claims verify(String token){try{if(token==null||token.length()>2048)throw new IllegalArgumentException();String[] parts=token.split("\\.",-1);if(parts.length!=2||!MessageDigest.isEqual(sign(key,parts[0].getBytes(StandardCharsets.US_ASCII)),Base64.getUrlDecoder().decode(parts[1])))throw new IllegalArgumentException();Map<String,Object> data=mapper.readValue(Base64.getUrlDecoder().decode(parts[0]),new TypeReference<Map<String,Object>>(){});if(!"CAMPAIGN_UNSUBSCRIBE".equals(data.get("purpose")))throw new IllegalArgumentException();String company=String.valueOf(data.get("companyId"));long campaign=((Number)data.get("campaignId")).longValue(),member=((Number)data.get("memberId")).longValue(),expiry=((Number)data.get("expiresAt")).longValue();if(company.length()>36||company.trim().isEmpty()||campaign<=0||member<=0||expiry<=Instant.now(clock).getEpochSecond())throw new IllegalArgumentException();return new Claims(company,campaign,member);}catch(java.io.IOException|RuntimeException e){throw new ApiException(400,"INVALID_UNSUBSCRIBE_LINK","This unsubscribe link is invalid or has expired.");}}
 private static byte[] sign(byte[] secret,byte[] data){try{Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret,"HmacSHA256"));return mac.doFinal(data);}catch(GeneralSecurityException e){throw new IllegalStateException(e);}}
 public static final class Claims {public final String companyId;public final long campaignId,memberId;Claims(String company,long campaign,long member){companyId=company;campaignId=campaign;memberId=member;}}
}
