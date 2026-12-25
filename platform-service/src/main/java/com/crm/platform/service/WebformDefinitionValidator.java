package com.crm.platform.service;

import com.crm.common.api.*;
import com.crm.common.records.*;
import com.crm.common.security.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** A small public scalar form schema. Target records and ownership remain server-selected. */
@Component
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed metadata, JSON, database and lazy source collaborators are retained intentionally.")
public class WebformDefinitionValidator {
 private static final Set<String> TYPES=Collections.unmodifiableSet(new HashSet<>(Arrays.asList("text","textarea","email","tel","url","number","currency","boolean","date","datetime","select")));
 private static final Set<String> PRIVATE=Collections.unmodifiableSet(new HashSet<>(Arrays.asList("id","companyId","assignedTo","createdBy","createdAt","updatedAt","version","rowVersion","deleted","deletedAt","conversionKey","convertedAccountId","convertedCustomerId","convertedDealId")));
 private final ModuleResolver modules;private final ObjectMapper json;private final ObjectProvider<DeveloperRecordClient> source;private final JdbcTemplate jdbc;
 public WebformDefinitionValidator(ModuleResolver modules,ObjectMapper json,ObjectProvider<DeveloperRecordClient> source,JdbcTemplate jdbc){this.modules=modules;this.json=json;this.source=source;this.jdbc=jdbc;}

 public Map<String,Object> validate(Map<String,Object> completeData){
  Map<String,Object> out=new LinkedHashMap<>(completeData);ModuleDefinition target=target(Objects.toString(out.get("module"),""));
  ActorContext.requirePermission(target.getReadPermission());ActorContext.requirePermission(target.getWritePermission());
  source.getObject().validateDefinition(map("module",target.getKey(),"fields",Collections.singletonList("id")));
  Object raw=structured(out.get("fields"));if(raw instanceof List)raw=map("inputs",raw,"consentText","I agree that my information may be used to respond to this request.");
  Map<String,Object> config=object(raw);keys(config,"inputs","fixedValues","consentText","description","submitLabel","successMessage");
  Object selected=config.get("inputs");if(!(selected instanceof List)||((List<?>)selected).isEmpty()||((List<?>)selected).size()>30)throw ApiException.invalid("Choose 1 to 30 public form fields.");
  List<Map<String,Object>> inputs=new ArrayList<>();Set<String> used=new HashSet<>();
  for(Object item:(List<?>)selected){Map<String,Object> input=item instanceof String?map("key",item):object(item);keys(input,"key","label","required");String key=Objects.toString(input.get("key"),"");Map<String,Object> field=field(target,key);writable(target,key);
   if(PRIVATE.contains(key)||Arrays.asList("status","source","score").contains(key)||!TYPES.contains(field.get("type")))throw ApiException.invalid("This field cannot be collected by a public form.");
   if(!used.add(key))throw ApiException.invalid("Form fields must be unique.");if(input.containsKey("required")&&!(input.get("required") instanceof Boolean))throw ApiException.invalid("Required must be true or false.");
   inputs.add(map("key",key,"label",text(input.getOrDefault("label",field.get("label")),100,true),"required",Boolean.TRUE.equals(field.get("required"))||Boolean.TRUE.equals(input.get("required"))));
  }
  Map<String,Object> fixed=config.get("fixedValues")==null?new LinkedHashMap<>():object(config.get("fixedValues"));if(fixed.size()>20)throw ApiException.invalid("Choose at most 20 fixed form values.");
  fixed.putIfAbsent("status",target.getKey().equals("leads")?"NEW":target.getKey().equals("contacts")?"ACTIVE":"OPEN");
  if(!target.getKey().equals("cases"))fixed.putIfAbsent("source","WEBFORM");else fixed.putIfAbsent("priority","MEDIUM");
  Map<String,Object> cleanFixed=new LinkedHashMap<>();
  for(Map.Entry<String,Object> entry:fixed.entrySet()){String key=entry.getKey();Map<String,Object> field=field(target,key);writable(target,key);
   if(PRIVATE.contains(key)||!TYPES.contains(field.get("type"))||used.contains(key))throw ApiException.invalid("Fixed form values must be distinct writable scalar fields.");
   Object value=value(field,entry.getValue(),Boolean.TRUE.equals(field.get("required")));
   if(key.equals("status")&&!(target.getKey().equals("contacts")?Arrays.asList("ACTIVE","PROSPECT").contains(value):Objects.equals(value,target.getKey().equals("leads")?"NEW":"OPEN")))throw ApiException.invalid("A public form must create a new active record.");
   cleanFixed.put(key,value);
  }
  for(Map<String,Object> field:target.getFields())if(Boolean.TRUE.equals(field.get("required"))&&!used.contains(field.get("key").toString())&&!cleanFixed.containsKey(field.get("key")))throw ApiException.invalid("Include every required target field in the form or its fixed values.");
  Map<String,Object> normalized=map("inputs",inputs,"fixedValues",cleanFixed,"consentText",text(config.get("consentText"),1000,true),"description",text(config.get("description"),2000,false),"submitLabel",text(config.getOrDefault("submitLabel","Submit"),80,true),"successMessage",text(config.getOrDefault("successMessage","Thank you. Your request has been received."),1000,true));
  out.put("module",target.getKey().equals("cases")?"tickets":target.getKey());out.put("fields",normalized);out.remove("active");return out;
 }

