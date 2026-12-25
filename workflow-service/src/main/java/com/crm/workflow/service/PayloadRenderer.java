package com.crm.workflow.service;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.regex.*;
@Component
public class PayloadRenderer {
 private final ObjectMapper mapper;
 private static final Pattern PLACEHOLDER=Pattern.compile("\\{\\{([A-Za-z][A-Za-z0-9_.]{0,99})\\}\\}");
 public PayloadRenderer(ObjectMapper mapper){this.mapper=mapper.copy();}
 public Map<String,Object> render(String json,Map<String,Object> data){try{return mapper.convertValue(node(mapper.readTree(json),data),new TypeReference<Map<String,Object>>(){});}catch(java.io.IOException e){throw new IllegalArgumentException("Action parameters must be valid JSON.",e);}}
 private JsonNode node(JsonNode value,Map<String,Object> data){if(value==null||!value.isObject()&&!value.isArray()&&!value.isTextual())return value;if(value.isObject()){ObjectNode result=mapper.createObjectNode();value.fields().forEachRemaining(entry->result.set(entry.getKey(),node(entry.getValue(),data)));return result;}if(value.isArray()){ArrayNode result=mapper.createArrayNode();for(JsonNode item:value)result.add(node(item,data));return result;}String text=value.asText();Matcher exact=PLACEHOLDER.matcher(text);if(exact.matches())return mapper.valueToTree(required(data,exact.group(1)));Matcher matcher=PLACEHOLDER.matcher(text);StringBuffer result=new StringBuffer();while(matcher.find())matcher.appendReplacement(result,Matcher.quoteReplacement(required(data,matcher.group(1)).toString()));matcher.appendTail(result);return new TextNode(result.toString());}
 private Object required(Map<String,Object> data,String path){Object value=data;for(String part:path.split("\\.")){if(!(value instanceof Map))throw new IllegalArgumentException("Missing action template field: "+path);value=((Map<?,?>)value).get(part);}if(value==null)throw new IllegalArgumentException("Missing action template field: "+path);return value;}
}
