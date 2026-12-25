package com.crm.workflow.process;
import com.crm.workflow.client.*;
import com.crm.workflow.service.PayloadRenderer;
import org.springframework.stereotype.Service;
import java.util.*;
@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Action renderer and adapter clients are injected managed services.")
public class ProcessActionDispatcher {
 private final PayloadRenderer renderer;private final NotificationClient notifications;private final IntegrationClient integrations;
 public ProcessActionDispatcher(PayloadRenderer renderer,NotificationClient notifications,IntegrationClient integrations){this.renderer=renderer;this.notifications=notifications;this.integrations=integrations;}
 public Map<String,Object> execute(ProcessInstance instance,ProcessJob job,Map<String,Object> context){Map<String,Object> action=renderer.render(job.getParamsJson(),context);String key="process:"+job.getId();action.put("idempotencyKey",key);if(job.getActionType().equals("WEBHOOK"))return integrations.sendWebhook(action);if(!Arrays.asList("SEND_NOTIFICATION","SEND_EMAIL").contains(job.getActionType()))throw new IllegalArgumentException("Unsupported persisted action type.");Map<String,Object> request=new LinkedHashMap<>();request.put("companyId",instance.getCompanyId());request.put("idempotencyKey",key);request.put("type",job.getActionType().equals("SEND_EMAIL")?"EMAIL":"IN_APP");request.put("recipientUserId",action.get("recipientUserId"));request.put("recipientEmail",action.get("to"));request.put("title",action.getOrDefault("subject",action.getOrDefault("title","Process update")));request.put("message",action.getOrDefault("body",action.getOrDefault("message","A CRM process action completed.")));request.put("referenceType",instance.getModule());request.put("referenceId",instance.getRecordId());return notifications.sendNotification(request);}
}
