package com.crm.analytics.client;
import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
@FeignClient(name="report-records",url="${crm.gateway-url:http://localhost:8080}")
public interface RecordSourceClient {
 @GetMapping("/api/v1/{module}") Map<String,Object> page(@PathVariable("module") String module,@RequestParam("page") int page,@RequestParam("size") int size,@RequestParam("sort") String sort,@RequestParam(value="filter",required=false) String filter);
}
