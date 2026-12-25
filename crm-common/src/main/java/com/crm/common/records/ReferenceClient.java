package com.crm.common.records;

import com.crm.common.api.ApiException;
import com.crm.common.security.ActorContext;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.client.*;

/** Resolves only catalogued CRM records with the caller's current credentials. */
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The configured HTTP client is a Spring-managed collaborator.")
public class ReferenceClient {
    private final RestTemplate http;
    private final String gateway;
    private final String auth;

    public ReferenceClient(RestTemplate http,String gateway,String auth) {
        this.http=http;this.gateway=gateway;this.auth=auth;
    }

    @SuppressWarnings("unchecked")
    public Map<String,Object> record(String module,Object value) {
        long id=id(value);
        String path=ModuleCatalog.get(module).getApiPath()+"/"+id;
        Object body=request(gateway+path);
        if(!(body instanceof Map))throw unavailable();
        Map<String,Object> row=(Map<String,Object>)body;
        if(row.get("companyId")==null||!ActorContext.current().getCompanyId().equals(row.get("companyId").toString()))throw ApiException.notFound();
        return row;
    }

    public void user(Object value) {
        long id=id(value);
        if(id==ActorContext.current().getUserId())return;
        if(!ActorContext.current().isAdmin())throw ApiException.forbidden();
        Object body=request(auth+"/api/auth/users");
        if(!(body instanceof List))throw unavailable();
        for(Object entry:(List<?>)body) {
            if(!(entry instanceof Map))continue;
            Map<?,?> row=(Map<?,?>)entry;
            if(String.valueOf(id).equals(String.valueOf(row.get("id")))
                &&ActorContext.current().getCompanyId().equals(String.valueOf(row.get("companyId")))
                &&!Boolean.FALSE.equals(row.get("enabled")))return;
        }
        throw ApiException.invalid("Choose an enabled user from this company.");
    }

    private Object request(String url) {
        HttpHeaders headers=new HttpHeaders();
        headers.setBearerAuth(ActorContext.current().getBearerToken());
        try{return http.exchange(url,HttpMethod.GET,new HttpEntity<>(headers),Object.class).getBody();}
        catch(HttpClientErrorException e) {
            if(e.getStatusCode()==HttpStatus.NOT_FOUND||e.getStatusCode()==HttpStatus.FORBIDDEN)throw ApiException.invalid("The related record is unavailable or is outside your permissions.");
            throw unavailable();
        }catch(RestClientException e){throw unavailable();}
    }

    public static long id(Object value) {
        try{String text=String.valueOf(value);if(text.length()>64)throw new ArithmeticException();BigDecimal number=new BigDecimal(text);if((long)number.precision()-number.scale()>19||number.scale()>8)throw new ArithmeticException();long id=number.longValueExact();if(id<1)throw new ArithmeticException();return id;}
        catch(ArithmeticException|NumberFormatException e){throw ApiException.invalid("Invalid related record ID.");}
    }
    private static ApiException unavailable(){return new ApiException(503,"REFERENCE_UNAVAILABLE","A related record service is unavailable. Retry before saving.");}
}
