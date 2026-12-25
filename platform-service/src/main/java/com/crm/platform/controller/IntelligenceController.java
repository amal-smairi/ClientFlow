package com.crm.platform.controller;
import com.crm.common.records.ReferenceClient;import com.crm.platform.service.IntelligenceService;
import java.util.*;import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/platform/intelligence")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The Spring-managed intelligence service is retained intentionally.")
public class IntelligenceController {
 private final IntelligenceService ai;public IntelligenceController(IntelligenceService ai){this.ai=ai;}
 @GetMapping("/capabilities") public Map<String,Object> capabilities(){return ai.capabilities();}
 @PostMapping("/summary") public Map<String,Object> summary(@RequestBody Map<String,Object> body){return ai.summary(String.valueOf(body.get("module")),ReferenceClient.id(body.get("recordId")));}
 @PostMapping("/extract") public Map<String,Object> extract(@RequestBody Map<String,Object> body){return ai.extract(body.get("text") instanceof String?(String)body.get("text"):null);}
 @PostMapping("/lead-score") public Map<String,Object> score(@RequestBody Map<String,Object> body){return ai.score(ReferenceClient.id(body.get("recordId")));}
 @PostMapping("/win-rate") public Map<String,Object> prediction(@RequestBody Map<String,Object> body){return ai.prediction(ReferenceClient.id(body.get("recordId")));}
 @PostMapping("/anomalies") public Map<String,Object> anomalies(@RequestBody Map<String,Object> body){return ai.anomalies(String.valueOf(body.get("currency")));}
 @PostMapping("/assist") public Map<String,Object> assist(@RequestHeader("Idempotency-Key") String key,@RequestBody Map<String,Object> body){return ai.assist(key,body);}
 @GetMapping("/usage") public List<Map<String,Object>> usage(){return ai.usage();}
}
