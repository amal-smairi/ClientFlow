package com.crm.auth.controller;
import com.crm.auth.entity.User;
import com.crm.auth.entity.Role;
import com.crm.auth.repository.UserRepository;
import com.crm.auth.security.*;
import com.crm.auth.exception.AuthApiException;
import java.util.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping({"/api/auth/internal","/api/v1/auth/internal"})
public class InternalAuthorizationController {
 @Autowired private UserRepository users;
 @Autowired private com.crm.auth.service.AccessResolver access;
 @PostMapping("/authorization") @org.springframework.transaction.annotation.Transactional(readOnly=true)
 public Map<String,Boolean> authorization(Authentication authentication,@RequestBody Map<String,Object> input){
  if(authentication==null||!(authentication.getPrincipal() instanceof InternalServicePrincipal))throw new AuthApiException(HttpStatus.FORBIDDEN,"Internal service authorization is required.");
  InternalServicePrincipal principal=(InternalServicePrincipal)authentication.getPrincipal();
  if(!principal.getCompanyId().equals(input.get("companyId")))throw new AuthApiException(HttpStatus.FORBIDDEN,"The company does not match this delegation.");
  Object rawId=input.get("userId"),rawPermissions=input.get("anyPermissions");long id;
  try{id=Long.parseLong(Objects.toString(rawId,""));}catch(NumberFormatException e){throw invalid();}
  if(id<1||!(rawPermissions instanceof List)||((List<?>)rawPermissions).isEmpty()||((List<?>)rawPermissions).size()>50)throw invalid();
  Set<String> requested=new HashSet<>();for(Object permission:(List<?>)rawPermissions){if(!(permission instanceof String)||!((String)permission).matches("[A-Z][A-Z0-9_]{0,99}"))throw invalid();requested.add(permission.toString());}
  User user=users.findById(id).orElse(null);boolean authorized=false;
  if(user!=null&&principal.getCompanyId().equals(user.getCompanyId())&&user.isEnabled()&&!user.isDeleted()){
   UserPrincipal current=access.principal(user);authorized=current.getRoles().contains(Role.RoleName.ROLE_ADMIN.name())||current.getPermissions().stream().anyMatch(requested::contains);
  }
  return Collections.singletonMap("authorized",authorized);
 }
 private AuthApiException invalid(){return new AuthApiException(HttpStatus.BAD_REQUEST,"Supply a userId and 1 to 50 permission names.");}
}
