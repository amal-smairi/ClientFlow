package com.crm.marketing.client;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@FeignClient(name="campaign-records",url="${crm.gateway-url:http://localhost:8080}")
public interface CampaignSourceClient {
 @GetMapping("/api/v1/{module}/{id}") Map<String,Object> record(@PathVariable("module") String module,@PathVariable("id") long id);
 @GetMapping("/api/v1/platform/records/templates/{id}") Map<String,Object> template(@PathVariable("id") long id);
}
