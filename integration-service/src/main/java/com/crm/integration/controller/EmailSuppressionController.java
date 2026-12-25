package com.crm.integration.controller;
import com.crm.integration.service.EmailSuppressionService;
import com.crm.integration.entity.EmailSuppression;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.*;
@RestController @RequestMapping({"/api/integrations/email/suppressions","/api/v1/integrations/email/suppressions"})
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The suppression service is an injected managed collaborator.")
public class EmailSuppressionController {
 private final EmailSuppressionService service;
 public EmailSuppressionController(EmailSuppressionService service){this.service=service;}
 @GetMapping public List<EmailSuppression> list(){return service.list();}
 @PostMapping public EmailSuppression add(@RequestBody Map<String,String> body){return service.add(body.get("email"),body.get("reason"));}
 @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void remove(@PathVariable long id){service.remove(id);}
}
