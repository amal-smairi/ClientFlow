package com.crm.notification.client;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@FeignClient(name="auth-service")
public interface UserDirectoryClient {
    @GetMapping("/api/auth/users/company/{companyId}") List<Map<String,Object>> users(@PathVariable("companyId") String companyId);
}
