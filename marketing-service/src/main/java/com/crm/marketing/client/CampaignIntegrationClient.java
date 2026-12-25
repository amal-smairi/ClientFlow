package com.crm.marketing.client;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@FeignClient(name="integration-service")
public interface CampaignIntegrationClient {
 @PostMapping("/api/v1/integrations/email/send") Map<String,Object> send(@RequestBody Map<String,Object> body,@RequestHeader("Idempotency-Key") String key);
}
