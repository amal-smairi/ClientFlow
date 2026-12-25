package com.crm.workflow.service;

import com.crm.common.security.ActorContext;
import com.crm.common.api.ApiException;
import com.crm.workflow.dto.WorkflowTriggerDTO;
import com.crm.workflow.entity.*;
import com.crm.workflow.repository.*;
import com.fasterxml.jackson.databind.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class WorkflowEngine {
    private final WorkflowRuleRepository rules;
    private final WorkflowLogRepository logs;
    private final WorkflowActionRepository actions;
    private final WorkflowEventRepository events;
    private final CriteriaEvaluator criteria;
    private final ObjectMapper mapper;
    public WorkflowEngine(WorkflowRuleRepository rules, WorkflowLogRepository logs, WorkflowActionRepository actions,
            WorkflowEventRepository events, CriteriaEvaluator criteria, ObjectMapper mapper) {
        this.rules = rules; this.logs = logs; this.actions = actions; this.events = events; this.criteria = criteria; this.mapper = mapper.copy();
    }
    private String company() { return ActorContext.current().getCompanyId(); }
    private void admin() { ActorContext.requireAdmin(); }

    /** Persist first; the worker performs side effects only after the event transaction commits. */
    @Transactional
    public List<WorkflowLog> processEvent(WorkflowTriggerDTO trigger) {
        ActorContext.requireCompany(trigger.getCompanyId());
        String company = company();
        if (trigger.getEntityId() == null || trigger.getEntityId() < 1) throw new IllegalArgumentException("Event entityId is required");
        if (trigger.getEntityType() == null || !trigger.getEntityType().matches("[A-Z][A-Z0-9_]{0,49}") ||
                trigger.getTriggerEvent() == null || !trigger.getTriggerEvent().matches("[A-Z][A-Z0-9_]{0,49}"))
            throw new IllegalArgumentException("Event type and triggerEvent must be uppercase identifiers");
        String eventId = trigger.getEventId();
        if (eventId == null || eventId.trim().isEmpty()) eventId = UUID.randomUUID().toString();
        if (eventId.length() > 120 || !eventId.matches("[A-Za-z0-9_.:-]+")) throw new IllegalArgumentException("Invalid eventId");
        String serializedData;
        String payloadHash;
        try {
            serializedData=mapper.copy().configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS,true).writeValueAsString(trigger.getData());
            byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest((trigger.getEntityType()+":"+trigger.getEntityId()+":"+trigger.getTriggerEvent()+":"+serializedData).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hash=new StringBuilder();for(byte part:digest)hash.append(String.format("%02x",part&255));payloadHash=hash.toString();
        } catch(com.fasterxml.jackson.core.JsonProcessingException|java.security.NoSuchAlgorithmException ex){throw new IllegalArgumentException("Event data must be JSON serializable");}
        Optional<WorkflowEvent> priorEvent=events.findByCompanyIdAndEventId(company,eventId);
        if(priorEvent.isPresent()){
            if(!payloadHash.equals(priorEvent.get().getPayloadHash()))throw new ApiException(409,"EVENT_ID_CONFLICT","eventId belongs to different event data");
            return logs.findByCompanyIdAndEventIdOrderById(company,eventId);
        }
        WorkflowEvent received=new WorkflowEvent();received.setCompanyId(company);received.setEventId(eventId);received.setPayloadHash(payloadHash);events.saveAndFlush(received);
        List<WorkflowLog> result = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now(java.time.ZoneOffset.UTC);
        for (WorkflowRule rule : rules.findByCompanyIdAndEntityTypeAndTriggerEventAndActiveTrueAndIsDeletedFalseOrderByPriorityDesc(company, trigger.getEntityType(), trigger.getTriggerEvent())) {
            Optional<WorkflowLog> previous = logs.findByCompanyIdAndEventIdAndRuleId(company, eventId, rule.getId());
            if (previous.isPresent()) { result.add(previous.get()); continue; }
            WorkflowLog log = new WorkflowLog(); log.setCompanyId(company); log.setEventId(eventId); log.setRuleId(rule.getId());
            log.setRuleName(rule.getName().substring(0,Math.min(100,rule.getName().length()))); log.setEntityType(trigger.getEntityType()); log.setEntityId(trigger.getEntityId());
            log.setTriggerEvent(trigger.getTriggerEvent()); log.setActionType(rule.getActionType()); log.setActionParams(rule.getActionParams());
            log.setInitiatedBy(ActorContext.current().getUserId());
            log.setInputData(serializedData);
            boolean withinDates = (rule.getActiveFrom() == null || !now.isBefore(rule.getActiveFrom())) && (rule.getActiveTo() == null || now.isBefore(rule.getActiveTo()));
            boolean matched;
            try { matched = withinDates && criteria.matches(rule.getConditionExpression(), trigger.getData()); }
            catch (IllegalArgumentException ex) { log.setStatus(WorkflowLog.ExecutionStatus.FAILED); log.setOutputData("Invalid stored criteria: " + ex.getMessage()); matched = false; }
            if (log.getStatus() != WorkflowLog.ExecutionStatus.FAILED) {
                log.setStatus(matched ? WorkflowLog.ExecutionStatus.PENDING : WorkflowLog.ExecutionStatus.SKIPPED);
                log.setOutputData(matched ? "Queued for execution" : "Condition or active dates did not match");
            }
            log.setAvailableAt(now.plusSeconds(rule.getDelaySeconds() == null ? 0 : rule.getDelaySeconds()));
            result.add(logs.save(log));
        }
        return result;
    }
    public List<WorkflowRule> getAllRules() { admin(); return rules.findByCompanyIdAndIsDeletedFalseOrderByPriorityDesc(company()); }
    public List<WorkflowRule> getActiveRules() { List<WorkflowRule> result = getAllRules(); result.removeIf(r -> !r.isActive()); return result; }
    public WorkflowRule getRuleById(Long id) { admin(); return rules.findByIdAndCompanyIdAndIsDeletedFalse(id, company()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Workflow rule not found")); }
    @Transactional
    public WorkflowRule createRule(WorkflowRule rule) {
        admin(); ActorContext.requireCompany(rule.getCompanyId()); validateRule(rule);
        rule.setId(null); rule.setCompanyId(company()); rule.setCreatedBy(ActorContext.current().getUserId()); rule.setDeleted(false);
        return rules.save(rule);
    }
    @Transactional
    public WorkflowRule updateRule(Long id, WorkflowRule value) {
        WorkflowRule existing = getRuleById(id); ActorContext.requireCompany(value.getCompanyId()); validateRule(value);
        existing.setName(value.getName()); existing.setDescription(value.getDescription()); existing.setEntityType(value.getEntityType());
        existing.setTriggerEvent(value.getTriggerEvent()); existing.setConditionExpression(value.getConditionExpression());
        existing.setActionType(value.getActionType()); existing.setActionParams(value.getActionParams()); existing.setPriority(value.getPriority());
        existing.setDelaySeconds(value.getDelaySeconds()); existing.setActive(value.isActive()); existing.setActiveFrom(value.getActiveFrom()); existing.setActiveTo(value.getActiveTo());
        return rules.save(existing);
    }
    @Transactional public WorkflowRule toggleRule(Long id) { WorkflowRule rule=getRuleById(id); if (!rule.isActive()) validateRule(rule); rule.setActive(!rule.isActive()); if(!rule.isActive())logs.cancelPending(company(),id); return rules.save(rule); }
    @Transactional public void deleteRule(Long id) { WorkflowRule rule=getRuleById(id); rule.setActive(false); rule.setDeleted(true); rule.setDeletedAt(LocalDateTime.now(java.time.ZoneOffset.UTC)); logs.cancelPending(company(),id); rules.save(rule); }
    public List<WorkflowLog> getRecentLogs() { admin(); return logs.findTop100ByCompanyIdOrderByCreatedAtDesc(company()); }
    public List<WorkflowLog> getLogsByRule(Long id) { getRuleById(id); return logs.findByCompanyIdAndRuleIdOrderByCreatedAtDesc(company(), id); }
    public List<WorkflowLog> getLogsByEntity(String type,Long id) { admin(); return logs.findByCompanyIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(company(),type,id); }
    @Transactional public WorkflowLog retry(Long id) {
        admin(); WorkflowLog log=logs.findByIdAndCompanyId(id,company()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Execution not found"));
        if (log.getStatus()!=WorkflowLog.ExecutionStatus.FAILED) throw new IllegalArgumentException("Only failed executions can be retried");
        log.setStatus(WorkflowLog.ExecutionStatus.PENDING); log.setAvailableAt(LocalDateTime.now(java.time.ZoneOffset.UTC)); log.setAttempts(0); return logs.save(log);
    }
    public List<WorkflowAction> getActions() { admin(); return actions.findByCompanyId(company()); }
    @Transactional public WorkflowAction createAction(WorkflowAction action) {
        admin(); ActorContext.requireCompany(action.getCompanyId());
        validateAction(action.getType(),action.getPayloadTemplate());
        if (action.getName()==null || action.getName().trim().isEmpty()) throw new IllegalArgumentException("Action name is required");
        if (action.getTargetEndpoint()!=null || action.getTargetService()!=null) throw new IllegalArgumentException("Arbitrary internal targets are not allowed; use a supported action type");
        action.setId(null); action.setCompanyId(company()); return actions.save(action);
    }
    @Transactional public void deleteAction(Long id) { admin(); WorkflowAction action=actions.findByIdAndCompanyId(id,company()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Action not found")); actions.delete(action); }
    private void validateRule(WorkflowRule rule) {
        if (rule.getName()==null || rule.getName().trim().isEmpty() || rule.getName().length()>200) throw new IllegalArgumentException("Rule name is required and must not exceed 200 characters");
        if (rule.getEntityType()==null || !rule.getEntityType().matches("[A-Z][A-Z0-9_]{0,49}") || rule.getTriggerEvent()==null || !rule.getTriggerEvent().matches("[A-Z][A-Z0-9_]{0,49}")) throw new IllegalArgumentException("Entity type and event must be uppercase identifiers");
        criteria.validate(rule.getConditionExpression()); validateAction(rule.getActionType(),rule.getActionParams());
        if (rule.getDelaySeconds()==null) rule.setDelaySeconds(0);
        if (rule.getDelaySeconds()<0 || rule.getDelaySeconds()>31536000) throw new IllegalArgumentException("Delay must be between 0 and 31536000 seconds");
        if (rule.getPriority()==null) rule.setPriority(0);
        if (rule.getActiveFrom()!=null && rule.getActiveTo()!=null && !rule.getActiveFrom().isBefore(rule.getActiveTo())) throw new IllegalArgumentException("activeTo must follow activeFrom");
    }
    private void validateAction(String type,String params) {
        if (!Arrays.asList("SEND_NOTIFICATION","SEND_EMAIL","WEBHOOK").contains(type)) throw new IllegalArgumentException("Supported actions are SEND_NOTIFICATION, SEND_EMAIL, WEBHOOK");
        JsonNode node;
        try { node=mapper.readTree(params==null || params.trim().isEmpty()?"{}":params); }
        catch(Exception ex) { throw new IllegalArgumentException("Action parameters must be valid JSON"); }
        if (!node.isObject()) throw new IllegalArgumentException("Action parameters must be a JSON object");
        if ("SEND_EMAIL".equals(type)) for (String field:Arrays.asList("to","subject","body")) if (!node.hasNonNull(field)||node.get(field).asText().trim().isEmpty()) throw new IllegalArgumentException("Email action requires "+field);
        if ("WEBHOOK".equals(type) && (!node.hasNonNull("url") || node.get("url").asText().trim().isEmpty())) throw new IllegalArgumentException("Webhook action requires url");
    }
}