 public ModuleDefinition target(String module){if(!Arrays.asList("leads","contacts","tickets","cases").contains(module))throw ApiException.invalid("Public forms support Leads, Contacts and Cases.");ModuleDefinition d=modules.get(module);if(!"IMPLEMENTED".equals(d.getStatus())||!Boolean.TRUE.equals(d.getCapabilities().get("create"))||!d.getApiPath().matches("/api/v1/(leads|contacts|tickets)"))throw ApiException.invalid("The selected source cannot accept public form submissions.");return d;}

 /** Revalidates current fields and permissions; creates a fresh immutable snapshot input. */
 public Map<String,Object> snapshot(Map<String,Object> row){Map<String,Object> valid=validate(row);return map("name",text(valid.get("name"),200,true),"module",valid.get("module"),"fields",valid.get("fields"));}

 public Map<String,Object> sourcePayload(Map<String,Object> snapshot,Map<String,Object> values){Map<String,Object> valid=validate(snapshot);Map<String,Object> config=object(valid.get("fields"));ModuleDefinition target=target(valid.get("module").toString());Map<String,Object> payload=new LinkedHashMap<>(object(config.get("fixedValues")));Set<String> accepted=new HashSet<>();
  for(Object raw:(List<?>)config.get("inputs")){Map<String,Object> input=object(raw);String key=input.get("key").toString();accepted.add(key);Object clean=value(field(target,key),values.get(key),Boolean.TRUE.equals(input.get("required")));if(clean!=null)payload.put(key,clean);}
  for(String key:values.keySet())if(!accepted.contains(key))throw ApiException.invalid("The submission contains a field that is not part of this form.");return payload;
 }

 public Map<String,Object> publicView(Map<String,Object> snapshot){Map<String,Object> valid=validate(snapshot);Map<String,Object> config=object(valid.get("fields"));ModuleDefinition target=target(valid.get("module").toString());List<Map<String,Object>> inputs=new ArrayList<>();
  for(Object raw:(List<?>)config.get("inputs")){Map<String,Object> input=object(raw);Map<String,Object> field=field(target,input.get("key").toString());Map<String,Object> descriptor=new LinkedHashMap<>(input);descriptor.put("type",field.get("type"));descriptor.put("maxLength",field.getOrDefault("maxLength",field.get("type").equals("textarea")?8000:2000));for(String key:Arrays.asList("options","min","max"))if(field.containsKey(key))descriptor.put(key,field.get(key));inputs.add(descriptor);}
  return map("name",valid.get("name"),"description",config.get("description"),"inputs",inputs,"consentText",config.get("consentText"),"submitLabel",config.get("submitLabel"),"successMessage",config.get("successMessage"));
 }

 public Map<String,Object> project(Map<String,Object> view){Map<String,Object> out=new LinkedHashMap<>(view);boolean permitted=true;if(!ActorContext.current().isAdmin())try{validate(view);String module=target(view.get("module").toString()).getKey();if(!Objects.equals(Objects.toString(view.get("assignedTo"),""),Long.toString(ActorContext.current().getUserId()))&&!"ORG".equals(ActorContext.current().getAccess().readMode(module)))throw ApiException.forbidden();}catch(ApiException restricted){out.remove("fields");out.put("configurationRestricted",true);permitted=false;}
  out.remove("active");out.put("runtimeStatus","IMPLEMENTED");out.put("enabled",false);out.put("publishedVersion",0);out.put("hasUnpublishedChanges",true);
  if(view.get("id") instanceof Number){List<Map<String,Object>> rows=jdbc.queryForList("SELECT public_token,enabled,published_version,snapshot_json FROM webform_publications WHERE company_id=? AND record_id=?",ActorContext.current().getCompanyId(),view.get("id"));if(!rows.isEmpty()){Map<String,Object> publication=rows.get(0);out.put("enabled",flag(publication.get("enabled")));out.put("publishedVersion",publication.get("published_version"));if(permitted)try{out.put("hasUnpublishedChanges",!snapshot(view).equals(object(structured(publication.get("snapshot_json")))));}catch(ApiException invalid){out.put("hasUnpublishedChanges",true);}if(ActorContext.current().isAdmin()){out.put("publicUrl","/forms/"+publication.get("public_token"));out.put("publicApiPath","/api/v1/public/forms/"+publication.get("public_token"));}}}return out;
 }

