package com.crm.customer.client;
import java.util.List;
import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
@FeignClient(name="auth-service",contextId="customer-owner-directory",url="${AUTH_SERVICE_URL:}")
public interface OwnerDirectoryClient {
 @GetMapping("/api/auth/users") List<Map<String,Object>> users();
}
