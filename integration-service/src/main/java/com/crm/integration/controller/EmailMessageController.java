package com.crm.integration.controller;
import com.crm.integration.service.EmailMessageService;
import com.crm.common.api.PageResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.*;
@RestController @RequestMapping({"/api/integrations/messages","/api/v1/integrations/messages"})
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The email history service is an injected managed collaborator.")
public class EmailMessageController {
 private final EmailMessageService service;
 public EmailMessageController(EmailMessageService service){this.service=service;}
 @GetMapping public PageResponse<Map<String,Object>> list(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size,@RequestParam(required=false) String referenceModule,@RequestParam(required=false) Long referenceId){return service.list(page,size,referenceModule,referenceId);}
 @PostMapping @ResponseStatus(HttpStatus.ACCEPTED) public Map<String,Object> create(@RequestHeader("Idempotency-Key") String key,@RequestBody Map<String,Object> body){return service.create(key,body);}
 @GetMapping("/{id}") public Map<String,Object> get(@PathVariable long id){return service.get(id);}
 @PostMapping("/{id}/cancel") public Map<String,Object> cancel(@PathVariable long id){return service.cancel(id);}
}
