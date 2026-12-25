package com.crm.common.security;
import java.util.*;
public final class Actor {
 private final long userId;private final String companyId;private final Set<String> roles,permissions;private final String bearerToken,serviceName;
 private final AccessContext access;
 private final InvocationScope invocationScope;
 public Actor(long userId,String companyId,Set<String> roles,Set<String> permissions,String bearerToken){
 this(userId,companyId,roles,permissions,bearerToken,null);}
 public Actor(long userId,String companyId,Set<String> roles,Set<String> permissions,String bearerToken,String serviceName){
 this(userId,companyId,roles,permissions,bearerToken,serviceName,AccessContext.EMPTY);}
 @edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="AccessContext is immutable and owns defensive copies without exposing mutable fields.")
 public Actor(long userId,String companyId,Set<String> roles,Set<String> permissions,String bearerToken,String serviceName,AccessContext access){
 this(userId,companyId,roles,permissions,bearerToken,serviceName,access,null);}
 @edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="AccessContext and InvocationScope are immutable defensive value objects.")
 public Actor(long userId,String companyId,Set<String> roles,Set<String> permissions,String bearerToken,String serviceName,AccessContext access,InvocationScope invocationScope){
 if(companyId==null||companyId.trim().isEmpty())throw new IllegalArgumentException("Company is required");
 this.userId=userId;this.companyId=companyId;this.roles=Collections.unmodifiableSet(new HashSet<>(roles));this.permissions=Collections.unmodifiableSet(new HashSet<>(permissions));this.bearerToken=bearerToken;this.serviceName=serviceName;this.access=access;this.invocationScope=invocationScope;}
 public InvocationScope getInvocationScope(){return invocationScope;}
 @edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP",justification="AccessContext has no mutators and exposes no internal collections.")
 public AccessContext getAccess(){return access;}
 public boolean canReadField(String module,String field){return isAdmin()||access.canRead(module,field);}
 public boolean canWriteField(String module,String field){return isAdmin()||access.canWrite(module,field);}
 public String getServiceName(){return serviceName;}
 public long getUserId(){return userId;}public String getCompanyId(){return companyId;}public Set<String> getRoles(){return roles;}public Set<String> getPermissions(){return permissions;}public String getBearerToken(){return bearerToken;}
 public boolean isAdmin(){return roles.contains("ROLE_ADMIN");}public boolean isService(){return roles.contains("ROLE_SERVICE");}
 public boolean can(String permission){return isAdmin()||permissions.contains(permission);}
}
