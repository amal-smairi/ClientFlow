package com.crm.customer.client;
import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
@FeignClient(name="sales-service",contextId="lead-conversion-sales",url="${SALES_SERVICE_URL:}")
public interface SalesConversionClient {
 @PostMapping("/api/v1/setup/sample-data/sales") Map<String,Object> samples(@RequestBody Map<String,Object> request);
 @PostMapping("/api/v1/deals") Map<String,Object> createDeal(@RequestHeader("Idempotency-Key") String key,@RequestBody Map<String,Object> deal);
}
