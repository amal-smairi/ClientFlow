package com.crm.marketing.controller;
import com.crm.marketing.entity.EmailTemplate;
import com.crm.marketing.service.EmailTemplateService;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import java.util.*;
@RestController @RequestMapping("/api/campaigns/templates")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The legacy adapter delegates to an injected managed service.")
public class LegacyTemplateController {
 private final EmailTemplateService templates;
 public LegacyTemplateController(EmailTemplateService templates){this.templates=templates;}
 @GetMapping public ResponseEntity<List<EmailTemplate>> list(@RequestParam(required=false) String companyId){return ResponseEntity.ok().header("Deprecation","true").header("Link","</api/v1/platform/records/templates>; rel=successor-version").body(templates.getAllActiveTemplates(companyId));}
 @PostMapping @ResponseStatus(HttpStatus.CREATED) public EmailTemplate create(@RequestBody EmailTemplate body){return templates.createTemplate(body);}
}
