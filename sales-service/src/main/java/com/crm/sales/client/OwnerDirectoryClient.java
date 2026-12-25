package com.crm.sales.client;
import java.util.*;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
@FeignClient(name="auth-service",contextId="sales-owner-directory",url="${AUTH_SERVICE_URL:}")
public interface OwnerDirectoryClient { @GetMapping("/api/auth/users") List<Map<String,Object>> users(); }
