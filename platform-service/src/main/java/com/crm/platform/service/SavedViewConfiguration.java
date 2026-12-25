package com.crm.platform.service;

import com.crm.common.api.ApiException;
import com.crm.common.records.*;
import com.crm.common.security.*;
import java.time.LocalDate;
import java.util.*;

/** Validate persisted view controls before accepting a view as usable configuration. */
public final class SavedViewConfiguration {
 private SavedViewConfiguration(){}
 public static Map<String,Object> validate(ModuleDefinition module,Map<?,?> input){
  ActorContext.requirePermission(module.getReadPermission());
  Map<String,Object> safe=new LinkedHashMap<>();
  Set<String> allowed=new HashSet<>(Arrays.asList("search","sort","columns","compact","wrap","filter","filterValue","size"));
  for(Object key:input.keySet())if(!(key instanceof String)||!allowed.contains(key))throw ApiException.invalid("Unknown saved view control.");
  for(String flag:Arrays.asList("compact","wrap"))if(input.containsKey(flag)){if(!(input.get(flag) instanceof Boolean))throw ApiException.invalid("View display options must be booleans.");safe.put(flag,input.get(flag));}
  if(input.containsKey("search")){if(!(input.get("search") instanceof String)||input.get("search").toString().length()>1000)throw ApiException.invalid("View search must be text of at most 1000 characters.");safe.put("search",input.get("search"));}
  if(input.containsKey("size")){try{int size=JpaRecords.decimal(input.get("size").toString()).intValueExact();if(size<1||size>100)throw new ArithmeticException();safe.put("size",size);}catch(RuntimeException e){throw ApiException.invalid("View page size must be between 1 and 100.");}}
  Set<String> fields=module.fieldKeys();fields.addAll(Arrays.asList("id","createdAt","updatedAt","assignedTo"));
  if(input.containsKey("columns")){Object columns=input.get("columns");if(!(columns instanceof List)||((List<?>)columns).isEmpty()||((List<?>)columns).size()>100)throw ApiException.invalid("Choose 1 to 100 view columns.");List<String> result=new ArrayList<>();for(Object raw:(List<?>)columns){if(!(raw instanceof String)||!fields.contains(raw)||result.contains(raw))throw ApiException.invalid("View columns must be unique known fields.");readable(module,raw.toString());result.add(raw.toString());}safe.put("columns",result);}
  if(input.containsKey("sort")){if(!(input.get("sort") instanceof String))throw ApiException.invalid("View sort must name a field and direction.");String[] sort=input.get("sort").toString().split(",",-1);if(sort.length!=2||!fields.contains(sort[0])||!Arrays.asList("asc","desc").contains(sort[1]))throw ApiException.invalid("View sort must name a field and asc or desc.");readable(module,sort[0]);Map<String,Object> definition=field(module,sort[0],false);if(definition!=null&&structured(definition))throw ApiException.invalid("Structured fields cannot be sorted.");safe.put("sort",input.get("sort"));}
  if(input.get("filter")!=null){condition(module,input.get("filter"),0,new int[]{0});safe.put("filter",input.get("filter"));}
  // Adapter for the existing shared status control. Keep it round-trippable and
  // also persist its canonical typed condition rather than silently dropping it.
  if(input.containsKey("filterValue")){Object raw=input.get("filterValue");if(!(raw instanceof String))throw ApiException.invalid("View status must be a string.");String value=raw.toString();safe.put("filterValue",value);if(!value.isEmpty()){Map<String,Object> status=null;for(Map<String,Object> f:module.getFields())if(Arrays.asList("status","stage").contains(f.get("key"))&&f.get("options") instanceof List){status=f;break;}if(status==null||!((List<?>)status.get("options")).contains(value))throw ApiException.invalid("Choose a known module status.");Map<String,Object> node=new LinkedHashMap<>();node.put("field",status.get("key"));node.put("operator","EQ");node.put("value",value);condition(module,node,0,new int[]{0});if(safe.containsKey("filter")&&!safe.get("filter").equals(node))throw ApiException.invalid("Status and typed filter must describe the same selection.");safe.put("filter",node);}}
  return safe;
 }
 private static void condition(ModuleDefinition module,Object raw,int depth,int[] count){
  if(!(raw instanceof Map)||depth>8||++count[0]>100)throw ApiException.invalid("Invalid or oversized view filter.");Map<?,?> node=(Map<?,?>)raw;String op=Objects.toString(node.get("operator"),"");
  if(Arrays.asList("AND","OR").contains(op)){Object children=node.get("conditions");if(!(children instanceof List)||((List<?>)children).isEmpty())throw ApiException.invalid("View filter groups require conditions.");for(Object child:(List<?>)children)condition(module,child,depth+1,count);return;}
  String key=Objects.toString(node.get("field"),"");Map<String,Object> f=field(module,key,true);readable(module,key);if(structured(f))throw ApiException.invalid("Structured fields cannot be filtered.");if(Arrays.asList("IS_EMPTY","IS_NOT_EMPTY").contains(op))return;
  if(!Arrays.asList("EQ","NE","CONTAINS","GT","GTE","LT","LTE").contains(op))throw ApiException.invalid("Unsupported view filter operator.");Object value=node.get("value");if(value==null||value instanceof Map||value instanceof List)throw ApiException.invalid("View filter values must be scalar.");String type=f.get("type").toString();boolean numeric=Arrays.asList("number","currency","user","account","contact","pipeline").contains(type),date=Arrays.asList("date","datetime").contains(type);
  if(op.equals("CONTAINS")&&(numeric||date||type.equals("boolean")))throw ApiException.invalid("Contains requires a text field.");
  try{if(numeric)JpaRecords.decimal(value.toString());else if(type.equals("date"))LocalDate.parse(value.toString());else if(type.equals("datetime"))JpaRecords.convert(java.time.LocalDateTime.class,value);else if(type.equals("boolean")&&!Arrays.asList("true","false").contains(value.toString()))throw new IllegalArgumentException();else if(type.equals("select")&&f.get("options") instanceof List&&!((List<?>)f.get("options")).contains(value.toString()))throw new IllegalArgumentException();}catch(RuntimeException e){throw ApiException.invalid("View filter value does not match its field type.");}
 }
 private static Map<String,Object> field(ModuleDefinition module,String key,boolean required){for(Map<String,Object> f:module.getFields())if(key.equals(f.get("key")))return f;if(required)throw ApiException.invalid("Unknown view filter field.");return null;}
 private static boolean structured(Map<String,Object> field){return Arrays.asList("json","lineItems").contains(field.get("type"));}
 private static void readable(ModuleDefinition module,String field){if(!ActorContext.current().canReadField(module.getKey(),field))throw ApiException.forbidden();}
}
