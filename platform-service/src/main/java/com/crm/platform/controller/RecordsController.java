package com.crm.platform.controller;
import com.crm.platform.service.PlatformRecords;import com.crm.common.api.PageResponse;import org.springframework.web.bind.annotation.*;import org.springframework.http.*;import java.util.*;
@RestController @RequestMapping("/api/v1/platform/records")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed collaborators are intentionally retained for dependency injection.")
public class RecordsController {
 private final PlatformRecords records;public RecordsController(PlatformRecords r){records=r;}
 @GetMapping("/{module}") public PageResponse<Map<String,Object>> list(@PathVariable String module,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="30") int size,@RequestParam(required=false) String search,@RequestParam(required=false) String sort,@RequestParam(required=false) String filter){return records.list(module,page,size,search,sort,filter);}
 @PostMapping("/{module}") @com.crm.common.api.IdempotentCreate @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> create(@PathVariable String module,@RequestBody Map<String,Object> data){return records.create(module,data);}
 @GetMapping("/{module}/{id}") public Map<String,Object> get(@PathVariable String module,@PathVariable long id){return records.get(module,id);}
 @PutMapping("/{module}/{id}") public Map<String,Object> update(@PathVariable String module,@PathVariable long id,@RequestBody Map<String,Object> data){return records.update(module,id,data);}
 @DeleteMapping("/{module}/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable String module,@PathVariable long id){records.delete(module,id);}
}
