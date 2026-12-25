package com.crm.workflow.service;
import com.crm.common.security.SystemDelegation;
import com.crm.workflow.client.*;
import com.crm.workflow.entity.WorkflowLog;
import com.crm.workflow.repository.WorkflowLogRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.*;
@Service
public class WorkflowJobRunner {
    private final WorkflowLogRepository logs;private final NotificationClient notifications;private final IntegrationClient integrations;private final ObjectMapper mapper;private final SystemDelegation delegation;
    private static final Pattern PLACEHOLDER=Pattern.compile("\\{\\{([A-Za-z][A-Za-z0-9_.]{0,99})\\}\\}");
    public WorkflowJobRunner(WorkflowLogRepository logs,NotificationClient notifications,IntegrationClient integrations,ObjectMapper mapper,SystemDelegation delegation){this.logs=logs;this.notifications=notifications;this.integrations=integrations;this.mapper=mapper.copy();this.delegation=delegation;}
    @Transactional
    public void execute(Long id){
        Optional<WorkflowLog> found=logs.findForUpdate(id);if(!found.isPresent())return;
        WorkflowLog log=found.get();LocalDateTime now=LocalDateTime.now(java.time.ZoneOffset.UTC);
        if(log.getStatus()!=WorkflowLog.ExecutionStatus.PENDING&&log.getStatus()!=WorkflowLog.ExecutionStatus.RETRYING&&!(log.getStatus()==WorkflowLog.ExecutionStatus.RUNNING&&log.getLockedAt()!=null&&log.getLockedAt().isBefore(now.minusMinutes(5))))return;
        if(log.getAvailableAt()!=null&&log.getAvailableAt().isAfter(now))return;
        log.setStatus(WorkflowLog.ExecutionStatus.RUNNING);log.setLockedAt(now);log.setAttempts(log.getAttempts()==null?1:log.getAttempts()+1);logs.saveAndFlush(log);
        try{
            Map<String,Object> data=mapper.readValue(log.getInputData()==null?"{}":log.getInputData(),new TypeReference<Map<String,Object>>(){});
            JsonNode params=mapper.readTree(log.getActionParams()==null||log.getActionParams().trim().isEmpty()?"{}":log.getActionParams());
            Map<String,Object> action=mapper.convertValue(render(params,data),new TypeReference<Map<String,Object>>(){});
            action.put("idempotencyKey","workflow:"+log.getId());
            Map<String,Object> result=delegation.call(log.getCompanyId(),()->dispatch(log,action,data));
            String status=String.valueOf(result.get("status"));
            if("SANDBOX_VALIDATED".equals(status)){log.setStatus(WorkflowLog.ExecutionStatus.SANDBOX_VALIDATED);log.setOutputData("Sandbox validated; no external message was sent");}
            else if("SKIPPED".equals(status)){log.setStatus(WorkflowLog.ExecutionStatus.SKIPPED);log.setOutputData("Recipient suppressed; no transport send occurred");}
            else if(Arrays.asList("SENT","DELIVERED","SUCCESS").contains(status)){log.setStatus(WorkflowLog.ExecutionStatus.SUCCESS);log.setOutputData("Action completed: "+status);}
            else if(Arrays.asList("UNKNOWN","DELIVERY_UNKNOWN","PENDING").contains(status)){log.setStatus(WorkflowLog.ExecutionStatus.FAILED);log.setOutputData("Delivery outcome requires review; the same execution key will not resend");}
            else throw new IllegalStateException("Action did not complete successfully");
            log.setExecutedAt(LocalDateTime.now(java.time.ZoneOffset.UTC));
        }catch(com.fasterxml.jackson.core.JsonProcessingException|RuntimeException ex){
            boolean retry=log.getAttempts()<3;log.setStatus(retry?WorkflowLog.ExecutionStatus.RETRYING:WorkflowLog.ExecutionStatus.FAILED);
            log.setAvailableAt(LocalDateTime.now(java.time.ZoneOffset.UTC).plusSeconds(30L*log.getAttempts()));
            log.setOutputData(retry?"Action unavailable; retry scheduled":"Action failed after 3 attempts; inspect connection settings and retry manually");
        }
        log.setLockedAt(null);logs.save(log);
    }
    private Map<String,Object> dispatch(WorkflowLog log,Map<String,Object> action,Map<String,Object> data){
        if("WEBHOOK".equals(log.getActionType()))return integrations.sendWebhook(action);
        if(!"SEND_NOTIFICATION".equals(log.getActionType())&&!"SEND_EMAIL".equals(log.getActionType()))throw new IllegalArgumentException("Unsupported stored workflow action");
        Map<String,Object> notification=new LinkedHashMap<>();notification.put("idempotencyKey",action.get("idempotencyKey"));notification.put("companyId",log.getCompanyId());
        notification.put("type","SEND_EMAIL".equals(log.getActionType())?"EMAIL":"IN_APP");
        notification.put("title",action.getOrDefault("subject",action.getOrDefault("title",log.getRuleName())));
        notification.put("message",action.getOrDefault("body",action.getOrDefault("message","Workflow matched: "+log.getRuleName())));
        notification.put("recipientUserId",action.getOrDefault("recipientUserId",data.get("assignedTo")));
        if(action.containsKey("to"))notification.put("recipientEmail",action.get("to"));
        notification.put("referenceType",log.getEntityType());notification.put("referenceId",log.getEntityId());
        return notifications.sendNotification(notification);
    }
    private JsonNode render(JsonNode node,Map<String,Object> data){
        if(node.isObject()){ObjectNode result=mapper.createObjectNode();node.fields().forEachRemaining(entry->result.set(entry.getKey(),render(entry.getValue(),data)));return result;}
        if(node.isArray()){ArrayNode result=mapper.createArrayNode();for(JsonNode item:node)result.add(render(item,data));return result;}
        if(!node.isTextual())return node;
        String value=node.asText();Matcher exact=PLACEHOLDER.matcher(value);
        if(exact.matches()){Object found=lookup(data,exact.group(1));if(found==null)throw new IllegalArgumentException("Missing workflow template field");return mapper.valueToTree(found);}
        Matcher matcher=PLACEHOLDER.matcher(value);StringBuffer result=new StringBuffer();
        while(matcher.find()){Object found=lookup(data,matcher.group(1));if(found==null)throw new IllegalArgumentException("Missing workflow template field");matcher.appendReplacement(result,Matcher.quoteReplacement(found.toString()));}
        matcher.appendTail(result);return new TextNode(result.toString());
    }
    private Object lookup(Map<String,Object> data,String path){Object value=data;for(String part:path.split("\\.")){if(!(value instanceof Map))return null;value=((Map<?,?>)value).get(part);}return value;}
}
