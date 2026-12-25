package com.crm.inventory.controller;
import com.crm.inventory.service.InventoryService;import com.crm.common.api.*;import org.springframework.web.bind.annotation.*;import org.springframework.http.*;import java.util.*;
@RestController @RequestMapping("/api/v1/platform/records")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed collaborators are intentionally retained for dependency injection.")
public class InventoryController {
 private final InventoryService inventory;public InventoryController(InventoryService inventory){this.inventory=inventory;}
 @GetMapping("/{module}") public PageResponse<Map<String,Object>> list(@PathVariable String module,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="30") int size,@RequestParam(required=false) String search,@RequestParam(required=false) String sort,@RequestParam(required=false) String filter){return inventory.list(module,page,size,search,sort,filter);}
 @GetMapping("/{module}/{id}") public Map<String,Object> get(@PathVariable String module,@PathVariable long id){return inventory.get(module,id);}
 @GetMapping("/{module}/{id}/source-timeline") public List<Map<String,Object>> timeline(@PathVariable String module,@PathVariable long id){return inventory.timeline(module,id);}
 @PostMapping("/{module}") @IdempotentCreate @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> create(@PathVariable String module,@RequestBody Map<String,Object> data){return inventory.create(module,data);}
 @PutMapping("/{module}/{id}") public Map<String,Object> update(@PathVariable String module,@PathVariable long id,@RequestBody Map<String,Object> data){return inventory.update(module,id,data);}
 @DeleteMapping("/{module}/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable String module,@PathVariable long id){inventory.delete(module,id);}
 @PostMapping("/{module}/{id}/convert") public Map<String,Object> convert(@PathVariable String module,@PathVariable long id,@RequestBody Map<String,Object> data){return inventory.convert(module,id,String.valueOf(data.get("targetModule")));}
 @PostMapping("/guided-selling/{id}/recommend") public Map<String,Object> recommend(@PathVariable long id,@RequestBody Map<String,Object> data){Object answers=data.getOrDefault("answers",data);if(!(answers instanceof Map))throw ApiException.invalid("Answers are required.");return inventory.recommend(id,(Map<String,Object>)answers);}
}
