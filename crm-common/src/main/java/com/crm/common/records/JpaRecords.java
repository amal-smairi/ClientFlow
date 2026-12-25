package com.crm.common.records;
import com.crm.common.api.*;import com.crm.common.security.*;
import org.springframework.beans.BeanWrapperImpl;import javax.persistence.*;import javax.persistence.criteria.*;
import java.math.BigDecimal;import java.time.*;import java.util.*;
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring/JPA manages the shared collaborators; retaining their references is intentional.")
public class JpaRecords<T> {
 private final EntityManager em;private final Class<T> type;private final ModuleDefinition definition;private final boolean typedActivity;
 public JpaRecords(EntityManager em,Class<T> type,ModuleDefinition definition){this(em,type,definition,false);}
 public JpaRecords(EntityManager em,Class<T> type,ModuleDefinition definition,boolean typedActivity){this.em=em;this.type=type;this.definition=definition;this.typedActivity=typedActivity;}
 private void permission(String action){ActorContext.requirePermission(action+"_"+definition.getPermission());}
 private BeanWrapperImpl bean(Object entity){return new BeanWrapperImpl(entity);}
 private boolean has(Object entity,String name){return bean(entity).isReadableProperty(name);}
 private Object get(Object entity,String name){return has(entity,name)?bean(entity).getPropertyValue(name):null;}
 public T find(long id){permission("READ");T entity=em.find(type,id);if(entity==null||Boolean.TRUE.equals(get(entity,"deleted"))||Boolean.TRUE.equals(get(entity,"isDeleted")))throw ApiException.notFound();Object company=get(entity,"companyId");if(company==null||!ActorContext.current().getCompanyId().equals(company))throw ApiException.notFound();if(typedActivity&&!activityType().equals(String.valueOf(get(entity,"type"))))throw ApiException.notFound();RecordAccessRules.requireRead(em,definition.getKey(),id,owner(entity));return entity;}
 private Object owner(Object entity){Object owner=get(entity,"assignedTo");if(owner==null)owner=get(entity,"createdBy");if(owner==null)owner=get(entity,"performedBy");return owner;}
 public void writable(T entity){permission("WRITE");RecordAccessRules.requireWrite(em,definition.getKey(),((Number)get(entity,"id")).longValue(),owner(entity));}
 public PageResponse<T> list(int page,int size,String search,String sort){return list(page,size,search,sort,null);}
 public PageResponse<T> list(int page,int size,String search,String sort,String filter){
 permission("READ");if(page<0||page>100000||size<1||size>100)throw ApiException.invalid("Page must be non-negative and size between 1 and 100.");
 CriteriaBuilder cb=em.getCriteriaBuilder();CriteriaQuery<T> q=cb.createQuery(type);Root<T> root=q.from(type);List<Predicate> predicates=predicates(cb,root,search,filter);q.where(predicates.toArray(new Predicate[0]));
 String[] order=(sort==null?"createdAt,desc":sort.replace(':',',')).split(",");String field=order[0];Set<String> fields=definition.fieldKeys();fields.removeIf(f->!ActorContext.current().canReadField(definition.getKey(),f));fields.add("id");fields.add("createdAt");fields.add("updatedAt");if(!fields.contains(field))throw ApiException.invalid("Unsupported sort field.");q.orderBy(order.length>1&&"asc".equalsIgnoreCase(order[1])?cb.asc(root.get(field)):cb.desc(root.get(field)));
 List<T> data=em.createQuery(q).setFirstResult(page*size).setMaxResults(size).getResultList();CriteriaQuery<Long> count=cb.createQuery(Long.class);Root<T> cr=count.from(type);count.select(cb.count(cr)).where(predicates(cb,cr,search,filter).toArray(new Predicate[0]));return new PageResponse<>(data,em.createQuery(count).getSingleResult(),page,size);
 }
 private List<Predicate> predicates(CriteriaBuilder cb,Root<T> root,String search,String filter){
 List<Predicate> out=new ArrayList<>();out.add(cb.equal(root.get("companyId"),ActorContext.current().getCompanyId()));
 if(root.getModel().getAttributes().stream().anyMatch(a->a.getName().equals("isDeleted")))out.add(cb.isFalse(root.get("isDeleted")));
 Actor current=ActorContext.current();if(!current.isAdmin()&&!"ORG".equals(current.getAccess().readMode(definition.getKey()))){String ownerField=root.getModel().getAttributes().stream().anyMatch(a->a.getName().equals("assignedTo"))?"assignedTo":root.getModel().getAttributes().stream().anyMatch(a->a.getName().equals("createdBy"))?"createdBy":"performedBy";Set<Long> shares=RecordAccessRules.shared(em,definition.getKey(),false);Predicate own=root.get(ownerField).in(current.getAccess().owners(definition.getKey(),false,current.getUserId()));out.add(shares.isEmpty()?own:cb.or(own,root.get("id").in(shares)));}
 if(typedActivity)out.add(cb.equal(root.get("type"),enumValue(root.get("type").getJavaType(),activityType())));
 if(search!=null&&!search.trim().isEmpty()){String escaped=search.trim().toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_");List<Predicate> matches=new ArrayList<>();for(Map<String,Object> field:definition.getFields()){String key=field.get("key").toString();if(!ActorContext.current().canReadField(definition.getKey(),key))continue;try{if(root.get(key).getJavaType()==String.class)matches.add(cb.like(cb.lower(root.get(key)),"%"+escaped+"%",'\\'));}catch(IllegalArgumentException ignored){} }if(!matches.isEmpty())out.add(cb.or(matches.toArray(new Predicate[0])));}
 if(filter!=null&&!filter.trim().isEmpty())out.add(JpaFilter.parse(cb,root,readableFields(),filter));
 return out;}
 private Set<String> readableFields(){Set<String> fields=definition.fieldKeys();fields.removeIf(f->!ActorContext.current().canReadField(definition.getKey(),f));return fields;}
 private String activityType(){return definition.getKey().equals("tasks")?"TASK":definition.getKey().equals("meetings")?"MEETING":"CALL";}
 @SuppressWarnings({"unchecked","rawtypes"}) private Object enumValue(Class<?> c,String s){return Enum.valueOf((Class<? extends Enum>)c,s);}
 public T create(Map<String,Object> values){permission("WRITE");try{T entity=type.getDeclaredConstructor().newInstance();apply(entity,values);BeanWrapperImpl b=bean(entity);b.setPropertyValue("companyId",ActorContext.current().getCompanyId());if(b.isWritableProperty("createdBy"))b.setPropertyValue("createdBy",ActorContext.current().getUserId());if(b.isWritableProperty("assignedTo")&&b.getPropertyValue("assignedTo")==null)b.setPropertyValue("assignedTo",ActorContext.current().getUserId());if(b.isWritableProperty("performedBy"))b.setPropertyValue("performedBy",ActorContext.current().getUserId());if(typedActivity)b.setPropertyValue("type",enumValue(propertyType(b,"type"),activityType()));em.persist(entity);em.flush();return entity;}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}}
 public T update(long id,Map<String,Object> values){T entity=find(id);writable(entity);apply(entity,values);em.flush();return entity;}
 public void delete(long id){T entity=find(id);permission("DELETE");writable(entity);BeanWrapperImpl b=bean(entity);if(b.isWritableProperty("deleted"))b.setPropertyValue("deleted",true);else if(b.isWritableProperty("isDeleted"))b.setPropertyValue("isDeleted",true);else throw ApiException.invalid("This record cannot be removed.");if(b.isWritableProperty("deletedAt"))b.setPropertyValue("deletedAt",LocalDateTime.now(ZoneOffset.UTC));em.flush();}
 public void apply(T entity,Map<String,Object> values){
 ActorContext.requireCompany((String)values.get("companyId"));BeanWrapperImpl b=bean(entity);Set<String> allowed=definition.fieldKeys();
 if(values.containsKey("assignedTo")&&values.get("assignedTo")!=null&&!String.valueOf(ActorContext.current().getUserId()).equals(String.valueOf(values.get("assignedTo")))&&!ActorContext.current().isAdmin()&&!Objects.equals(convert(Long.class,values.get("assignedTo")),get(entity,"assignedTo")))throw ApiException.forbidden();
 for(Map.Entry<String,Object> e:values.entrySet()){
 String key=e.getKey();if(!allowed.contains(key)||!b.isWritableProperty(key))continue;
 Object value=convert(propertyType(b,key),e.getValue());RecordAccessRules.requireFieldWrite(definition.getKey(),key,get(entity,key),value);
 if(value instanceof String&&((String)value).length()>16000)throw ApiException.invalid(key+" is too long.");
 if(value instanceof Number&&new BigDecimal(value.toString()).signum()<0)throw ApiException.invalid(key+" cannot be negative.");
 if((key.equals("probability")||key.equals("score"))&&value instanceof Number&&((Number)value).doubleValue()>100)throw ApiException.invalid(key+" must be between 0 and 100.");
 if(key.equals("status")&&definition.getKey().equals("leads")&&"CONVERTED".equals(String.valueOf(value)))throw ApiException.invalid("Use the lead conversion action to convert a lead.");
 b.setPropertyValue(key,value);
 }
 for(Map<String,Object> f:definition.getFields())if(Boolean.TRUE.equals(f.get("required"))&&b.isReadableProperty(f.get("key").toString())){Object v=b.getPropertyValue(f.get("key").toString());if(v==null||(v instanceof String&&((String)v).trim().isEmpty()))throw ApiException.invalid(f.get("label")+" is required.");}
 Object end=b.isReadableProperty("endTime")?b.getPropertyValue("endTime"):null;Object start=b.isReadableProperty("startTime")?b.getPropertyValue("startTime"):null;if(end instanceof LocalDateTime&&start instanceof LocalDateTime&&((LocalDateTime)end).isBefore((LocalDateTime)start))throw ApiException.invalid("End must be after start.");
 }
 private static Class<?> propertyType(BeanWrapperImpl b,String key){Class<?> type=b.getPropertyType(key);if(type==null)throw ApiException.invalid("Unsupported field.");return type;}
 public static BigDecimal decimal(String text){if(text.length()>128)throw ApiException.invalid("Numeric value is too long.");try{BigDecimal number=new BigDecimal(text);if(number.precision()>28||number.scale()>8||(long)number.precision()-number.scale()>20)throw ApiException.invalid("Numeric value is outside the supported decimal range.");return number;}catch(NumberFormatException e){throw ApiException.invalid("Numeric value is invalid.");}}
 public static Object convert(Class<?> type,Object value){if(value==null||value instanceof String&&((String)value).trim().isEmpty())return type.isPrimitive()?false:null;if(type.isInstance(value))return value;String text=value.toString();try{if(type==String.class)return text;if(type==Long.class||type==long.class)return Long.valueOf(text);if(type==Integer.class||type==int.class)return decimal(text).intValueExact();if(type==Double.class||type==double.class)return decimal(text).doubleValue();if(type==BigDecimal.class)return decimal(text);if(type==Boolean.class||type==boolean.class)return Boolean.valueOf(text);if(type==LocalDate.class)return LocalDate.parse(text);if(type==LocalDateTime.class){try{return OffsetDateTime.parse(text).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();}catch(java.time.format.DateTimeParseException ignored){return LocalDateTime.parse(text);}}if(type.isEnum()){for(Object e:type.getEnumConstants())if(e.toString().equalsIgnoreCase(text))return e;}}catch(RuntimeException e){throw ApiException.invalid("Invalid "+type.getSimpleName()+" value.");}throw ApiException.invalid("Unsupported field value.");}
}
