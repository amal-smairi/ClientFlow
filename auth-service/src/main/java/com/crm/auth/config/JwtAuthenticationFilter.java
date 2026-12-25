package com.crm.auth.config;
import java.io.IOException;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.filter.OncePerRequestFilter;
import com.crm.auth.security.UserPrincipal;
import com.crm.auth.service.CustomUserDetailsService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    @Autowired private JwtTokenProvider tokens;
    @Autowired private CustomUserDetailsService users;
    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            try {
                Claims claims = tokens.readClaims(header.substring(7));
                if (internal(claims)) {
                    String path=request.getRequestURI();
                    if(!allowedInternalPath(request.getMethod(),path,claims.getSubject())){forbidden(response);return;}
                    com.crm.auth.security.InternalServicePrincipal service=new com.crm.auth.security.InternalServicePrincipal(claims.getSubject().substring(8),claims.get("companyId",String.class));
                    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(service,null,java.util.Collections.singletonList(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_SERVICE"))));
                    chain.doFilter(request,response);return;
                }
                if((claims.containsKey("scopeMethod")||claims.containsKey("scopePath")||claims.containsKey("delegatedBy"))&&!"uniq-crm-delegated".equals(claims.getIssuer()))throw new JwtException("Invalid delegation issuer");
                if("uniq-crm-delegated".equals(claims.getIssuer())){
                    String method=claims.get("scopeMethod",String.class),path=claims.get("scopePath",String.class),service=claims.get("delegatedBy",String.class);
                    if(!com.crm.auth.security.DelegationPolicy.serviceScope(service,method,path)||claims.getIssuedAt()==null||claims.getExpiration().getTime()-claims.getIssuedAt().getTime()>60000||claims.getIssuedAt().getTime()>System.currentTimeMillis()+10000)throw new JwtException("Invalid scoped delegation");
                    if(!(request.getMethod().equals(method)&&request.getRequestURI().equals(path))&&!com.crm.auth.security.DelegationPolicy.referenceRead(request.getMethod(),request.getRequestURI(),claims.get("companyId",String.class))){forbidden(response);return;}
                }
                UserPrincipal user = (UserPrincipal) users.loadUserByUsername(claims.getSubject());
                Number uid = claims.get("uid", Number.class); Number version = claims.get("ver", Number.class);
                if (!user.isEnabled() || uid == null || !user.getId().equals(uid.longValue())
                    || !user.getCompanyId().equals(claims.get("companyId", String.class))
                    || version == null || version.longValue() != user.getTokenVersion()) {
                    unauthorized(response); return;
                }
                SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
            } catch (JwtException | IllegalArgumentException | UsernameNotFoundException ex) {
                unauthorized(response); return;
            }
        }
        chain.doFilter(request, response);
    }
    private boolean internal(Claims claims) {
        Object value=claims.get("roles");boolean service=value instanceof java.util.Collection&&((java.util.Collection<?>)value).contains("ROLE_SERVICE");
        if(!service)return false;
        String subject=claims.getSubject(),company=claims.get("companyId",String.class);Number uid=claims.get("uid",Number.class);
        java.util.Set<String> allowed=new java.util.HashSet<>(java.util.Arrays.asList("service:integration-service","service:workflow-service","service:marketing-service","service:platform-service","service:analytics-service"));
        if(!"uniq-crm-internal".equals(claims.getIssuer())||!allowed.contains(subject)||uid==null||uid.longValue()!=0||company==null||company.trim().isEmpty()||company.length()>36||claims.getIssuedAt()==null||claims.getExpiration()==null||claims.getExpiration().getTime()-claims.getIssuedAt().getTime()>300000||claims.getIssuedAt().getTime()>System.currentTimeMillis()+10000)throw new JwtException("Invalid internal delegation");
        return true;
    }
    private boolean allowedInternalPath(String method,String path,String service) {
        if(!"POST".equals(method))return false;
        if(path.equals("/api/auth/internal/authorization")||path.equals("/api/v1/auth/internal/authorization"))return java.util.Arrays.asList("service:integration-service","service:workflow-service","service:marketing-service").contains(service);
        if(path.equals("/api/auth/internal/delegations")||path.equals("/api/v1/auth/internal/delegations"))return java.util.Arrays.asList("service:platform-service","service:workflow-service","service:analytics-service").contains(service);
        return false;
    }
    private void forbidden(HttpServletResponse response)throws IOException {SecurityContextHolder.clearContext();response.setStatus(403);response.setContentType("application/json");response.getWriter().write("{\"status\":403,\"message\":\"This service delegation is not allowed here.\"}");}
    private void unauthorized(HttpServletResponse response) throws IOException {
        SecurityContextHolder.clearContext(); response.setStatus(401); response.setContentType("application/json");
        response.getWriter().write("{\"status\":401,\"message\":\"Your session is invalid or expired. Please sign in again.\"}");
    }
}
