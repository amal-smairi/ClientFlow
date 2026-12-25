package com.crm.auth.security;
public final class InternalServicePrincipal implements java.security.Principal {
 private final String name;
 private final String companyId;
 public InternalServicePrincipal(String name,String companyId){this.name=name;this.companyId=companyId;}
 @Override public String getName(){return name;}
 public String getCompanyId(){return companyId;}
}
