package com.crm.common.events;
import com.crm.common.security.*;import com.crm.common.api.*;import org.springframework.jdbc.core.JdbcTemplate;import org.springframework.web.bind.annotation.*;import java.util.*;
@RestController @RequestMapping("/api/v1/operations")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring/JPA manages the shared collaborators; retaining their references is intentional.")
public class OperationsController {
 private final JdbcTemplate jdbc;
 public OperationsController(JdbcTemplate jdbc){this.jdbc=jdbc;}
 @GetMapping("/jobs") public List<Map<String,Object>> jobs(){ActorContext.requireAdmin();return jdbc.queryForList("SELECT id,entity_type,entity_id,trigger_event,status,attempts,last_error,created_at,available_at FROM crm_outbox WHERE company_id=? ORDER BY created_at DESC LIMIT 100",ActorContext.current().getCompanyId());}
 @PostMapping("/jobs/{id}/retry") public Map<String,String> retry(@PathVariable String id){ActorContext.requireAdmin();int n=jdbc.update("UPDATE crm_outbox SET status='PENDING',attempts=0,available_at=CURRENT_TIMESTAMP,last_error=NULL WHERE id=? AND company_id=? AND status='FAILED'",id,ActorContext.current().getCompanyId());if(n!=1)throw ApiException.notFound();return Collections.singletonMap("status","PENDING");}
 @GetMapping("/audit") public List<Map<String,Object>> audit(){ActorContext.requireAdmin();return jdbc.queryForList("SELECT * FROM crm_audit_entries WHERE company_id=? ORDER BY created_at DESC LIMIT 200",ActorContext.current().getCompanyId());}
}
