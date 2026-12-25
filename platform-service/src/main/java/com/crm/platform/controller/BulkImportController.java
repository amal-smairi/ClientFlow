package com.crm.platform.controller;
import com.crm.platform.service.BulkImportService;
import com.crm.common.api.PageResponse;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/platform/imports")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The Spring-managed import service is retained intentionally.")
public class BulkImportController {
 private final BulkImportService jobs;
 public BulkImportController(BulkImportService jobs){this.jobs=jobs;}
 @PostMapping @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> queue(@RequestHeader("Idempotency-Key") String key,@RequestBody Map<String,Object> body){return jobs.queue(key,body);}
 @GetMapping public PageResponse<Map<String,Object>> list(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="30") int size){return jobs.list(page,size);}
 @GetMapping("/{id}") public Map<String,Object> get(@PathVariable String id){return jobs.get(id);}
 @GetMapping("/{id}/items") public PageResponse<Map<String,Object>> items(@PathVariable String id,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="30") int size){return jobs.items(id,page,size);}
 @PostMapping("/{id}/cancel") public Map<String,Object> cancel(@PathVariable String id){return jobs.cancel(id);}
 @PostMapping("/{id}/retry") public Map<String,Object> retry(@PathVariable String id){return jobs.retry(id);}
}
