package com.crm.marketing.controller;
import com.crm.marketing.delivery.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import java.util.*;
@RestController @RequestMapping("/api/v1/public/campaigns/unsubscribe")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The verified unsubscribe and registration services are injected collaborators.")
public class PublicUnsubscribeController {
 private final UnsubscribeService service;private final CampaignSuppressionRunner runner;
 public PublicUnsubscribeController(UnsubscribeService service,CampaignSuppressionRunner runner){this.service=service;this.runner=runner;}
 @GetMapping public Map<String,Object> preview(@RequestParam String token){return service.preview(token);}
 @PostMapping public ResponseEntity<Map<String,Object>> unsubscribe(@RequestBody Map<String,String> body){String token=body.get("token");long id=service.unsubscribe(token);runner.execute(id);Map<String,Object> result=service.preview(token);return ResponseEntity.status("REGISTERED".equals(result.get("globalSuppressionStatus"))?HttpStatus.OK:HttpStatus.ACCEPTED).body(result);}
}
