package com.crm.common.security;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.regex.*;
import org.springframework.core.MethodParameter;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.AbstractJackson2HttpMessageConverter;
import org.springframework.http.server.*;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/** Masks record fields after service DTO construction, before JSON serialization. */
@ControllerAdvice
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The shared Spring serializer is retained intentionally.")
public class FieldVisibilityAdvice implements ResponseBodyAdvice<Object> {
    private static final Pattern CORE=Pattern.compile("^/api/(?:v1/)?(leads|contacts|customers|accounts|deals|activities|tasks|meetings|calls|campaigns|tickets)(?:/[0-9]+)?/?$");
    private static final Pattern STORED=Pattern.compile("^/api/v1/platform/records/([a-z][a-z0-9-]*)(?:/[0-9]+)?/?$");
    private final ObjectMapper mapper;
    public FieldVisibilityAdvice(ObjectMapper mapper){this.mapper=mapper;}
    @Override public boolean supports(MethodParameter parameter,Class<? extends HttpMessageConverter<?>> converter){return AbstractJackson2HttpMessageConverter.class.isAssignableFrom(converter);}
    @Override public Object beforeBodyWrite(Object body,MethodParameter parameter,MediaType contentType,Class<? extends HttpMessageConverter<?>> converter,ServerHttpRequest request,ServerHttpResponse response){
        Actor actor=ActorContext.optional();if(actor==null||actor.isAdmin()||body==null)return body;
        String path=request.getURI().getPath();Matcher match=CORE.matcher(path);if(!match.matches()){match=STORED.matcher(path);if(!match.matches())return body;}
        String module=match.group(1);if(module.equals("customers"))module="contacts";if(module.equals("tickets"))module="cases";
        boolean restricted=actor.getAccess().hasHiddenFields(module);if(module.equals("activities"))for(String kind:Arrays.asList("tasks","meetings","calls"))restricted|=actor.getAccess().hasHiddenFields(kind);
        if(!restricted)return body;
        Object data=mapper.convertValue(body,new TypeReference<Object>(){});mask(data,module,actor);return data;
    }
    @SuppressWarnings("unchecked")
    private void mask(Object value,String module,Actor actor){
        if(value instanceof List){for(Object row:(List<?>)value)mask(row,module,actor);return;}
        if(!(value instanceof Map))return;
        Map<String,Object> row=(Map<String,Object>)value;
        if(module.equals("activities")){String type=String.valueOf(row.get("type"));if(type.equals("TASK"))module="tasks";else if(type.equals("MEETING"))module="meetings";else if(type.equals("CALL"))module="calls";}
        if(row.containsKey("code")&&row.containsKey("message"))return;
        if(row.containsKey("content")&&row.get("content") instanceof List){mask(row.get("content"),module,actor);return;}
        for(String key:new ArrayList<>(row.keySet()))if(!Arrays.asList("id","companyId","version").contains(key)&&!actor.canReadField(module,key))row.remove(key);
    }
}
