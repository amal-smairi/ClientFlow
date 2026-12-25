package com.crm.sales.service;
import com.crm.common.api.*;
import com.crm.common.events.DomainEvents;
import com.crm.common.records.*;
import com.crm.common.security.*;
import com.crm.sales.client.*;
import com.crm.sales.entity.*;
import com.fasterxml.jackson.core.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import javax.persistence.*;
import java.math.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
@Service @Transactional
public class DealRecords {
 @PersistenceContext private EntityManager em;
 @Autowired private PipelineService pipelines;
 @Autowired private DomainEvents events;
 @Autowired private ObjectMapper json;
 @Autowired private RecordReferencesClient references;
 @Autowired private OwnerDirectoryClient directory;
 private JpaRecords<Deal> records(){return new JpaRecords<>(em,Deal.class,definition());}
 private ModuleDefinition definition(){ModuleDefinition result=ModuleCatalog.get("deals");if(!result.fieldKeys().contains("currency"))result.field("currency","Currency","text",true);return result;}
 @Transactional(readOnly=true) public PageResponse<Deal> list(int page,int size,String search,String sort,String filter){return records().list(page,size,search,sort,filter);}
 @Transactional(readOnly=true) public Deal find(long id){return records().find(id);}
 public Deal create(Map<String,Object> input,String key){ActorContext.requirePermission("WRITE_DEALS");
  Map<String,Object> request=new TreeMap<>();for(String field:definition().fieldKeys())if(input.containsKey(field))request.put(field,input.get(field));request.putIfAbsent("assignedTo",ActorContext.current().getUserId());String hash=hash(request);
  if(key!=null){if(!key.matches("[A-Za-z0-9:_.-]{8,100}"))throw ApiException.invalid("Invalid Idempotency-Key.");pipelines.lock();List<DealCreationKey> keys=em.createQuery("select k from DealCreationKey k where k.companyId=:company and k.requestKey=:key",DealCreationKey.class).setParameter("company",ActorContext.current().getCompanyId()).setParameter("key",key).getResultList();if(!keys.isEmpty()){DealCreationKey old=keys.get(0);if(!old.getRequestHash().equals(hash))throw new ApiException(409,"IDEMPOTENCY_CONFLICT","This key was used with a different request.");return records().find(old.getDealId());}}
  Map<String,Object> values=prepare(input,null);Deal deal=records().create(values);after(deal,null,null);
  if(key!=null){DealCreationKey saved=new DealCreationKey();saved.setCompanyId(deal.getCompanyId());saved.setRequestKey(key);saved.setRequestHash(hash);saved.setDealId(deal.getId());em.persist(saved);}return deal;
 }
 public Deal update(long id,Map<String,Object> input){Deal deal=records().find(id);String oldStage=deal.getStage();Long oldPipeline=deal.getPipelineId();Deal result=records().update(id,prepare(input,deal));after(result,oldStage,oldPipeline);return result;}
 public void delete(long id){Deal deal=records().find(id);records().delete(id);events.publish("deals",id,"DELETED",data(deal));}
 private Map<String,Object> prepare(Map<String,Object> input,Deal old){Map<String,Object> values=new LinkedHashMap<>(input);Object owner=values.get("assignedTo");
  if(values.get("value")!=null)values.put("value",JpaRecords.decimal(values.get("value").toString()));
  if(values.containsKey("assignedTo")&&old!=null&&owner==null&&old.getAssignedTo()!=null)ActorContext.requireAdmin();
  if(owner!=null&&(old==null||!owner.toString().equals(Objects.toString(old.getAssignedTo(),"")))){long id=((Number)JpaRecords.convert(Long.class,owner)).longValue();Actor actor=ActorContext.current();if(id!=actor.getUserId()){ActorContext.requireAdmin();boolean found=directory.users().stream().anyMatch(u->u.get("id") instanceof Number&&((Number)u.get("id")).longValue()==id&&Boolean.TRUE.equals(u.get("enabled"))&&actor.getCompanyId().equals(u.get("companyId")));if(!found)throw ApiException.invalid("Choose an enabled owner from your company.");}}
  for(String field:Arrays.asList("accountId","customerId"))if(values.get(field)!=null&&(old==null||!values.get(field).toString().equals(Objects.toString(field.equals("accountId")?old.getAccountId():old.getCustomerId(),"")))){String module=field.equals("accountId")?"accounts":"contacts";Map<String,Object> ref=references.record(module,(Long)JpaRecords.convert(Long.class,values.get(field)));if(ref==null||!ActorContext.current().getCompanyId().equals(ref.get("companyId")))throw ApiException.invalid("Choose a "+module+" record in your company.");if(module.equals("contacts")&&ref.get("accountId")!=null){Object requestedAccount=values.containsKey("accountId")?values.get("accountId"):old==null?null:old.getAccountId();if(requestedAccount!=null&&!requestedAccount.toString().equals(ref.get("accountId").toString()))throw ApiException.invalid("The selected contact belongs to a different account.");if(requestedAccount==null)values.put("accountId",ref.get("accountId"));}}
  Object pipeline=values.containsKey("pipelineId")?values.get("pipelineId"):old==null?null:old.getPipelineId();long pipelineId=pipeline==null?pipelines.defaultPipeline().getId():(Long)JpaRecords.convert(Long.class,pipeline);pipelines.find(pipelineId);values.put("pipelineId",pipelineId);
  String code=Objects.toString(values.getOrDefault("stage",old==null?"NEW":old.getStage()),"").toUpperCase(Locale.ROOT);PipelineStage stage=pipelines.stage(pipelineId,code);values.put("stage",stage.getCode());
  if(stage.isClosed()||!values.containsKey("probability")&&(old==null||!code.equals(old.getStage())||!Long.valueOf(pipelineId).equals(old.getPipelineId())))values.put("probability",stage.getProbability());
  String currency=Objects.toString(values.getOrDefault("currency",old==null?"INR":old.getCurrency()),"").toUpperCase(Locale.ROOT);try{Currency.getInstance(currency);}catch(IllegalArgumentException e){throw ApiException.invalid("Choose a supported ISO currency code.");}values.put("currency",currency);
  for(java.lang.reflect.Field field:Deal.class.getDeclaredFields()){Object value=values.get(field.getName());if(value instanceof String&&field.getType()==String.class){Column column=field.getAnnotation(Column.class);int maximum=column==null?255:column.length();if(((String)value).length()>maximum)throw ApiException.invalid(field.getName()+" must contain at most "+maximum+" characters.");}}return values;
 }
 private void after(Deal deal,String oldStage,Long oldPipeline){PipelineStage stage=pipelines.stage(deal.getPipelineId(),deal.getStage());if(stage.isClosed()){if(deal.getClosedAt()==null)deal.setClosedAt(LocalDateTime.now(ZoneOffset.UTC));}else deal.setClosedAt(null);
  if(oldStage==null||!oldStage.equals(deal.getStage())||!Objects.equals(oldPipeline,deal.getPipelineId())){DealStageHistory history=new DealStageHistory();history.setCompanyId(deal.getCompanyId());history.setDealId(deal.getId());history.setPipelineId(deal.getPipelineId());history.setFromStage(oldStage);history.setToStage(deal.getStage());history.setChangedBy(ActorContext.current().getUserId());history.setChangedAt(LocalDateTime.now(ZoneOffset.UTC));history.setValue(deal.getValue());history.setProbability(deal.getProbability());history.setCurrency(deal.getCurrency());em.persist(history);}
  em.flush();events.publish("deals",deal.getId(),oldStage==null?"CREATED":"UPDATED",data(deal));
 }
 @Transactional(readOnly=true) public List<DealStageHistory> stageHistory(long id){records().find(id);if(!ActorContext.current().canReadField("deals","stage")||!ActorContext.current().canReadField("deals","value")||!ActorContext.current().canReadField("deals","probability")||!ActorContext.current().canReadField("deals","currency"))throw ApiException.forbidden();return em.createQuery("select h from DealStageHistory h where h.dealId=:id and h.companyId=:company order by h.changedAt desc,h.id desc",DealStageHistory.class).setParameter("id",id).setParameter("company",ActorContext.current().getCompanyId()).getResultList();}
 @Transactional(readOnly=true) public List<Map<String,Object>> timeline(long id){records().find(id);if(!ActorContext.current().canReadField("deals","stage"))throw ApiException.forbidden();List<Map<String,Object>> result=new ArrayList<>();for(DealStageHistory h:stageHistory(id)){Map<String,Object> entry=new LinkedHashMap<>();entry.put("id","stage-"+h.getId());entry.put("action","STAGE_CHANGED");entry.put("type","STAGE_CHANGED");entry.put("description",h.getFromStage()==null?"Deal created in "+h.getToStage():h.getFromStage()+" → "+h.getToStage());entry.put("actorId",h.getChangedBy());entry.put("createdAt",h.getChangedAt());result.add(entry);}return result;}
 @Transactional(readOnly=true) public List<Map<String,Object>> forecast(LocalDate from,LocalDate to,Long pipelineId){ActorContext.requirePermission("READ_DEALS");if(from==null||to==null||to.isBefore(from)||to.isAfter(from.plusYears(5)))throw ApiException.invalid("Supply a valid forecast date range of at most five years.");if(pipelineId!=null)pipelines.find(pipelineId);TypedQuery<Deal> query=em.createQuery("select d from Deal d where d.companyId=:company and d.isDeleted=false and d.expectedCloseDate between :from and :to"+(pipelineId==null?"":" and d.pipelineId=:pipeline"),Deal.class).setParameter("company",ActorContext.current().getCompanyId()).setParameter("from",from).setParameter("to",to);
  if(pipelineId!=null)query.setParameter("pipeline",pipelineId);List<Deal> deals=query.getResultList();Actor actor=ActorContext.current();if(!actor.canReadField("deals","value")||!actor.canReadField("deals","probability")||!actor.canReadField("deals","currency"))throw ApiException.forbidden();if(!actor.isAdmin()&&!"ORG".equals(actor.getAccess().readMode("deals"))){Set<Long> owners=actor.getAccess().owners("deals",false,actor.getUserId()),shared=RecordAccessRules.shared(em,"deals",false);deals.removeIf(d->!owners.contains(d.getAssignedTo()==null?d.getCreatedBy():d.getAssignedTo())&&!shared.contains(d.getId()));}
  Map<String,Map<String,Object>> groups=new TreeMap<>();for(Deal d:deals){Map<String,Object> group=groups.computeIfAbsent(d.getCurrency(),c->{Map<String,Object> g=new LinkedHashMap<>();g.put("currency",c);g.put("openAmount",BigDecimal.ZERO);g.put("weightedAmount",BigDecimal.ZERO);g.put("wonAmount",BigDecimal.ZERO);g.put("lostAmount",BigDecimal.ZERO);g.put("count",0L);return g;});PipelineStage s=pipelines.stage(d.getPipelineId(),d.getStage());BigDecimal amount=d.getValue()==null?BigDecimal.ZERO:d.getValue();String metric=s.isClosed()?(s.isWon()?"wonAmount":"lostAmount"):"openAmount";group.put(metric,((BigDecimal)group.get(metric)).add(amount));group.put("count",((Long)group.get("count"))+1);if(!s.isClosed())group.put("weightedAmount",((BigDecimal)group.get("weightedAmount")).add(amount.multiply(BigDecimal.valueOf(d.getProbability()==null?s.getProbability():d.getProbability())).divide(BigDecimal.valueOf(100),2,RoundingMode.HALF_UP)));}return new ArrayList<>(groups.values());
 }
 @Transactional(readOnly=true) public List<Map<String,Object>> recycleBin(){ActorContext.requireAdmin();List<Map<String,Object>> result=new ArrayList<>();for(Deal d:em.createQuery("select d from Deal d where d.companyId=:company and d.isDeleted=true order by d.deletedAt desc",Deal.class).setParameter("company",ActorContext.current().getCompanyId()).setMaxResults(1000).getResultList()){Map<String,Object> row=new LinkedHashMap<>();row.put("id",d.getId());row.put("name",d.getTitle());row.put("deletedAt",d.getDeletedAt());result.add(row);}return result;}
 public Deal restore(long id){ActorContext.requireAdmin();Deal deal=em.find(Deal.class,id);if(deal==null||!ActorContext.current().getCompanyId().equals(deal.getCompanyId()))throw ApiException.notFound();deal.setDeleted(false);deal.setDeletedAt(null);events.publish("deals",id,"RESTORED",data(deal));return deal;}
 public Map<String,Object> data(Object value){return json.convertValue(value,new TypeReference<Map<String,Object>>(){});}
 private String hash(Object value){try{byte[] digest=MessageDigest.getInstance("SHA-256").digest(json.writeValueAsString(value).getBytes(StandardCharsets.UTF_8));StringBuilder result=new StringBuilder();for(byte b:digest)result.append(String.format("%02x",b&255));return result.toString();}catch(NoSuchAlgorithmException|JsonProcessingException e){throw new IllegalStateException("Could not encode request",e);}}
}
