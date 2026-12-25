package com.crm.platform.controller;
import com.crm.platform.service.*;import com.crm.common.api.PageResponse;import com.crm.common.security.ActorContext;
import java.util.*;import org.springframework.http.HttpStatus;import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/platform/developer")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed developer collaborators are retained intentionally.")
public class DeveloperController {
 private final DeveloperHubService hub;private final DeveloperSettings settings;private final DeveloperUsage usage;private final DeveloperRecordClient records;private final DeveloperToolCatalog catalog;
 public DeveloperController(DeveloperHubService hub,DeveloperSettings settings,DeveloperUsage usage,DeveloperRecordClient records,DeveloperToolCatalog catalog){this.hub=hub;this.settings=settings;this.usage=usage;this.records=records;this.catalog=catalog;}
 @GetMapping public Map<String,Object> overview(){Map<String,Object> mcp=new LinkedHashMap<>(settings.current());mcp.put("endpoint","/api/v1/platform/developer/mcp");mcp.put("protocolVersion","2026-07-28");mcp.put("supportedVersions",Collections.singletonList("2026-07-28"));mcp.put("transport","STREAMABLE_HTTP_JSON");mcp.put("auth","CRM_BEARER");Map<String,Object> capabilities=new LinkedHashMap<>();capabilities.put("variables",true);capabilities.put("savedQueries",true);capabilities.put("customFunctions",false);capabilities.put("widgets",false);capabilities.put("secretStorageConfigured",hub.secretStorageConfigured());Map<String,Object> result=new LinkedHashMap<>();result.put("mcp",mcp);result.put("capabilities",capabilities);result.put("canManage",ActorContext.current().isAdmin());result.put("modules",records.availableModules());result.put("tools",Boolean.TRUE.equals(mcp.get("enabled"))?catalog.list():Collections.emptyList());return result;}
 @GetMapping("/variables") public List<Map<String,Object>> variables(){return hub.variables();}
 @PostMapping("/variables") @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> variable(@RequestBody Map<String,Object> body){return hub.saveVariable(null,body);}
 @PutMapping("/variables/{id}") public Map<String,Object> variable(@PathVariable long id,@RequestBody Map<String,Object> body){return hub.saveVariable(id,body);}
 @DeleteMapping("/variables/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void deleteVariable(@PathVariable long id){hub.deleteVariable(id);}
 @GetMapping("/queries") public List<Map<String,Object>> queries(){return hub.queries();}
 @PostMapping("/queries") @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> query(@RequestBody Map<String,Object> body){return hub.saveQuery(null,body);}
 @PutMapping("/queries/{id}") public Map<String,Object> query(@PathVariable long id,@RequestBody Map<String,Object> body){return hub.saveQuery(id,body);}
 @DeleteMapping("/queries/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void deleteQuery(@PathVariable long id){hub.deleteQuery(id);}
 @PostMapping("/queries/{id}/run") public Map<String,Object> run(@PathVariable long id,@RequestBody(required=false) Map<String,Object> body){return hub.runQuery(id,body==null?Collections.emptyMap():body);}
 @PostMapping("/query") public Map<String,Object> queryNow(@RequestBody Map<String,Object> body){Map<String,Object> definition=new LinkedHashMap<>(body);for(String key:Arrays.asList("companyId","createdBy","performedBy","respondedBy"))definition.remove(key);return hub.execute("QUERY",null,definition);}
 @GetMapping("/settings") public Map<String,Object> settings(){ActorContext.requireAdmin();return settings.current();}
 @PutMapping("/settings") public Map<String,Object> settings(@RequestBody Map<String,Object> body){return settings.save(body);}
 @GetMapping("/usage") public PageResponse<Map<String,Object>> usage(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="30") int size){return usage.list(page,size);}
 @GetMapping("/operations/{id}") public Map<String,Object> operation(@PathVariable String id){return hub.operation(id);}
}
