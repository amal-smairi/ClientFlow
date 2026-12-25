package com.crm.customer.service;
import java.time.*;
import java.util.*;
import javax.persistence.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.crm.common.events.DomainEvents;
import com.crm.common.security.SystemDelegation;
import com.crm.customer.entity.Activity;
@Component @ConditionalOnProperty(name="crm.reminders.enabled",havingValue="true",matchIfMissing=true)
public class ActivityReminderDispatcher {
 @PersistenceContext private EntityManager em;
 @Autowired private DomainEvents events;
 @Autowired private SystemDelegation delegation;
 @Scheduled(fixedDelayString="${crm.reminders.poll-ms:5000}") @Transactional public void dispatch() {
  LocalDateTime now=LocalDateTime.now(ZoneOffset.UTC);
  List<Activity> due=em.createQuery("select a from Activity a where a.isDeleted=false and a.reminderAt<=:now and a.reminderSentAt is null and a.assignedTo is not null and a.status not in (:complete,:cancelled) order by a.reminderAt",Activity.class)
   .setParameter("now",now).setParameter("complete",Activity.ActivityStatus.COMPLETED).setParameter("cancelled",Activity.ActivityStatus.CANCELLED)
   .setLockMode(LockModeType.PESSIMISTIC_WRITE).setMaxResults(50).getResultList();
  for(Activity activity:due) {
   if(activity.getReminderSentAt()!=null)continue;
   delegation.run(activity.getCompanyId(),()->{
    Map<String,Object> data=new LinkedHashMap<>();data.put("recipientUserId",activity.getAssignedTo());data.put("title","Activity reminder");
    data.put("message",activity.getSubject());data.put("referenceType",activity.getType().name());data.put("referenceId",activity.getId());
    events.publish("activities",activity.getId(),"REMINDER_DUE",data);
   });activity.setReminderSentAt(now);
  }
 }
}
