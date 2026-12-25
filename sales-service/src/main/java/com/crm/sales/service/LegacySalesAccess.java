package com.crm.sales.service;
import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import com.crm.sales.client.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import java.util.*;
@Component public class LegacySalesAccess {
 @Autowired private OwnerDirectoryClient directory;
 @Autowired private RecordReferencesClient references;
 public Long owner(Long id){if(id==null)return ActorContext.current().getUserId();if(id!=ActorContext.current().getUserId()){ActorContext.requireAdmin();boolean found=directory.users().stream().anyMatch(u->u.get("id") instanceof Number&&((Number)u.get("id")).longValue()==id&&Boolean.TRUE.equals(u.get("enabled"))&&ActorContext.current().getCompanyId().equals(u.get("companyId")));if(!found)throw ApiException.invalid("Choose an enabled owner from your company.");}return id;}
 public void writable(Long owner){ActorContext.requirePermission("WRITE_DEALS");if(!ActorContext.current().isAdmin()&&!Long.valueOf(ActorContext.current().getUserId()).equals(owner))throw ApiException.forbidden();}
 public void contact(Long id){if(id==null)return;Map<String,Object> contact=references.record("contacts",id);if(contact==null||!ActorContext.current().getCompanyId().equals(contact.get("companyId")))throw ApiException.notFound();}
 public void company(String company){if(company==null||!ActorContext.current().getCompanyId().equals(company))throw ApiException.notFound();ActorContext.requirePermission("READ_DEALS");}
}
