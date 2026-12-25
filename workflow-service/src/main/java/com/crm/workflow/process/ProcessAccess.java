package com.crm.workflow.process;
import com.crm.common.api.ApiException;
import com.crm.common.records.ModuleCatalog;
import com.crm.common.security.*;
import org.springframework.stereotype.Component;
import java.util.*;
@Component
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The source record client is an injected Feign proxy.")
public class ProcessAccess {
 private final ProcessSourceClient source;
 public ProcessAccess(ProcessSourceClient source){this.source=source;}
 public String permission(String module,String action){return action+"_"+ModuleCatalog.get(module).getPermission();}
 public boolean allowed(String module,String action){return ActorContext.current().can(permission(module,action));}
 public Map<String,Object> record(String module,long id,boolean write){ActorContext.requirePermission(permission(module,write?"WRITE":"READ"));String path=module.equals("cases")?"tickets":module;try{Map<String,Object> record=source.record(path,id);if(record==null||!ActorContext.current().getCompanyId().equals(record.get("companyId")))throw ApiException.notFound();if(write){Map<String,Object> access=source.access(path,id);if(access==null||!Boolean.TRUE.equals(access.get("canWrite")))throw ApiException.forbidden();}return record;}catch(feign.FeignException e){if(e.status()==403)throw ApiException.forbidden();if(e.status()==404)throw ApiException.notFound();throw new ApiException(503,"PROCESS_SOURCE_UNAVAILABLE","The source record could not be verified. No process change occurred.");}}
}
