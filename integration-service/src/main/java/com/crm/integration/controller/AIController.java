package com.crm.integration.controller;
import com.crm.integration.service.AIProviderService;
import java.util.*;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/integrations/ai")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The injected provider service is retained intentionally.")
public class AIController {
 private final AIProviderService ai;public AIController(AIProviderService ai){this.ai=ai;}
 @GetMapping("/capabilities") public Map<String,Object> capabilities(){return ai.capabilities();}
 @PostMapping("/generate") public Map<String,Object> generate(@RequestHeader("Idempotency-Key") String key,@RequestBody Map<String,Object> body){return ai.generate(key,body);}
 @GetMapping("/requests/{id}") public Map<String,Object> receipt(@PathVariable String id){return ai.receipt(id);}
 @GetMapping("/usage") public List<Map<String,Object>> usage(){return ai.usage();}
}
