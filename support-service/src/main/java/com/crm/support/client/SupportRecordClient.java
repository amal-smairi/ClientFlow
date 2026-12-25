package com.crm.support.client;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@FeignClient(name="support-records",url="${crm.gateway-url:http://localhost:8080}")
public interface SupportRecordClient {
 @GetMapping("/api/v1/contacts/{id}") Map<String,Object> contact(@PathVariable("id") long id);
}
