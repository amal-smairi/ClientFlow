package com.crm.common.security;
import com.crm.common.api.ApiException;
import java.util.*;
public final class ModulePolicy {
 private ModulePolicy(){}
 private static final Map<String,String> MODULES=new HashMap<>();
 static {
 for(String module:Arrays.asList("customers","contacts","accounts","leads","activities","notes","tasks","meetings","calls","lead-conversions"))MODULES.put(module,"CUSTOMERS");
 for(String module:Arrays.asList("deals","opportunities","followups","pipelines","forecasts"))MODULES.put(module,"DEALS");
 for(String module:Arrays.asList("campaigns","templates","segments"))MODULES.put(module,"CAMPAIGNS");
 for(String module:Arrays.asList("tickets","cases","solutions"))MODULES.put(module,"TICKETS");
 }
 public static void authorize(Actor actor,String method,String rawPath){
 if(actor.getInvocationScope()!=null)actor.getInvocationScope().authorize(method,rawPath);
 String path=rawPath.replaceFirst("^/api/v1/","/api/");boolean read="GET".equals(method)||"HEAD".equals(method);
 if(actor.isService()){
 boolean suppression=path.equals("/api/integrations/email/suppressions")&&"marketing-service".equals(actor.getServiceName());
 boolean samples=(path.equals("/api/setup/sample-data/customer")||path.equals("/api/setup/sample-data/sales"))&&Arrays.asList("platform-service","customer-service","sales-service").contains(actor.getServiceName());
 boolean allowed="POST".equals(method)&&(path.equals("/api/notifications/send")||path.equals("/api/integrations/email/send")||path.equals("/api/integrations/webhook/send")||path.equals("/api/workflows/trigger")||samples||suppression);
 if(!allowed)throw ApiException.forbidden();return;}
 if(actor.isAdmin())return;
 String[] parts=path.split("/");if(parts.length<3)throw ApiException.forbidden();
 String module=parts[2];
 if(module.equals("notifications"))return;
 if(module.equals("analytics")||module.equals("reports")){if(!actor.can("VIEW_ANALYTICS"))throw ApiException.forbidden();return;}
 if(module.equals("platform"))return;
 if(module.equals("forecasts")&&(!actor.canReadField("deals","value")||!actor.canReadField("deals","probability")||!actor.canReadField("deals","currency")))throw ApiException.forbidden();
 if(module.equals("workflows")&&("GET".equals(method)&&path.matches("/api/workflows/(processes|instances|process-executions)(/[0-9]+)?")||"POST".equals(method)&&(path.matches("/api/workflows/processes/[0-9]+/(execute|instances)")||path.matches("/api/workflows/instances/[0-9]+/(transition|decisions|cancel)")||path.matches("/api/workflows/process-executions/[0-9]+/retry"))))return;
 if(module.equals("integrations")&&path.matches("/api/integrations/ai/(capabilities|generate|usage|requests/[A-Za-z0-9-]+)")&&(actor.can("READ_CUSTOMERS")||actor.can("READ_DEALS")||actor.can("READ_CAMPAIGNS")||actor.can("READ_TICKETS")))return;
 if(module.equals("integrations")&&path.equals("/api/integrations/email/send")&&"POST".equals(method)&&(actor.can("WRITE_CUSTOMERS")||actor.can("WRITE_DEALS")))return;
 if(module.equals("integrations")&&path.matches("/api/integrations/messages(/\\d+(/cancel)?)?")&&(actor.can("WRITE_CUSTOMERS")||actor.can("WRITE_DEALS")))return;
 if(module.equals("integrations")||module.equals("workflows"))throw ApiException.forbidden();
 String permission=MODULES.get(module);
 if(permission!=null){String action=read?"READ_":("DELETE".equals(method)?"DELETE_":"WRITE_");if(!actor.can(action+permission))throw ApiException.forbidden();return;}
 if(!actor.can((read?"READ_":"WRITE_")+module.toUpperCase(Locale.ROOT).replace('-','_')))throw ApiException.forbidden();
 }
}
