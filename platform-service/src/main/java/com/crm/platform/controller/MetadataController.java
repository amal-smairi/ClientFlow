package com.crm.platform.controller;
import com.crm.platform.service.MetadataService;
import com.crm.common.api.PageResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.*;
@RestController @RequestMapping("/api/v1/platform/metadata/modules")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The metadata lifecycle service is an injected managed collaborator.")
public class MetadataController {
 private final MetadataService service;
 public MetadataController(MetadataService service){this.service=service;}
 @GetMapping public PageResponse<Map<String,Object>> list(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size,@RequestParam(required=false) String status){return service.list(page,size,status);}
 @PostMapping @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> create(@RequestBody Map<String,Object> body){return service.create(body);}
 @GetMapping("/{key}") public Map<String,Object> get(@PathVariable String key){return service.read(key);}
 @PutMapping("/{key}") public Map<String,Object> update(@PathVariable String key,@RequestBody Map<String,Object> body){return service.update(key,body);}
 @PostMapping("/{key}/publish") public Map<String,Object> publish(@PathVariable String key,@RequestBody(required=false) Map<String,Object> body){return service.publish(key,body);}
 @PostMapping("/{key}/archive") public Map<String,Object> archive(@PathVariable String key,@RequestBody(required=false) Map<String,Object> body){return service.archive(key,body);}
 @GetMapping("/{key}/versions") public List<Map<String,Object>> versions(@PathVariable String key){return service.versions(key);}
}
