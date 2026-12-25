package com.crm.auth.config;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import com.crm.auth.security.UserPrincipal;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
@Component
public class JwtTokenProvider {
    @Value("${app.jwt.secret}") private String secret;
    @Value("${app.jwt.expiration-ms:900000}") private long expirationMs;
    @PostConstruct public void validateConfiguration() {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 64) {
            throw new IllegalStateException("CRM_JWT_SECRET must contain at least 64 UTF-8 bytes");
        }
        if (expirationMs < 60000 || expirationMs > 86400000) {
            throw new IllegalStateException("JWT expiration must be between one minute and one day");
        }
    }
    public String generateToken(Authentication authentication) {
        UserPrincipal user = (UserPrincipal) authentication.getPrincipal(); Date now = new Date();
        return Jwts.builder().setSubject(user.getUsername()).setIssuedAt(now)
            .setExpiration(new Date(now.getTime() + expirationMs))
            .claim("uid", user.getId()).claim("companyId", user.getCompanyId())
            .claim("roles", user.getRoles()).claim("permissions", user.getPermissions())
            .claim("ver", user.getTokenVersion())
            .signWith(SignatureAlgorithm.HS512, secret.getBytes(StandardCharsets.UTF_8)).compact();
    }
    public String generateDelegation(UserPrincipal user,String method,String path,String service) {
        Date now=new Date();return Jwts.builder().setSubject(user.getUsername()).setIssuer("uniq-crm-delegated").setIssuedAt(now).setExpiration(new Date(now.getTime()+60000)).claim("uid",user.getId()).claim("companyId",user.getCompanyId()).claim("roles",user.getRoles()).claim("permissions",user.getPermissions()).claim("ver",user.getTokenVersion()).claim("scopeMethod",method).claim("scopePath",path).claim("delegatedBy",service).signWith(SignatureAlgorithm.HS512,secret.getBytes(StandardCharsets.UTF_8)).compact();
    }
    public Claims readClaims(String token) {
        io.jsonwebtoken.Jws<Claims> signed=Jwts.parserBuilder().setSigningKey(secret.getBytes(StandardCharsets.UTF_8))
            .build().parseClaimsJws(token);
        if(!"HS512".equals(signed.getHeader().getAlgorithm())||signed.getBody().getExpiration()==null)throw new io.jsonwebtoken.JwtException("Invalid token contract");
        return signed.getBody();
    }
}
