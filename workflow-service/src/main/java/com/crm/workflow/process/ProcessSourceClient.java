package com.crm.workflow.process;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@FeignClient(name="process-records",url="${crm.gateway-url:http://localhost:8080}")
public interface ProcessSourceClient {
 @GetMapping("/api/v1/{module}/{id}") Map<String,Object> record(@PathVariable("module") String module,@PathVariable("id") long id);
 @GetMapping("/api/v1/{module}/{id}/access") Map<String,Object> access(@PathVariable("module") String module,@PathVariable("id") long id);
}
