package com.crm.platform.controller;

import com.crm.common.api.ApiException;
import com.crm.common.records.ModuleResolver;
import com.crm.common.security.ActorContext;
import com.crm.platform.service.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/platform/segments")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed record, schema and validation collaborators are retained intentionally.")
public class SegmentController {
 private final PlatformRecords records;private final DeveloperRecordClient source;private final SegmentDefinitionValidator validator;private final ModuleResolver modules;
 public SegmentController(PlatformRecords records,DeveloperRecordClient source,SegmentDefinitionValidator validator,ModuleResolver modules){this.records=records;this.source=source;this.validator=validator;this.modules=modules;}
 @PostMapping("/{id}/resolve") public Map<String,Object> resolve(@PathVariable long id,@RequestBody(required=false) Map<String,Object> body){
  Map<String,Object> input=body==null?new LinkedHashMap<>():new LinkedHashMap<>(body);ActorContext.requireCompany((String)input.get("companyId"));for(String key:Arrays.asList("companyId","createdBy","performedBy","respondedBy"))input.remove(key);for(String key:input.keySet())if(!Arrays.asList("page","size","fields","sort").contains(key))throw ApiException.invalid("Only page, size, fields and sort can be selected when resolving a segment.");
  Map<String,Object> saved=records.get("segments",id);if(Boolean.TRUE.equals(saved.get("configurationRestricted")))throw ApiException.forbidden();Map<String,Object> definition=validator.validate(saved);String module=definition.get("module").toString();
  Map<String,Object> query=new LinkedHashMap<>(input);query.put("module",module);query.put("filter",definition.get("criteria"));
  if(!query.containsKey("fields")){List<String> selected=new ArrayList<>();selected.add("id");for(Map<String,Object> field:modules.get(module).getFields())if(selected.size()<11&&ActorContext.current().canReadField(module,field.get("key").toString())&&!Arrays.asList("json","lineItems").contains(field.get("type")))selected.add(field.get("key").toString());query.put("fields",selected);}
  try{return source.query(query);}catch(ApiException unavailable){if(unavailable.getStatus()>=500)throw new ApiException(503,"SEGMENT_SOURCE_UNAVAILABLE","The segment source is temporarily unavailable. Retry later.");throw unavailable;}
 }
}
