package com.crm.sales.client;
import java.util.*;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
@FeignClient(name="customer-service",contextId="sales-customer-samples",url="${CUSTOMER_SERVICE_URL:}")
public interface CustomerSampleClient { @PostMapping("/api/v1/setup/sample-data/customer") Map<String,Object> samples(@RequestBody Map<String,Object> request); }
