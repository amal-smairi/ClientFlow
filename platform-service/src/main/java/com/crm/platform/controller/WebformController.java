package com.crm.platform.controller;

import com.crm.common.api.*;
import com.crm.platform.service.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/platform/webforms")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed record and capability collaborators are retained intentionally.")
public class WebformController {
 private final PlatformRecords records;private final WebformService forms;
 public WebformController(PlatformRecords records,WebformService forms){this.records=records;this.forms=forms;}
 @GetMapping public PageResponse<Map<String,Object>> list(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size,@RequestParam(required=false) String search,@RequestParam(required=false) String sort,@RequestParam(required=false) String filter){return records.list("webforms",page,size,search,sort,filter);}
 @PostMapping @IdempotentCreate @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> create(@RequestBody Map<String,Object> body){return records.create("webforms",body);}
 @GetMapping("/{id}") public Map<String,Object> get(@PathVariable long id){return records.get("webforms",id);}
 @PutMapping("/{id}") public Map<String,Object> update(@PathVariable long id,@RequestBody Map<String,Object> body){return records.update("webforms",id,body);}
 @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable long id){records.delete("webforms",id);}
 @PostMapping("/{id}/publish") public Map<String,Object> publish(@PathVariable long id,@RequestBody(required=false) Map<String,Object> body){return forms.publish(id,body==null?Collections.emptyMap():body);}
 @PostMapping("/{id}/disable") public Map<String,Object> disable(@PathVariable long id,@RequestBody(required=false) Map<String,Object> body){return forms.disable(id,body==null?Collections.emptyMap():body);}
 @GetMapping("/{id}/versions") public List<Map<String,Object>> versions(@PathVariable long id){return forms.versions(id);}
 @GetMapping("/{id}/submissions") public PageResponse<Map<String,Object>> submissions(@PathVariable long id,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size){return forms.submissions(id,page,size);}
 @PostMapping("/{id}/submissions/{receipt}/retry") public Map<String,Object> retry(@PathVariable long id,@PathVariable String receipt){return forms.retry(id,receipt);}
}
