package com.crm.support.service;
import com.crm.support.client.*;
import com.crm.common.api.ApiException;
import com.crm.common.security.ActorContext;
import org.springframework.stereotype.Component;
import java.util.*;
@Component
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Injected Feign proxies are shared managed collaborators.")
public class SupportReferenceVerifier {
 private final SupportRecordClient records;private final SupportDirectoryClient directory;
 public SupportReferenceVerifier(SupportRecordClient records,SupportDirectoryClient directory){this.records=records;this.directory=directory;}
 public void contact(Long id){if(id==null)return;if(id<=0)throw ApiException.invalid("Contact ID must be positive.");Map<String,Object> record;try{record=records.contact(id);}catch(feign.FeignException e){throw upstream(e);}if(record==null||!ActorContext.current().getCompanyId().equals(record.get("companyId")))throw ApiException.notFound();}
 public void owner(Long id){if(id==null||id==ActorContext.current().getUserId())return;if(!ActorContext.current().isAdmin())throw ApiException.forbidden();List<Map<String,Object>> users;try{users=directory.users(ActorContext.current().getCompanyId());}catch(feign.FeignException e){throw upstream(e);}if(users!=null)for(Map<String,Object> user:users){Object userId=user.get("id");if(userId instanceof Number&&((Number)userId).longValue()==id&&ActorContext.current().getCompanyId().equals(user.get("companyId"))&&Boolean.TRUE.equals(user.get("enabled")))return;}throw ApiException.invalid("The case owner must be an active user in this organization.");}
 private ApiException upstream(feign.FeignException e){if(e.status()==404)return ApiException.notFound();if(e.status()==403)return ApiException.forbidden();return new ApiException(503,"REFERENCE_UNAVAILABLE","The related Contact or user directory could not be verified. Try again.");}
}
