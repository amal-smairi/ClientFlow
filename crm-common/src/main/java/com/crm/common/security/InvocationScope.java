package com.crm.common.security;
import com.crm.common.api.ApiException;
import java.util.*;

/** Short-lived user delegation: one mutation and bounded, permission-checked reference reads. */
public final class InvocationScope {
    private static final String CORE="/api/v1/(leads|contacts|accounts|activities|tasks|meetings|calls|deals|campaigns|tickets)";
    private static final String INVENTORY="/api/v1/(products|vendors|price-books|quotes|sales-orders|purchase-orders|invoices|pricing-rules|product-configurations|guided-selling)";
    private static final String STORED="/api/v1/platform/records/(products|vendors|price-books|quotes|sales-orders|purchase-orders|invoices|pricing-rules|product-configurations|guided-selling|solutions|services|appointments|documents|templates|segments|webforms)";
    private final String method,path,delegatedBy;
    public InvocationScope(String method,String path,String delegatedBy){
        if("analytics-service".equals(delegatedBy)){if(!reportRun(method,path))throw invalid();}else if(!Arrays.asList("platform-service","workflow-service").contains(delegatedBy)||reportRun(method,path)||!validRequest(method,path))throw invalid();
        this.method=method;this.path=path;this.delegatedBy=delegatedBy;
    }
    public static boolean validRequest(String method,String path){
        if(method==null||path==null||!path.matches("[A-Za-z0-9/_-]+"))return false;
        if(reportRun(method,path))return true;
        String base="(?:"+CORE+"|"+STORED+"|"+INVENTORY+")";
        if(method.equals("GET")||method.equals("HEAD"))return path.matches(base+"(?:/[0-9]+(?:/access)?)?");
        if(method.equals("POST"))return path.matches(base);
        return (method.equals("PUT")||method.equals("DELETE"))&&path.matches(base+"/[0-9]+");
    }
    public void authorize(String requestMethod,String requestPath){
        if(method.equals(requestMethod)&&path.equals(requestPath))return;
        if((requestMethod.equals("GET")||requestMethod.equals("HEAD"))&&(!reportRun(requestMethod,requestPath)&&validRequest(requestMethod,requestPath)||requestPath.matches("/api/(?:v1/)?auth/(me|users(?:/company/[A-Za-z0-9_-]+)?)")))return;
        throw new ApiException(403,"DELEGATION_SCOPE","This delegated session does not allow that operation.");
    }
    public String getMethod(){return method;}public String getPath(){return path;}public String getDelegatedBy(){return delegatedBy;}
    private static boolean reportRun(String method,String path){if(!"GET".equals(method)||path==null||!path.matches("/api/v1/analytics/reports/[1-9][0-9]{0,18}/run"))return false;try{Long.parseLong(path.split("/")[5]);return true;}catch(NumberFormatException error){return false;}}
    private static ApiException invalid(){return new ApiException(401,"INVALID_DELEGATION","The delegated session has an invalid scope.");}
}
