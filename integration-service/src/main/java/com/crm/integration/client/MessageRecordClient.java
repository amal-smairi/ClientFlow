package com.crm.integration.client;


import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@FeignClient(name="message-records",url="${crm.gateway-url:http://localhost:8080}")
public interface MessageRecordClient {
 @GetMapping("/api/v1/{module}/{id}") Map<String,Object> record(@PathVariable("module") String module,@PathVariable("id") long id);
}
