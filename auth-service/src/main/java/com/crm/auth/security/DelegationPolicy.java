package com.crm.auth.security;
import java.util.*;
import java.util.regex.*;
/** One mutation, plus bounded reference reads; no configuration/admin/export paths. */
public final class DelegationPolicy {
 private DelegationPolicy(){}
 private static final Map<String,String> DOMAIN=new LinkedHashMap<>(),STORED=new LinkedHashMap<>();
 private static final Set<String> INVENTORY=new HashSet<>(Arrays.asList("products","vendors","price-books","quotes","sales-orders","purchase-orders","invoices","pricing-rules","product-configurations","guided-selling"));
 private static final Pattern CORE=Pattern.compile("^/api/v1/([a-z][a-z0-9-]{0,63})(?:/([1-9][0-9]{0,18})(/access)?)?$");
 private static final Pattern PLATFORM=Pattern.compile("^/api/v1/platform/records/([a-z][a-z0-9-]{0,63})(?:/([1-9][0-9]{0,18})(/access)?)?$");
 static {
  for(String key:Arrays.asList("leads","contacts","accounts","tasks","meetings","calls","activities"))DOMAIN.put(key,"CUSTOMERS");DOMAIN.put("deals","DEALS");DOMAIN.put("campaigns","CAMPAIGNS");DOMAIN.put("tickets","TICKETS");
  for(String key:Arrays.asList("products","vendors","price-books","quotes","sales-orders","purchase-orders","invoices"))STORED.put(key,key.toUpperCase(Locale.ROOT).replace('-','_'));
  for(String key:Arrays.asList("pricing-rules","product-configurations","guided-selling"))STORED.put(key,"CPQ");
  STORED.put("solutions","TICKETS");for(String key:Arrays.asList("services","appointments","documents"))STORED.put(key,"CUSTOMERS");for(String key:Arrays.asList("templates","segments","webforms"))STORED.put(key,"CAMPAIGNS");
 }
 public static boolean scheduledReport(String method,String path){if(!"GET".equals(method)||path==null||!path.matches("/api/v1/analytics/reports/[1-9][0-9]{0,18}/run"))return false;try{Long.parseLong(path.split("/")[5]);return true;}catch(NumberFormatException error){return false;}}
 public static boolean serviceScope(String service,String method,String path){if(scheduledReport(method,path))return "analytics-service".equals(service);return Arrays.asList("platform-service","workflow-service").contains(service)&&permission(method,path)!=null;}
 public static String permission(String method,String path){if(scheduledReport(method,path))return "VIEW_ANALYTICS";if(!Arrays.asList("GET","POST","PUT","DELETE").contains(method))return null;Scope scope=parse(path);if(scope==null)return null;if(scope.access&&!method.equals("GET")||method.equals("POST")&&scope.item||Arrays.asList("PUT","DELETE").contains(method)&&!scope.item)return null;return (method.equals("GET")?"READ_":method.equals("DELETE")?"DELETE_":"WRITE_")+scope.permission;}
 public static boolean referenceRead(String method,String path,String company){if(!method.equals("GET")&&!method.equals("HEAD"))return false;if(path.equals("/api/auth/me")||path.equals("/api/v1/auth/me")||path.equals("/api/auth/users")||path.equals("/api/v1/auth/users"))return true;if(path.equals("/api/auth/users/company/"+company)||path.equals("/api/v1/auth/users/company/"+company))return true;return parse(path)!=null;}
 private static Scope parse(String path){if(path==null||path.length()>240||path.contains("%")||path.contains("?")||path.contains("#")||path.contains(".")||path.contains("\\"))return null;Matcher match=CORE.matcher(path);Map<String,String> permissions=DOMAIN;if(!match.matches()){match=PLATFORM.matcher(path);permissions=STORED;if(!match.matches())return null;}String permission=permissions.get(match.group(1));if(permission==null&&permissions==DOMAIN&&INVENTORY.contains(match.group(1)))permission=STORED.get(match.group(1));if(permission==null)return null;boolean item=match.group(2)!=null;if(item)try{Long.parseLong(match.group(2));}catch(NumberFormatException e){return null;}return new Scope(permission,item,match.group(3)!=null);}
 private static final class Scope {final String permission;final boolean item,access;Scope(String permission,boolean item,boolean access){this.permission=permission;this.item=item;this.access=access;}}
}
