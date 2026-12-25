package com.crm.sales.client;
import java.util.*;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
@FeignClient(name="customer-service",contextId="sales-record-references",url="${CUSTOMER_SERVICE_URL:}")
public interface RecordReferencesClient {
 @GetMapping("/api/v1/{module}/{id}") Map<String,Object> record(@PathVariable("module") String module,@PathVariable("id") Long id);
}
