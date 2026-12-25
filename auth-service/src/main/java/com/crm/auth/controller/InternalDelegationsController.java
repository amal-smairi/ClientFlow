package com.crm.auth.controller;
import com.crm.auth.config.JwtTokenProvider;
import com.crm.auth.entity.*;
import com.crm.auth.exception.AuthApiException;
import com.crm.auth.repository.UserRepository;
import com.crm.auth.security.*;
import com.crm.auth.service.AccessResolver;
import java.util.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping({"/api/auth/internal","/api/v1/auth/internal"})
public class InternalDelegationsController {
 @Autowired private UserRepository users;
 @Autowired private AccessResolver access;
 @Autowired private JwtTokenProvider tokens;
 @PostMapping("/delegations") @org.springframework.transaction.annotation.Transactional(readOnly=true)
 public Map<String,Object> delegate(Authentication authentication,@RequestBody Map<String,Object> body){if(authentication==null||!(authentication.getPrincipal() instanceof InternalServicePrincipal))throw forbidden();InternalServicePrincipal caller=(InternalServicePrincipal)authentication.getPrincipal();if(!Arrays.asList("platform-service","workflow-service","analytics-service").contains(caller.getName())||!caller.getCompanyId().equals(body.get("companyId")))throw forbidden();String method=Objects.toString(body.get("method"),""),path=Objects.toString(body.get("path"),"");String required=DelegationPolicy.permission(method,path);if(required==null||!DelegationPolicy.serviceScope(caller.getName(),method,path))throw new AuthApiException(HttpStatus.BAD_REQUEST,"Choose one canonical CRM record operation. Admin, configuration, conversion, export and arbitrary paths are excluded.");long id;try{id=Long.parseLong(Objects.toString(body.get("userId"),""));}catch(NumberFormatException e){throw forbidden();}User user=id<1?null:users.findById(id).orElse(null);if(user==null||!caller.getCompanyId().equals(user.getCompanyId())||!user.isEnabled()||user.isDeleted())throw forbidden();UserPrincipal principal=access.principal(user);if(DelegationPolicy.scheduledReport(method,path)&&!principal.getRoles().contains("ROLE_ADMIN"))throw forbidden();if(!principal.getRoles().contains("ROLE_ADMIN")&&!principal.getPermissions().contains(required))throw forbidden();Map<String,Object> result=new LinkedHashMap<>();result.put("token",tokens.generateDelegation(principal,method,path,caller.getName()));result.put("expiresIn",60);return result;}
 private AuthApiException forbidden(){return new AuthApiException(HttpStatus.FORBIDDEN,"This user is not authorized for the requested delegated operation.");}
}
