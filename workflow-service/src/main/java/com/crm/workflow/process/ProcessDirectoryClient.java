package com.crm.workflow.process;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@FeignClient(name="auth-service",contextId="process-directory")
public interface ProcessDirectoryClient {
 @GetMapping("/api/auth/users/company/{companyId}") List<Map<String,Object>> users(@PathVariable("companyId") String companyId);
 @PostMapping("/api/auth/internal/delegations") Map<String,Object> delegate(@RequestBody Map<String,Object> request);
 @PostMapping("/api/auth/internal/authorization") Map<String,Object> authorized(@RequestBody Map<String,Object> request);
}
