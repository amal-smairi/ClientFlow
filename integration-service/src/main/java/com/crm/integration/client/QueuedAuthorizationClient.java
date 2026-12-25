package com.crm.integration.client;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@FeignClient(name="auth-service",contextId="message-authorization")
public interface QueuedAuthorizationClient {
 @PostMapping("/api/auth/internal/authorization") Map<String,Object> check(@RequestBody Map<String,Object> request);
}
