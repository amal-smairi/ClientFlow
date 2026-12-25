package com.crm.integration.service;
import com.crm.integration.dto.EmailRequest;
import com.crm.integration.entity.EmailMessage;
import com.crm.integration.repository.EmailMessageRepository;
import com.crm.common.security.SystemDelegation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Injected repository and delivery services are shared managed collaborators.")
public class EmailMessageRunner {
 private final EmailMessageRepository repository;private final EmailMessageService messages;private final EmailService email;private final SystemDelegation delegation;private final com.crm.integration.client.QueuedAuthorizationClient authorization;
 public EmailMessageRunner(EmailMessageRepository repository,EmailMessageService messages,EmailService email,SystemDelegation delegation,com.crm.integration.client.QueuedAuthorizationClient authorization){this.repository=repository;this.messages=messages;this.email=email;this.delegation=delegation;this.authorization=authorization;}
 @Transactional public void execute(long id){EmailMessage m=repository.locked(id).orElse(null);if(m==null||!Arrays.asList("QUEUED","SCHEDULED").contains(m.getStatus())||m.getAvailableAt().isAfter(LocalDateTime.now(ZoneOffset.UTC)))return;EmailRequest request=new EmailRequest();request.setTo(m.getTo());request.setCc(messages.list(m.getCcJson()));request.setBcc(messages.list(m.getBccJson()));request.setSubject(m.getSubject());request.setBody(m.getBody());request.setHtml(m.isHtml());request.setIdempotencyKey("message:"+m.getId());m.setAttempts(m.getAttempts()+1);Map<String,Object> receipt;
  try{Map<String,Object> check=new LinkedHashMap<>();check.put("companyId",m.getCompanyId());check.put("userId",m.getOwnerUserId());check.put("anyPermissions",Arrays.asList("WRITE_CUSTOMERS","WRITE_DEALS"));Map<String,Object> decision=delegation.call(m.getCompanyId(),()->authorization.check(check));if(decision==null||!decision.containsKey("authorized"))throw new IllegalStateException("Authorization response unavailable");if(!Boolean.TRUE.equals(decision.get("authorized"))){m.setStatus("CANCELLED");m.setError("The sender is no longer authorized. No transport send occurred.");return;}receipt=delegation.call(m.getCompanyId(),()->m.isHtml()?email.sendHtmlEmail(request):email.sendSimpleEmail(request));}catch(RuntimeException e){if(e instanceof IllegalArgumentException||m.getAttempts()>=3){m.setStatus("FAILED");m.setError("Email could not be sent. Verify SMTP configuration and inspect the delivery receipts before composing a replacement.");return;}m.setAvailableAt(LocalDateTime.now(ZoneOffset.UTC).plusSeconds(30L*m.getAttempts()));m.setError("Delivery service unavailable. Retrying with the same receipt key.");return;}
  String status=receipt==null?"UNKNOWN":String.valueOf(receipt.get("status"));if(!Arrays.asList("SENT","SANDBOX_VALIDATED","SKIPPED","FAILED").contains(status))status="UNKNOWN";m.setStatus(status);if(receipt!=null&&receipt.get("deliveryId") instanceof Number)m.setDeliveryId(((Number)receipt.get("deliveryId")).longValue());m.setError(status.equals("UNKNOWN")?"SMTP acknowledgement is uncertain. Automatic sending stopped; inspect the receipt.":status.equals("SKIPPED")?"Recipient opted out; no transport send occurred.":status.equals("FAILED")?"Delivery was rejected; inspect its receipt.":null);
 }
}
