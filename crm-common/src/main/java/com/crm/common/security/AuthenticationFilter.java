package com.crm.common.security;
import com.crm.common.api.ApiException;import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.filter.OncePerRequestFilter;import javax.servlet.*;import javax.servlet.http.*;
import java.io.*;import java.util.*;
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring/JPA manages the shared collaborators; retaining their references is intentional.")
public class AuthenticationFilter extends OncePerRequestFilter {
 private final ActorVerifier verifier;private final ObjectMapper mapper;private final LegacyRowGuard guard;
 public AuthenticationFilter(ActorVerifier verifier,ObjectMapper mapper){this(verifier,mapper,null);}
 public AuthenticationFilter(ActorVerifier verifier,ObjectMapper mapper,LegacyRowGuard guard){this.verifier=verifier;this.mapper=mapper;this.guard=guard;}
 @Override protected boolean shouldNotFilter(HttpServletRequest r){String p=r.getRequestURI();return "OPTIONS".equals(r.getMethod())||p.equals("/actuator/health")||p.equals("/error")||p.equals("/api/v1/public/inquiries")||p.equals("/api/v1/public/campaigns/unsubscribe")||p.startsWith("/api/v1/public/forms/");}
 @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)throws ServletException,IOException {
 String requestId=UUID.randomUUID().toString();response.setHeader("X-Request-Id",requestId);
 try{
 String header=request.getHeader("Authorization");if(header==null||!header.startsWith("Bearer "))throw new ApiException(401,"UNAUTHENTICATED","Sign in to continue.");
 Actor actor=verifier.verify(header.substring(7));
 try(ActorContext.Scope ignored=ActorContext.with(actor)){
 ActorContext.requireCompany(request.getParameter("companyId"));ModulePolicy.authorize(actor,request.getMethod(),request.getRequestURI());if(guard!=null)guard.check(request.getMethod(),request.getRequestURI(),actor); HttpServletRequest trusted=request;String ct=request.getContentType();if(ct!=null&&ct.contains("application/json")&&!request.getMethod().equals("GET")&&!request.getRequestURI().equals("/api/v1/platform/developer/mcp"))trusted=new TrustedRequest(request,actor,mapper,guard);chain.doFilter(trusted,response);}
 }catch(ApiException e){if(!response.isCommitted()){response.setStatus(e.getStatus());response.setContentType("application/json");Map<String,Object> error=new LinkedHashMap<>();error.put("code",e.getCode());error.put("message",e.getMessage());error.put("requestId",requestId);mapper.writeValue(response.getOutputStream(),error);}}
 }
}
