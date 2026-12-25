package com.crm.platform.service;

import com.crm.common.api.ApiException;
import com.crm.common.api.JsonPayload;
import com.crm.common.records.*;
import com.crm.common.security.ActorContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/** Typed, caller-authorized source filters; never an expression interpreter. */
@Component
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed metadata, JSON and lazy source collaborators are retained intentionally.")
public class SegmentDefinitionValidator {
 private final ModuleResolver modules;
 private final ObjectMapper json;
 private final ObjectProvider<DeveloperRecordClient> source;
 public SegmentDefinitionValidator(ModuleResolver modules,ObjectMapper json,ObjectProvider<DeveloperRecordClient> source){this.modules=modules;this.json=json;this.source=source;}

 public Map<String,Object> validate(Map<String,Object> completeData){
  Map<String,Object> out=new LinkedHashMap<>(completeData);
  String module=Objects.toString(out.get("module"),"");
  if(!Arrays.asList("leads","contacts","accounts","deals").contains(module))throw ApiException.invalid("Choose a supported segment source.");
  ModuleDefinition definition=modules.get(module);ActorContext.requirePermission(definition.getReadPermission());
  Map<String,Object> filter=object(out.get("criteria"));
  Map<String,Object> normalized=condition(definition,filter,0,new int[]{0});
  source.getObject().validateDefinition(map("module",module,"fields",Collections.singletonList("id"),"filter",normalized));
  out.put("criteria",normalized);return out;
 }

 /** Used at generic record response boundaries after row authorization. */
 public Map<String,Object> project(Map<String,Object> view){
  Map<String,Object> out=new LinkedHashMap<>(view);
  if(!ActorContext.current().isAdmin())try{validate(view);String module=view.get("module").toString();if(!Objects.equals(Objects.toString(view.get("assignedTo"),""),Long.toString(ActorContext.current().getUserId()))&&!"ORG".equals(ActorContext.current().getAccess().readMode(module)))throw ApiException.forbidden();}catch(ApiException restricted){out.remove("criteria");out.put("configurationRestricted",true);}
  out.put("runtimeStatus","IMPLEMENTED");return out;
 }

 public Map<String,Object> condition(ModuleDefinition definition,Map<String,Object> node,int depth,int[] count){
  if(depth>8||++count[0]>100)throw ApiException.invalid("Segment conditions exceed the supported complexity.");
  String operator=Objects.toString(node.get("operator"),"");
  if(Arrays.asList("AND","OR").contains(operator)){
   keys(node,"operator","conditions");Object raw=node.get("conditions");
   if(!(raw instanceof List)||((List<?>)raw).isEmpty()||((List<?>)raw).size()>50)throw ApiException.invalid("Condition groups require 1 to 50 conditions.");
   List<Map<String,Object>> children=new ArrayList<>();for(Object child:(List<?>)raw)children.add(condition(definition,object(child),depth+1,count));
   return map("operator",operator,"conditions",children);
  }
  keys(node,"field","operator","value");String key=Objects.toString(node.get("field"),"");
  Map<String,Object> field=definition.getFields().stream().filter(f->key.equals(f.get("key"))).findFirst().orElseThrow(()->ApiException.invalid("Unknown segment field."));
  if(!ActorContext.current().canReadField(definition.getKey(),key))throw ApiException.forbidden();
  String type=field.get("type").toString();if(Arrays.asList("json","lineItems").contains(type))throw ApiException.invalid("Structured fields cannot be segment conditions.");
  if(!Arrays.asList("EQ","NE","CONTAINS","GT","GTE","LT","LTE","IS_EMPTY","IS_NOT_EMPTY").contains(operator))throw ApiException.invalid("Unsupported segment comparison.");
  Map<String,Object> result=map("field",key,"operator",operator);
  if(operator.startsWith("IS_")){if(node.get("value")!=null)throw ApiException.invalid("Empty comparisons do not accept a value.");return result;}
  Object value=node.get("value");if(value==null||value instanceof Map||value instanceof List)throw ApiException.invalid("A scalar condition value is required.");
  try{
   if(Arrays.asList("number","currency","user","account","contact","pipeline").contains(type)){
    if(operator.equals("CONTAINS"))throw ApiException.invalid("Contains requires a text field.");value=JpaRecords.decimal(value.toString());
   }else if(type.equals("date")){if(operator.equals("CONTAINS"))throw ApiException.invalid("Contains requires a text field.");value=LocalDate.parse(value.toString()).toString();}
   else if(type.equals("datetime")){if(operator.equals("CONTAINS"))throw ApiException.invalid("Contains requires a text field.");value=JpaRecords.convert(java.time.LocalDateTime.class,value).toString();}
   else if(type.equals("boolean")){if(!(value instanceof Boolean)||!Arrays.asList("EQ","NE").contains(operator))throw ApiException.invalid("Boolean comparisons require true or false and EQ or NE.");}
   else{if(!(value instanceof String)||value.toString().length()>4000)throw ApiException.invalid("Text comparisons require a bounded string.");if(type.equals("select")&&field.get("options") instanceof List&&!((List<?>)field.get("options")).contains(value))throw ApiException.invalid("Unknown selected condition value.");}
  }catch(ApiException e){throw e;}catch(RuntimeException e){throw ApiException.invalid("The condition value does not match its field type.");}
  result.put("value",value);return result;
 }

 @SuppressWarnings("unchecked") private Map<String,Object> object(Object raw){
  if(raw instanceof String){byte[] bytes=raw.toString().getBytes(StandardCharsets.UTF_8);JsonPayload.validate(bytes,16000,20);try{raw=json.readValue(bytes,Object.class);}catch(java.io.IOException e){throw ApiException.invalid("Conditions must contain valid JSON.");}}
  if(!(raw instanceof Map))throw ApiException.invalid("Conditions must be a typed condition object.");
  return new LinkedHashMap<>((Map<String,Object>)raw);
 }
 private void keys(Map<String,Object> map,String... allowed){for(String key:map.keySet())if(!Arrays.asList(allowed).contains(key))throw ApiException.invalid("Unknown condition property.");}
 private static Map<String,Object> map(Object... values){Map<String,Object> out=new LinkedHashMap<>();for(int i=0;i<values.length;i+=2)out.put(values[i].toString(),values[i+1]);return out;}
}
