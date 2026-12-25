package com.crm.support.client;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@FeignClient(name="auth-service")
public interface SupportDirectoryClient {
 @GetMapping("/api/auth/users/company/{companyId}") List<Map<String,Object>> users(@PathVariable("companyId") String companyId);
}