 private void writable(ModuleDefinition target,String key){Actor actor=ActorContext.current();if(!actor.canReadField(target.getKey(),key)||!actor.canWriteField(target.getKey(),key))throw ApiException.forbidden();}
 private Map<String,Object> field(ModuleDefinition target,String key){return target.getFields().stream().filter(f->key.equals(f.get("key"))).findFirst().orElseThrow(()->ApiException.invalid("Unknown form target field."));}
 private Object value(Map<String,Object> field,Object raw,boolean required){String label=field.get("label").toString(),type=field.get("type").toString();if(raw==null||raw instanceof String&&((String)raw).trim().isEmpty()){if(required)throw ApiException.invalid(label+" is required.");return null;}if(raw instanceof Map||raw instanceof List)throw ApiException.invalid("Form values must be scalar.");
  try{if(type.equals("number")||type.equals("currency")){BigDecimal number=JpaRecords.decimal(raw.toString());if(number.signum()<0||field.get("min")!=null&&number.compareTo(new BigDecimal(field.get("min").toString()))<0||field.get("max")!=null&&number.compareTo(new BigDecimal(field.get("max").toString()))>0)throw ApiException.invalid("A numeric form value is outside its supported range.");return number;}
   if(type.equals("boolean")){if(!(raw instanceof Boolean))throw ApiException.invalid("A checkbox value must be true or false.");return raw;}
   if(!(raw instanceof String))throw ApiException.invalid("A text form value must be a string.");String value=raw.toString().trim();int limit=field.get("maxLength") instanceof Number?Math.min(8000,((Number)field.get("maxLength")).intValue()):type.equals("textarea")?8000:2000;if(value.length()>limit)throw ApiException.invalid(label+" is too long.");
   if(type.equals("email")&&!value.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))throw ApiException.invalid("Enter a valid email address.");
   if(type.equals("url")&&!value.matches("https?://[^\\s]+"))throw ApiException.invalid("Enter an HTTP or HTTPS website.");
   if(type.equals("select")&&field.get("options") instanceof List&&!((List<?>)field.get("options")).contains(value))throw ApiException.invalid("Choose an available form option.");
   if(type.equals("date"))return LocalDate.parse(value).toString();if(type.equals("datetime"))return JpaRecords.convert(java.time.LocalDateTime.class,value).toString();return value;
  }catch(ApiException error){throw error;}catch(RuntimeException error){throw ApiException.invalid("A form value does not match its field type.");}
 }
 public Map<String,Object> decode(String encoded){return object(structured(encoded));}
 private Object structured(Object value){if(value instanceof String){byte[] bytes=value.toString().getBytes(StandardCharsets.UTF_8);JsonPayload.validate(bytes,32768,24);try{return json.readValue(bytes,Object.class);}catch(java.io.IOException e){throw ApiException.invalid("The form definition must contain valid JSON.");}}return value;}
 @SuppressWarnings("unchecked") private Map<String,Object> object(Object raw){if(!(raw instanceof Map))throw ApiException.invalid("The form definition must be an object.");return new LinkedHashMap<>((Map<String,Object>)raw);}
 private String text(Object raw,int max,boolean required){if(raw!=null&&!(raw instanceof String))throw ApiException.invalid("Form text must be a string.");String value=raw==null?"":raw.toString().trim();if(value.length()>max||required&&value.isEmpty())throw ApiException.invalid("Check the required form text and its length.");return value;}
 private void keys(Map<String,Object> value,String... allowed){for(String key:value.keySet())if(!Arrays.asList(allowed).contains(key))throw ApiException.invalid("Unknown form configuration property.");}
 private static boolean flag(Object raw){return Boolean.TRUE.equals(raw)||raw instanceof Number&&((Number)raw).intValue()!=0;}
 private static Map<String,Object> map(Object... values){Map<String,Object> out=new LinkedHashMap<>();for(int i=0;i<values.length;i+=2)out.put(values[i].toString(),values[i+1]);return out;}
}
