package com.crm.customer.service;
import java.time.*;
import java.util.*;
import javax.persistence.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.crm.common.api.*;
import com.crm.common.events.DomainEvents;
import com.crm.common.records.*;
import com.crm.common.security.*;
import com.crm.customer.client.OwnerDirectoryClient;
import com.crm.customer.entity.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
@Service @Transactional
public class CustomerRecords {
 @PersistenceContext private EntityManager em;
 @Autowired private DomainEvents events;
 @Autowired private ObjectMapper json;
 @Autowired private OwnerDirectoryClient directory;
 @SuppressWarnings({"rawtypes","unchecked"}) private JpaRecords<Object> records(String module) {
  if(module.equals("activities"))guardGenericActivities();Class type;switch(module){case"leads":type=Lead.class;break;case"contacts":type=Customer.class;break;
   case"accounts":type=Account.class;break;case"tasks":case"meetings":case"calls":case"activities":type=Activity.class;break;
   default:throw ApiException.notFound();}
  return new JpaRecords(em,type,definition(module),!module.equals("activities")&&type==Activity.class);
 }
 private void guardGenericActivities(){Actor actor=ActorContext.current();if(actor.isAdmin())return;for(String typed:Arrays.asList("tasks","meetings","calls")){if(!actor.getAccess().readMode(typed).equals(actor.getAccess().readMode("activities"))||!actor.getAccess().writeMode(typed).equals(actor.getAccess().writeMode("activities")))throw new ApiException(403,"TYPED_ACTIVITY_REQUIRED","Use the Tasks, Meetings or Calls endpoint with this sharing policy.");Set<String> fields=ModuleCatalog.get(typed).fieldKeys();fields.addAll(Arrays.asList("phoneNumber","duration","outcome","direction","recordingUrl"));for(String field:fields)if(actor.canReadField(typed,field)!=actor.canReadField("activities",field)||actor.canWriteField(typed,field)!=actor.canWriteField("activities",field))throw new ApiException(403,"TYPED_ACTIVITY_REQUIRED","Use the Tasks, Meetings or Calls endpoint with this field policy.");}}
 private ModuleDefinition definition(String module) {
  ModuleDefinition source=ModuleCatalog.get(module.equals("activities")?"tasks":module);
  ModuleDefinition result=new ModuleDefinition(module,source.getLabel(),source.getGroup(),"/api/v1/"+module,source.getPermission(),source.getStatus());
  for(Map<String,Object> field:source.getFields()){List<?> options=(List<?>)field.get("options");result.field(field.get("key").toString(),field.get("label").toString(),field.get("type").toString(),Boolean.TRUE.equals(field.get("required")),options==null?new String[0]:options.stream().map(Object::toString).toArray(String[]::new));}
  if(module.equals("activities"))result.field("type","Activity type","select",true,"TASK","MEETING","CALL","EMAIL","NOTE");
  if(module.equals("contacts"))for(String key:Arrays.asList("company","website","industry","annualRevenue","zipCode","billingStreet","billingCity","billingState","billingZipCode","billingCountry","rating"))result.field(key,key,"text",false);
  if(module.equals("leads"))for(String key:Arrays.asList("numberOfEmployees","street","city","state","zipCode","country","linkedinUrl","twitterHandle","rating"))result.field(key,key,"text",false);
  if(Arrays.asList("activities","calls","tasks","meetings").contains(module))for(String key:Arrays.asList("phoneNumber","duration","outcome","direction","recordingUrl"))result.field(key,key,"text",false);
  return result;
 }
 @Transactional(readOnly=true) public List<Object> legacyList(String module,String company,String search) {ActorContext.requireCompany(company);List<Object> result=new ArrayList<>();for(int page=0;;page++){PageResponse<Object> batch=records(module).list(page,100,search,"id,asc");result.addAll(batch.getContent());if(page+1>=batch.getTotalPages())return result;}}
 @Transactional(readOnly=true) public List<LeadHistory> leadHistory(long id){records("leads").find(id);List<LeadHistory> history=em.createQuery("select h from LeadHistory h where h.leadId=:id and h.companyId=:company order by h.changedAt desc",LeadHistory.class).setParameter("id",id).setParameter("company",ActorContext.current().getCompanyId()).getResultList();history.removeIf(h->{String field=Objects.toString(h.getFieldChanged(),"");if(field.equals("CREATED")&&ActorContext.current().getAccess().hasHiddenFields("leads"))return true;return !ActorContext.current().canReadField("leads",field.equals("NOTE")?"notes":field.toLowerCase(Locale.ROOT));});return history;}
 @Transactional(readOnly=true) public PageResponse<Object> list(String module,int page,int size,String search,String sort,String filter) {
  return records(module).list(page,size,search,sort,filter);
 }
 @Transactional(readOnly=true) public Object find(String module,long id) { return records(module).find(id); }
 public Object create(String module,Map<String,Object> input) {
  Map<String,Object> values=prepare(module,input,null);Object row=records(module).create(values);after(module,row,null);return row;
 }
 public Object update(String module,long id,Map<String,Object> input) {
  Object old=records(module).find(id);Map<String,Object> before=data(old);
  if(old instanceof Lead&&((Lead)old).isConverted())throw new ApiException(409,"ALREADY_CONVERTED","A converted lead is read-only.");
  Map<String,Object> values=prepare(module,input,old);Object row=records(module).update(id,values);after(module,row,before);return row;
 }
 public void delete(String module,long id) {
  Object row=records(module).find(id);records(module).delete(id);events.publish(module,id,"DELETED",data(row));
 }
 private Map<String,Object> prepare(String module,Map<String,Object> input,Object existing) {
  Map<String,Object> values=new LinkedHashMap<>(input);Map<String,Object> previous=existing==null?Collections.emptyMap():data(existing);if(values.containsKey("assignedTo")&&!same(values.get("assignedTo"),previous.get("assignedTo"))){if(existing!=null&&values.get("assignedTo")==null)ActorContext.requireAdmin();else validateOwner(values.get("assignedTo"));}
  if(values.get("accountId")!=null&&!same(values.get("accountId"),previous.get("accountId")))records("accounts").find(number(values.get("accountId")));
  if(values.get("customerId")!=null&&!same(values.get("customerId"),previous.get("customerId")))records("contacts").find(number(values.get("customerId")));
  if(values.get("leadId")!=null&&!same(values.get("leadId"),previous.get("leadId")))records("leads").find(number(values.get("leadId")));
  if(module.equals("accounts")&&values.get("parentAccountId")!=null&&!same(values.get("parentAccountId"),previous.get("parentAccountId"))) {
   Long parent=number(values.get("parentAccountId"));Set<Long> visited=new HashSet<>();
   while(parent!=null) { if(!visited.add(parent)||(existing!=null&&parent.equals(((Account)existing).getId())))throw ApiException.invalid("An account hierarchy cannot contain a cycle.");
    parent=((Account)records("accounts").find(parent)).getParentAccountId(); }
  }
  if(existing instanceof Activity || Arrays.asList("tasks","meetings","calls","activities").contains(module)) {
   Activity old=existing instanceof Activity?(Activity)existing:null;
   String subject=values.get("subject")==null?(old==null?null:old.getSubject()):values.get("subject").toString();
   if(subject==null&&values.get("description")!=null)subject=values.get("description").toString();
   if(subject!=null)values.put("subject",subject);
   if(!values.containsKey("description")&&old==null)values.put("description",subject);
   if(old==null){values.putIfAbsent("status","NOT_STARTED");values.putIfAbsent("priority","NORMAL");values.putIfAbsent("recurrence","NONE");}
   String kind=module.equals("activities")?String.valueOf(values.getOrDefault("type",old==null?"TASK":old.getType().name())):module.equals("tasks")?"TASK":module.equals("meetings")?"MEETING":"CALL";
   if(module.equals("activities"))values.put("type",kind);
   if(kind.equals("MEETING")) {
    Object start=values.containsKey("startTime")?values.get("startTime"):old==null?null:old.getStartTime();
    Object end=values.containsKey("endTime")?values.get("endTime"):old==null?null:old.getEndTime();
    if(start==null||end==null)throw ApiException.invalid("A meeting requires start and end times.");
    LocalDateTime from=(LocalDateTime)JpaRecords.convert(LocalDateTime.class,start),to=(LocalDateTime)JpaRecords.convert(LocalDateTime.class,end);
    if(!to.isAfter(from))throw ApiException.invalid("The meeting must end after it starts.");
   }
  }
  validateLengths(module,values);return values;
 }
 private boolean same(Object a,Object b){return Objects.equals(a==null?null:a.toString(),b==null?null:b.toString());}
 private void validateLengths(String module,Map<String,Object> values){Class<?> type=module.equals("leads")?Lead.class:module.equals("contacts")?Customer.class:module.equals("accounts")?Account.class:Activity.class;for(java.lang.reflect.Field field:type.getDeclaredFields()){Object value=values.get(field.getName());if(value instanceof String&&field.getType()==String.class){Column column=field.getAnnotation(Column.class);int maximum=column==null?255:column.length();if(((String)value).length()>maximum)throw ApiException.invalid(field.getName()+" must contain at most "+maximum+" characters.");}}}
 public void validateOwner(Object value) {
  if(value==null)return;long id=number(value);Actor actor=ActorContext.current();
  if(id==actor.getUserId())return;if(!actor.isAdmin())throw ApiException.forbidden();
  boolean exists=directory.users().stream().anyMatch(u -> u.get("id") instanceof Number&&((Number)u.get("id")).longValue()==id&&Boolean.TRUE.equals(u.get("enabled"))&&actor.getCompanyId().equals(u.get("companyId")));
  if(!exists)throw ApiException.invalid("Choose an enabled owner from your company.");
 }
 private void after(String module,Object row,Map<String,Object> before) {
  if(row instanceof Customer) {
   Customer contact=(Customer)row;if(contact.getAccountId()!=null&&(before==null||!same(before.get("accountId"),contact.getAccountId())||!Objects.equals(before.get("company"),contact.getCompany()))){if(!ActorContext.current().canReadField("accounts","name"))throw new ApiException(403,"FIELD_FORBIDDEN","Linking this account copies a field restricted by your profile.");String accountName=((Account)records("accounts").find(contact.getAccountId())).getName();if(!Objects.equals(contact.getCompany(),accountName)){if(!ActorContext.current().canWriteField("contacts","company"))throw new ApiException(403,"FIELD_FORBIDDEN","Linking this account changes a field restricted by your profile.");contact.setCompany(accountName);}}
  }
  if(row instanceof Lead&&before!=null) {
   Lead lead=(Lead)row;history(lead,"STATUS",before.get("status"),lead.getStatus().name());
   history(lead,"SCORE",before.get("score"),lead.getScore());history(lead,"NOTE",before.get("notes"),lead.getNotes());
  }
  if(row instanceof Activity) {
   Activity activity=(Activity)row;
   if(activity.getStatus()==Activity.ActivityStatus.COMPLETED) {
    if(activity.getCompletedAt()==null)activity.setCompletedAt(LocalDateTime.now(ZoneOffset.UTC));
    if(activity.getRecurrence()!=Activity.Recurrence.NONE&&activity.getNextOccurrenceId()==null)repeat(activity);
   }
   if(before!=null&&!Objects.equals(before.get("reminderAt"),data(activity).get("reminderAt")))activity.setReminderSentAt(null);
  }
  em.flush();Map<String,Object> snapshot=data(row);Long id=((Number)snapshot.get("id")).longValue();
  events.publish(module,id,before==null?"CREATED":"UPDATED",snapshot);
  Object owner=snapshot.get("assignedTo");
  if(owner!=null&&(before==null?!String.valueOf(owner).equals(String.valueOf(ActorContext.current().getUserId())):!Objects.equals(before.get("assignedTo"),owner))) {
   Map<String,Object> notification=new LinkedHashMap<>();notification.put("recipientUserId",owner);
   notification.put("title","New "+module+" assignment");notification.put("message","A "+module+" record has been assigned to you.");
   notification.put("referenceType",module.equals("contacts")?"CUSTOMER":module.toUpperCase(Locale.ROOT).replaceFirst("S$",""));notification.put("referenceId",id);
   events.publish(module,id,"ASSIGNED",notification);
  }
 }
 private void repeat(Activity original) {
  Activity next=new Activity();next.setType(original.getType());next.setSubject(original.getSubject());next.setDescription(original.getDescription());
  next.setCompanyId(original.getCompanyId());next.setCustomerId(original.getCustomerId());next.setLeadId(original.getLeadId());
  next.setAssignedTo(original.getAssignedTo());next.setPerformedBy(ActorContext.current().getUserId());next.setCreatedBy(ActorContext.current().getUserId());
  next.setPriority(original.getPriority());next.setRecurrence(original.getRecurrence());
  next.setStartTime(shift(original.getStartTime(),original.getRecurrence()));next.setEndTime(shift(original.getEndTime(),original.getRecurrence()));
  next.setReminderAt(shift(original.getReminderAt(),original.getRecurrence()));
  if(original.getDueDate()!=null)next.setDueDate(shift(original.getDueDate().atStartOfDay(),original.getRecurrence()).toLocalDate());
  em.persist(next);em.flush();original.setNextOccurrenceId(next.getId());events.publish("activities",next.getId(),"CREATED",data(next));
 }
 private LocalDateTime shift(LocalDateTime time,Activity.Recurrence recurrence) {
  if(time==null)return null;switch(recurrence){case DAILY:return time.plusDays(1);case WEEKLY:return time.plusWeeks(1);case MONTHLY:return time.plusMonths(1);default:return time;}
 }
 public void history(Lead lead,String field,Object oldValue,Object value) {
  if(Objects.equals(oldValue,value)||Objects.equals(String.valueOf(oldValue),String.valueOf(value)))return;
  LeadHistory history=new LeadHistory();history.setLeadId(lead.getId());history.setCompanyId(lead.getCompanyId());
  history.setFieldChanged(field);history.setOldValue(shortValue(oldValue));history.setNewValue(shortValue(value));
  history.setChangedBy(ActorContext.current().getUserId());em.persist(history);
 }
 private String shortValue(Object value){if(value==null)return null;String s=value.toString();return s.substring(0,Math.min(500,s.length()));}
 @Transactional(readOnly=true) public List<Note> notes(String module,long id) {
  if(!Arrays.asList("leads","contacts","accounts").contains(module))throw ApiException.notFound();records(module).find(id);
  return em.createQuery("select n from Note n where n.companyId=:company and n.isDeleted=false and ((n.relatedModule=:module and n.relatedId=:id) or (:module='contacts' and n.customerId=:id)) order by n.createdAt desc",Note.class)
   .setParameter("company",ActorContext.current().getCompanyId()).setParameter("module",module).setParameter("id",id).getResultList();
 }
 public Note addNote(String module,long id,Map<String,Object> body) {
  records(module).find(id);ActorContext.requirePermission("WRITE_CUSTOMERS");String content=Objects.toString(body.get("content"),"").trim();
  if(content.isEmpty()||content.length()>16000)throw ApiException.invalid("A note must contain 1 to 16000 characters.");
  Note note=new Note();note.setContent(content);note.setCompanyId(ActorContext.current().getCompanyId());note.setCreatedBy(ActorContext.current().getUserId());
  note.setRelatedModule(module);note.setRelatedId(id);if(module.equals("contacts"))note.setCustomerId(id);
  em.persist(note);em.flush();events.publish(module,id,"NOTE_ADDED",Collections.singletonMap("noteId",note.getId()));return note;
 }
 public void deleteNote(String module,long id,long noteId) {
  records(module).find(id);ActorContext.requirePermission("WRITE_CUSTOMERS");Note note=em.find(Note.class,noteId);
  if(note==null||note.isDeleted()||!ActorContext.current().getCompanyId().equals(note.getCompanyId())
    ||!(module.equals(note.getRelatedModule())&&Long.valueOf(id).equals(note.getRelatedId())||module.equals("contacts")&&Long.valueOf(id).equals(note.getCustomerId())))throw ApiException.notFound();
  if(!ActorContext.current().isAdmin()&&!Long.valueOf(ActorContext.current().getUserId()).equals(note.getCreatedBy()))throw ApiException.forbidden();
  note.setDeleted(true);note.setDeletedAt(LocalDateTime.now(ZoneOffset.UTC));events.publish(module,id,"NOTE_DELETED",Collections.singletonMap("noteId",noteId));
 }
 @Transactional(readOnly=true) public List<Map<String,Object>> timeline(String module,long id) {
  records(module).find(id);List<Map<String,Object>> result=new ArrayList<>();
  String modules=Arrays.asList("tasks","meetings","calls").contains(module)?"(module_key=:module OR module_key='activities')":"module_key=:module";
  List<?> rows=em.createNativeQuery("SELECT id,action,actor_id,description,created_at FROM crm_audit_entries WHERE company_id=:company AND "+modules+" AND record_id=:id ORDER BY created_at DESC,id DESC LIMIT 100")
   .setParameter("company",ActorContext.current().getCompanyId()).setParameter("module",module).setParameter("id",id).getResultList();
  for(Object row:rows){Object[] values=(Object[])row;Map<String,Object> entry=new LinkedHashMap<>();entry.put("id",values[0]);entry.put("type",values[1]);entry.put("action",values[1]);entry.put("actorId",values[2]);entry.put("description",values[3]);entry.put("createdAt",values[4] instanceof java.sql.Timestamp?((java.sql.Timestamp)values[4]).toLocalDateTime():values[4]);result.add(entry);}
  return result;
 }
 @Transactional(readOnly=true) public List<Map<String,Object>> migrationReport() {
  ActorContext.requireAdmin();List<Map<String,Object>> result=new ArrayList<>();
  List<?> rows=em.createNativeQuery("SELECT id,customer_id,company_name,reason FROM customer_account_migration_review WHERE company_id=:company ORDER BY id")
   .setParameter("company",ActorContext.current().getCompanyId()).getResultList();
  for(Object row:rows){Object[] v=(Object[])row;Map<String,Object> item=new LinkedHashMap<>();item.put("id",v[0]);item.put("contactId",v[1]);item.put("companyName",v[2]);item.put("reason",v[3]);Customer customer=em.find(Customer.class,((Number)v[1]).longValue());item.put("status",customer!=null&&customer.getAccountId()!=null?"RESOLVED":"NEEDS_REVIEW");result.add(item);}return result;
 }
 @Transactional(readOnly=true) public List<Map<String,Object>> recycleBin(String module) {
  ActorContext.requireAdmin();Class<?> type=module.equals("leads")?Lead.class:module.equals("contacts")?Customer.class:module.equals("accounts")?Account.class:module.equals("activities")?Activity.class:null;if(type==null)throw ApiException.notFound();
  List<?> rows=em.createQuery("select r from "+type.getSimpleName()+" r where r.companyId=:company and r.isDeleted=true order by r.deletedAt desc",type).setParameter("company",ActorContext.current().getCompanyId()).setMaxResults(1000).getResultList();List<Map<String,Object>> result=new ArrayList<>();
  for(Object row:rows){Map<String,Object> value=data(row),entry=new LinkedHashMap<>();entry.put("id",value.get("id"));entry.put("name",value.containsKey("name")?value.get("name"):value.containsKey("subject")?value.get("subject"):Objects.toString(value.get("firstName"),"")+" "+Objects.toString(value.get("lastName"),""));entry.put("deletedAt",value.get("deletedAt"));result.add(entry);}return result;
 }
 public Object restore(String module,long id) {
  ActorContext.requireAdmin();Class<?> type=module.equals("leads")?Lead.class:module.equals("contacts")?Customer.class:module.equals("accounts")?Account.class:module.equals("activities")?Activity.class:null;if(type==null)throw ApiException.notFound();Object row=em.find(type,id);if(row==null||!ActorContext.current().getCompanyId().equals(data(row).get("companyId")))throw ApiException.notFound();org.springframework.beans.BeanWrapperImpl bean=new org.springframework.beans.BeanWrapperImpl(row);bean.setPropertyValue("deleted",false);bean.setPropertyValue("deletedAt",null);events.publish(module,id,"RESTORED",data(row));return row;
 }
 public Note updateLegacyNote(long id,Map<String,Object> body){Note n=em.find(Note.class,id);if(n==null||n.isDeleted()||!ActorContext.current().getCompanyId().equals(n.getCompanyId()))throw ApiException.notFound();ActorContext.requirePermission("WRITE_CUSTOMERS");if(!ActorContext.current().isAdmin()&&!Long.valueOf(ActorContext.current().getUserId()).equals(n.getCreatedBy()))throw ApiException.forbidden();String text=Objects.toString(body.get("content"),"").trim();if(text.isEmpty()||text.length()>16000)throw ApiException.invalid("A note must contain 1 to 16000 characters.");n.setContent(text);events.publish(n.getRelatedModule()==null?"contacts":n.getRelatedModule(),n.getRelatedId()==null?n.getCustomerId():n.getRelatedId(),"NOTE_UPDATED",Collections.singletonMap("noteId",id));return n;}
 public void deleteLegacyNote(long id){Note n=em.find(Note.class,id);if(n==null||n.isDeleted()||!ActorContext.current().getCompanyId().equals(n.getCompanyId()))throw ApiException.notFound();deleteNote(n.getRelatedModule()==null?"contacts":n.getRelatedModule(),n.getRelatedId()==null?n.getCustomerId():n.getRelatedId(),id);}
 public Map<String,Object> data(Object entity) { return json.convertValue(entity,new TypeReference<Map<String,Object>>(){}); }
 private Long number(Object value) { return (Long)JpaRecords.convert(Long.class,value); }
}
