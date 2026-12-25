package com.crm.workflow.controller;
import com.crm.workflow.dto.WorkflowTriggerDTO;
import com.crm.workflow.entity.*;
import com.crm.workflow.service.WorkflowEngine;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController
@RequestMapping({"/api/workflows", "/api/v1/workflows"})
public class WorkflowController {
    private final WorkflowEngine engine;
    @edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring owns the shared workflow service; constructor injection intentionally retains its singleton reference.")
    public WorkflowController(WorkflowEngine engine) { this.engine=engine; }
    @PostMapping("/trigger") public List<WorkflowLog> trigger(@RequestBody WorkflowTriggerDTO event) { return engine.processEvent(event); }
    @GetMapping("/rules") public List<WorkflowRule> rules() { return engine.getAllRules(); }
    @GetMapping("/rules/active") public List<WorkflowRule> active() { return engine.getActiveRules(); }
    @GetMapping("/rules/{id}") public WorkflowRule get(@PathVariable Long id) { return engine.getRuleById(id); }
    @PostMapping("/rules") @ResponseStatus(HttpStatus.CREATED) public WorkflowRule create(@RequestBody WorkflowRule rule) { return engine.createRule(rule); }
    @PutMapping("/rules/{id}") public WorkflowRule update(@PathVariable Long id,@RequestBody WorkflowRule rule) { return engine.updateRule(id,rule); }
    @PutMapping("/rules/{id}/toggle") public WorkflowRule toggle(@PathVariable Long id) { return engine.toggleRule(id); }
    @DeleteMapping("/rules/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable Long id) { engine.deleteRule(id); }
    @GetMapping("/logs") public List<WorkflowLog> logs() { return engine.getRecentLogs(); }
    @GetMapping("/logs/rule/{id}") public List<WorkflowLog> ruleLogs(@PathVariable Long id) { return engine.getLogsByRule(id); }
    @GetMapping("/logs/entity/{type}/{id}") public List<WorkflowLog> entityLogs(@PathVariable String type,@PathVariable Long id) { return engine.getLogsByEntity(type,id); }
    @PostMapping("/executions/{id}/retry") public WorkflowLog retry(@PathVariable Long id) { return engine.retry(id); }
    @GetMapping("/actions") public List<WorkflowAction> actions() { return engine.getActions(); }
    @PostMapping("/actions") @ResponseStatus(HttpStatus.CREATED) public WorkflowAction createAction(@RequestBody WorkflowAction action) { return engine.createAction(action); }
    @DeleteMapping("/actions/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void deleteAction(@PathVariable Long id) { engine.deleteAction(id); }
}
