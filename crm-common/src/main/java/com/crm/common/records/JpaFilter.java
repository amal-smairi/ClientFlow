package com.crm.common.records;
import com.crm.common.api.ApiException;import com.fasterxml.jackson.databind.*;import javax.persistence.criteria.*;import java.util.*;import java.util.concurrent.atomic.AtomicInteger;
public final class JpaFilter {
 private JpaFilter(){}
 public static Predicate parse(CriteriaBuilder cb,Root<?> root,Set<String> fields,String json){
 if(json.length()>16000)throw ApiException.invalid("Filter is too large.");
 try{return node(cb,root,fields,new ObjectMapper().readTree(json),0,new AtomicInteger());}catch(java.io.IOException e){throw ApiException.invalid("Filter must be valid JSON.");}
 }
 @SuppressWarnings({"rawtypes","unchecked"}) private static Predicate node(CriteriaBuilder cb,Root<?> root,Set<String> fields,JsonNode n,int depth,AtomicInteger count){
 if(n==null||!n.isObject()||depth>8||count.incrementAndGet()>100)throw ApiException.invalid("Invalid or overly complex filter.");
 String op=n.path("operator").asText(n.path("logic").asText("")).toUpperCase(Locale.ROOT);
 if(op.equals("AND")||op.equals("OR")){JsonNode children=n.get("conditions");if(children==null||!children.isArray()||children.size()==0)throw ApiException.invalid("A condition group must have conditions.");List<Predicate> ps=new ArrayList<>();for(JsonNode child:children)ps.add(node(cb,root,fields,child,depth+1,count));return op.equals("AND")?cb.and(ps.toArray(new Predicate[0])):cb.or(ps.toArray(new Predicate[0]));}
 String field=n.path("field").asText();if(!fields.contains(field)&&!Arrays.asList("id","createdAt","updatedAt").contains(field))throw ApiException.invalid("Unsupported filter field.");Path path;try{path=root.get(field);}catch(IllegalArgumentException e){throw ApiException.invalid("Unsupported filter field.");}
 if(op.equals("IS_EMPTY")||op.equals("EMPTY"))return path.getJavaType()==String.class?cb.or(cb.isNull(path),cb.equal(path,"")):cb.isNull(path);
 if(op.equals("IS_NOT_EMPTY")||op.equals("NOT_EMPTY"))return path.getJavaType()==String.class?cb.and(cb.isNotNull(path),cb.notEqual(path,"")):cb.isNotNull(path);
 JsonNode v=n.get("value");if(v==null||v.isNull()||v.isContainerNode())throw ApiException.invalid("A scalar filter value is required.");Object value=JpaRecords.convert(path.getJavaType(),v.asText());
 switch(op){
 case "EQ":case "EQUALS":return cb.equal(path,value);
 case "NE":case "NOT_EQUALS":return cb.notEqual(path,value);
 case "CONTAINS":case "STARTS_WITH":case "ENDS_WITH":
 if(path.getJavaType()!=String.class)throw ApiException.invalid("Text matching requires a text field.");
 String text=v.asText().toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_");
 return cb.like(cb.lower(path),(op.equals("STARTS_WITH")?"":"%")+text+(op.equals("ENDS_WITH")?"":"%"),'\\');
 case "GT":case "GREATER_THAN":return cb.greaterThan(path,(Comparable)value);
 case "GTE":case "GREATER_OR_EQUAL":return cb.greaterThanOrEqualTo(path,(Comparable)value);
 case "LT":case "LESS_THAN":return cb.lessThan(path,(Comparable)value);
 case "LTE":case "LESS_OR_EQUAL":return cb.lessThanOrEqualTo(path,(Comparable)value);
 default:throw ApiException.invalid("Unsupported filter operator.");}
 }
}
