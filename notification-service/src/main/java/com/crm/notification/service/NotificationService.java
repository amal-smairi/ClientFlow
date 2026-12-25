package com.crm.notification.service;
import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import com.crm.notification.client.IntegrationClient;
import com.crm.notification.client.UserDirectoryClient;
import com.crm.notification.entity.Notification;
import com.crm.notification.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;
@Service
public class NotificationService {
    private final NotificationRepository repository;private final IntegrationClient integration;private final SystemDelegation delegation;private final UserDirectoryClient directory;
    public NotificationService(NotificationRepository repository,IntegrationClient integration,SystemDelegation delegation,UserDirectoryClient directory){this.repository=repository;this.integration=integration;this.delegation=delegation;this.directory=directory;}
    private String company(){return ActorContext.current().getCompanyId();}
    private void own(Long user){if(user==null || (!ActorContext.current().isAdmin() && ActorContext.current().getUserId()!=user))throw ApiException.forbidden();}
    private void sendAccess(Notification notification){
        Actor actor=ActorContext.current();
        if(actor.isService()||actor.isAdmin())return;
        if(notification.getType()!=Notification.NotificationType.IN_APP)throw ApiException.forbidden();
        if(notification.getRecipientUserId()!=null && notification.getRecipientUserId()==actor.getUserId())return;
        boolean writer=Arrays.asList("WRITE_CUSTOMERS","WRITE_DEALS","WRITE_TICKETS","WRITE_CAMPAIGNS").stream().anyMatch(actor.getPermissions()::contains);
        if(!writer)throw ApiException.forbidden();
    }
    public Map<String,Object> sendFromWorkflow(Map<String,Object> payload){
        Notification value=new Notification();
        String type=String.valueOf(payload.getOrDefault("type","IN_APP"));
        if("WORKFLOW_TRIGGER".equals(type))type="IN_APP";
        try{value.setType(Notification.NotificationType.valueOf(type));}catch(IllegalArgumentException ex){throw ApiException.invalid("Unsupported notification type");}
        value.setTitle(String.valueOf(payload.getOrDefault("title",payload.getOrDefault("ruleName","Notification"))));
        value.setMessage(String.valueOf(payload.getOrDefault("message","")));
        if(payload.get("companyId")!=null)value.setCompanyId(payload.get("companyId").toString());
        if(payload.get("recipientUserId")!=null)try{value.setRecipientUserId(Long.valueOf(payload.get("recipientUserId").toString()));}catch(NumberFormatException ex){throw ApiException.invalid("Invalid recipientUserId");}
        if(payload.get("recipientEmail")!=null)value.setRecipientEmail(payload.get("recipientEmail").toString());
        else if(payload.get("to")!=null)value.setRecipientEmail(payload.get("to").toString());
        if(payload.get("idempotencyKey")!=null)value.setIdempotencyKey(payload.get("idempotencyKey").toString());
        if(payload.get("referenceType")!=null)value.setReferenceType(payload.get("referenceType").toString());
        if(payload.get("referenceId")!=null)try{value.setReferenceId(Long.valueOf(payload.get("referenceId").toString()));}catch(NumberFormatException ex){throw ApiException.invalid("Invalid referenceId");}
        Notification saved=sendNotification(value);Map<String,Object> result=new LinkedHashMap<>();result.put("status",saved.getStatus().name());result.put("notificationId",saved.getId());result.put("deliveryId",saved.getDeliveryId());result.put("error",saved.getErrorMessage());return result;
    }
    @Transactional
    public Notification sendNotification(Notification value){return create(value,false);}
    @Transactional
    public Notification requestAccess(String message){
        if(message==null||message.trim().isEmpty()||message.length()>2000)throw ApiException.invalid("Access request must contain 1 to 2000 characters");
        if(ActorContext.current().isService())throw ApiException.forbidden();
        Long admin=null;
        for(Map<String,Object> user:directory.users(company())){
            Object roles=user.get("roles");
            if(roles instanceof Collection&&((Collection<?>)roles).contains("ROLE_ADMIN")&&Boolean.TRUE.equals(user.get("enabled"))&&user.get("id") instanceof Number){admin=((Number)user.get("id")).longValue();break;}
        }
        if(admin==null)throw new ApiException(503,"ADMIN_UNAVAILABLE","No active administrator is available for this company");
        Notification value=new Notification();value.setType(Notification.NotificationType.IN_APP);value.setRecipientUserId(admin);value.setTitle("Access request from user #"+ActorContext.current().getUserId());value.setMessage(message.trim());
        return create(value,true);
    }
    private Notification create(Notification value,boolean accessRequest){
        ActorContext.requireCompany(value.getCompanyId());if(!accessRequest)sendAccess(value);
        if(value.getType()!=Notification.NotificationType.IN_APP&&value.getType()!=Notification.NotificationType.EMAIL)throw ApiException.invalid("Only in-app and email notification adapters are available");
        if(value.getTitle()==null||value.getTitle().trim().isEmpty()||value.getTitle().length()>200)throw ApiException.invalid("Title is required and must not exceed 200 characters");
        if(value.getType()==Notification.NotificationType.IN_APP && (value.getRecipientUserId()==null||value.getRecipientUserId()<1))throw ApiException.invalid("An in-app recipientUserId is required");
        if(value.getType()==Notification.NotificationType.EMAIL && (value.getRecipientEmail()==null||value.getRecipientEmail().trim().isEmpty()||value.getMessage()==null||value.getMessage().trim().isEmpty()))throw ApiException.invalid("Email recipient and message are required");
        if(value.getMessage()!=null&&value.getMessage().length()>1000000)throw ApiException.invalid("Notification message exceeds allowed size");
        if(value.getRecipientUserId()!=null&&!ActorContext.current().isService()&&value.getRecipientUserId()!=ActorContext.current().getUserId()){
            boolean found=directory.users(company()).stream().anyMatch(user->user.get("id") instanceof Number&&((Number)user.get("id")).longValue()==value.getRecipientUserId()&&Boolean.TRUE.equals(user.get("enabled")));
            if(!found)throw ApiException.invalid("Recipient must be an active user in this company");
        }
        String key=value.getIdempotencyKey();if(key==null||key.trim().isEmpty())key=UUID.randomUUID().toString();if(!key.matches("[A-Za-z0-9_.:/-]{1,190}"))throw ApiException.invalid("Invalid idempotency key");
        Optional<Notification> previous=repository.findByCompanyIdAndIdempotencyKey(company(),key);
        if(previous.isPresent()){
            Notification existing=previous.get();
            if(existing.getType()!=value.getType()||!Objects.equals(existing.getRecipientUserId(),value.getRecipientUserId())||!Objects.equals(existing.getRecipientEmail(),value.getRecipientEmail())||!Objects.equals(existing.getTitle(),value.getTitle())||!Objects.equals(existing.getMessage(),value.getMessage()))throw new ApiException(409,"IDEMPOTENCY_CONFLICT","Idempotency key belongs to another notification");
            return existing;
        }
        value.setId(null);value.setCompanyId(company());value.setIdempotencyKey(key);value.setCreatedBy(ActorContext.current().getUserId());value.setDeleted(false);value.setReadAt(null);value.setSentAt(null);value.setSource(ActorContext.current().isService()?"WORKFLOW":"USER_ACTION");value.setStatus(Notification.NotificationStatus.PENDING);
        Notification saved=repository.saveAndFlush(value);
        if(value.getType()==Notification.NotificationType.IN_APP){saved.setStatus(Notification.NotificationStatus.DELIVERED);saved.setSentAt(LocalDateTime.now(java.time.ZoneOffset.UTC));return repository.save(saved);}
        Map<String,Object> request=new LinkedHashMap<>();request.put("to",saved.getRecipientEmail());request.put("subject",saved.getTitle());request.put("body",saved.getMessage());request.put("idempotencyKey","notification:"+UUID.nameUUIDFromBytes((company()+":"+saved.getIdempotencyKey()).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString());
        try{
            Map<String,Object> result=delegation.call(company(),()->integration.sendEmail(request));String status=String.valueOf(result.get("status"));
            if(result.get("deliveryId") instanceof Number)saved.setDeliveryId(((Number)result.get("deliveryId")).longValue());
            if("SENT".equals(status)){saved.setStatus(Notification.NotificationStatus.SENT);saved.setSentAt(LocalDateTime.now(java.time.ZoneOffset.UTC));}
            else if("SKIPPED".equals(status)){saved.setStatus(Notification.NotificationStatus.SKIPPED);saved.setErrorMessage("Recipient opted out; no transport send occurred");}
            else if("SANDBOX_VALIDATED".equals(status))saved.setStatus(Notification.NotificationStatus.SANDBOX_VALIDATED);
            else if("UNKNOWN".equals(status)||"PENDING".equals(status)){saved.setStatus(Notification.NotificationStatus.DELIVERY_UNKNOWN);saved.setErrorMessage("Delivery outcome requires review; automatic resend is disabled");}
            else{saved.setStatus(Notification.NotificationStatus.FAILED);saved.setErrorMessage("Email delivery failed; inspect the integration receipt");}
        }catch(Exception ex){saved.setStatus(Notification.NotificationStatus.DELIVERY_UNKNOWN);saved.setErrorMessage("Email service response unavailable; inspect delivery before retrying");}
        return repository.save(saved);
    }
    @Transactional public Map<String,Object> backfillLegacy(boolean dryRun){
        ActorContext.requireAdmin();List<Long> recipients=new ArrayList<>();
        for(Map<String,Object> user:directory.users(company()))if(user.get("id") instanceof Number)recipients.add(((Number)user.get("id")).longValue());
        long eligible=0,updated=0;
        for(int start=0;start<recipients.size();start+=100){List<Long> batch=recipients.subList(start,Math.min(start+100,recipients.size()));eligible+=repository.countByCompanyIdIsNullAndRecipientUserIdIn(batch);if(!dryRun)updated+=repository.scopeLegacy(company(),batch);}
        Map<String,Object> result=new LinkedHashMap<>();result.put("dryRun",dryRun);result.put("eligible",eligible);result.put("updated",updated);return result;
    }
    public List<Notification> getUserNotifications(Long user){own(user);return repository.findByCompanyIdAndRecipientUserIdAndIsDeletedFalseOrderByCreatedAtDesc(company(),user);}
    public List<Notification> getUnreadNotifications(Long user){own(user);return repository.findByCompanyIdAndRecipientUserIdAndTypeAndReadAtIsNullAndIsDeletedFalseOrderByCreatedAtDesc(company(),user,Notification.NotificationType.IN_APP);}
    public long getUnreadCount(Long user){own(user);return repository.countByCompanyIdAndRecipientUserIdAndTypeAndReadAtIsNullAndIsDeletedFalse(company(),user,Notification.NotificationType.IN_APP);}
    @Transactional public Notification markAsRead(Long id){Notification value=repository.findByIdAndCompanyIdAndIsDeletedFalse(id,company()).orElseThrow(ApiException::notFound);own(value.getRecipientUserId());value.setReadAt(LocalDateTime.now(java.time.ZoneOffset.UTC));value.setStatus(Notification.NotificationStatus.READ);return repository.save(value);}
    @Transactional public void markAllAsRead(Long user){List<Notification> values=getUnreadNotifications(user);for(Notification value:values){value.setReadAt(LocalDateTime.now(java.time.ZoneOffset.UTC));value.setStatus(Notification.NotificationStatus.READ);}repository.saveAll(values);}
}
