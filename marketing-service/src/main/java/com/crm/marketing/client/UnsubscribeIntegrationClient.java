package com.crm.marketing.client;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@FeignClient(name="integration-service",contextId="campaign-unsubscribe")
public interface UnsubscribeIntegrationClient {
 @PostMapping("/api/v1/integrations/email/suppressions") Map<String,Object> register(@RequestBody Map<String,Object> request);
}
