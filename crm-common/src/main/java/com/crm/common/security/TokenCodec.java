package com.crm.common.security;
import com.crm.common.api.ApiException;
import io.jsonwebtoken.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class TokenCodec {
 private final byte[] secret;
 public TokenCodec(String secret){if(secret==null||secret.getBytes(StandardCharsets.UTF_8).length<64)throw new IllegalStateException("CRM_JWT_SECRET must contain at least 64 UTF-8 bytes. Use the explicit dev profile only for local development.");this.secret=secret.getBytes(StandardCharsets.UTF_8);}
 public Actor decode(String token){
 try{
 Jws<Claims> parsed=Jwts.parser().setSigningKey(secret).parseClaimsJws(token);if(!"HS512".equals(parsed.getHeader().getAlgorithm()))throw new IllegalArgumentException("Unsupported token signature");Claims c=parsed.getBody();
 Object uid=c.get("uid");if(!(uid instanceof Number)||c.getExpiration()==null)throw new IllegalArgumentException("Missing identity");
 Set<String> roles=strings(c.get("roles"));boolean service=roles.contains("ROLE_SERVICE");
 if(service&&(!"uniq-crm-internal".equals(c.getIssuer())||c.getSubject()==null||!c.getSubject().startsWith("service:")))throw new IllegalArgumentException("Invalid delegation");
 if(!service&&((Number)uid).longValue()<=0)throw new IllegalArgumentException("Invalid user");
 boolean delegated=c.containsKey("scopeMethod")||c.containsKey("scopePath")||c.containsKey("delegatedBy")||"uniq-crm-delegated".equals(c.getIssuer());InvocationScope scope=null;if(delegated){if(service||!"uniq-crm-delegated".equals(c.getIssuer())||c.getIssuedAt()==null||c.getExpiration().getTime()-c.getIssuedAt().getTime()>65000||c.getIssuedAt().getTime()>System.currentTimeMillis()+5000)throw new IllegalArgumentException("Invalid delegated lifetime");scope=new InvocationScope(c.get("scopeMethod",String.class),c.get("scopePath",String.class),c.get("delegatedBy",String.class));}
 return new Actor(((Number)uid).longValue(),c.get("companyId",String.class),roles,strings(c.get("permissions")),token,service?c.getSubject().substring("service:".length()):null,AccessContext.EMPTY,scope);
 }catch(JwtException|IllegalArgumentException e){throw new ApiException(401,"INVALID_SESSION","Your session has expired. Sign in again.");}}
 public String serviceToken(String company,String application){
 return Jwts.builder().setSubject("service:"+application).setIssuer("uniq-crm-internal").claim("uid",0).claim("companyId",company).claim("roles",Collections.singletonList("ROLE_SERVICE")).claim("permissions",Collections.emptyList()).setIssuedAt(new Date()).setExpiration(new Date(System.currentTimeMillis()+300000)).signWith(SignatureAlgorithm.HS512,secret).compact();}
 public static Set<String> strings(Object values){Set<String> out=new HashSet<>();if(values instanceof Collection)for(Object value:(Collection<?>)values)if(value instanceof String)out.add((String)value);return out;}
}
