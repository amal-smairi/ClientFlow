package com.crm.workflow.client;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@FeignClient(name = "integration-service")
public interface IntegrationClient {
    @PostMapping("/api/integrations/webhook/send") Map<String, Object> sendWebhook(@RequestBody Map<String,Object> request);
}
