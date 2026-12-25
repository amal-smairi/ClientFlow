package com.crm.platform.service;
import com.crm.common.api.ApiException;
import com.crm.common.records.ModuleCatalog;
import com.crm.common.security.ActorContext;
import java.time.*;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.*;

/** Merge source lifecycle history with platform tools without hiding source failures. */
@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed database and current-record access collaborators are retained intentionally.")
public class RecordTimeline {
 private final JdbcTemplate jdbc;private final RecordAccess access;private final RestTemplate http;private final String gateway;
 public RecordTimeline(JdbcTemplate jdbc,RecordAccess access,Environment env){this.jdbc=jdbc;this.access=access;gateway=env.getProperty("CRM_GATEWAY_URL","http://localhost:8080");SimpleClientHttpRequestFactory f=new SimpleClientHttpRequestFactory();f.setConnectTimeout(3000);f.setReadTimeout(5000);http=new RestTemplate(f);}
 public List<Map<String,Object>> read(String module,long id){access.require(module,id,false);List<Map<String,Object>> result=new ArrayList<>();
  List<Map<String,Object>> local=jdbc.query("SELECT id,actor_id,action,description,created_at FROM crm_audit_entries WHERE company_id=? AND module_key=? AND record_id=? ORDER BY created_at DESC,id DESC LIMIT 200",(r,n)->{Map<String,Object> row=new LinkedHashMap<>();row.put("id",r.getLong("id"));row.put("actorId",r.getLong("actor_id"));row.put("action",r.getString("action"));row.put("description",r.getString("description"));java.sql.Timestamp at=r.getTimestamp("created_at");row.put("createdAt",at==null?null:at.toLocalDateTime());return row;},ActorContext.current().getCompanyId(),module,id);
  for(Map<String,Object> row:local)result.add(normalize("platform",row));
  String path=null,source=null;
  if(Arrays.asList("leads","contacts","accounts","tasks","meetings","calls").contains(module)){path="/api/v1/"+module+"/"+id+"/timeline";source="customer";}
  else if(Arrays.asList("deals","campaigns","cases").contains(module)){path=ModuleCatalog.get(module).getApiPath()+"/"+id+"/timeline";source=module.equals("deals")?"sales":module.equals("campaigns")?"marketing":"support";}
  else if(ModuleCatalog.isInventory(module)){path=ModuleCatalog.get(module).getApiPath()+"/"+id+"/source-timeline";source="inventory";}
  if(path!=null){HttpHeaders headers=new HttpHeaders();headers.setBearerAuth(ActorContext.current().getBearerToken());try{Object body=http.exchange(gateway+path,HttpMethod.GET,new HttpEntity<>(headers),Object.class).getBody();if(!(body instanceof List))throw unavailable();for(Object raw:(List<?>)body){if(!(raw instanceof Map))throw unavailable();Map<String,Object> row=new LinkedHashMap<>();for(Map.Entry<?,?> entry:((Map<?,?>)raw).entrySet())row.put(entry.getKey().toString(),entry.getValue());result.add(normalize(source,row));}}catch(HttpStatusCodeException error){if(error.getRawStatusCode()==403||error.getRawStatusCode()==404)throw new ApiException(error.getRawStatusCode(),"TIMELINE_RESTRICTED","The source timeline is unavailable or restricted.");throw unavailable();}catch(RestClientException error){throw unavailable();}}
  result.sort(Comparator.<Map<String,Object>,Instant>comparing(row->instant(row.get("createdAt")),Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(row->row.get("id").toString()));
  return result.size()>200?new ArrayList<>(result.subList(0,200)):result;
 }
 private Map<String,Object> normalize(String source,Map<String,Object> row){if(row.get("id")==null)throw unavailable();Map<String,Object> out=new LinkedHashMap<>(row);out.put("sourceEventId",row.get("id"));out.put("source",source);out.put("id",source+":"+row.get("id"));Instant at=instant(row.get("createdAt"));out.put("createdAt",at==null?null:at.toString());return out;}
 private Instant instant(Object value){if(value==null)return null;try{if(value instanceof LocalDateTime)return ((LocalDateTime)value).toInstant(ZoneOffset.UTC);if(value instanceof Number)return Instant.ofEpochMilli(((Number)value).longValue());String text=value.toString();try{return Instant.parse(text);}catch(java.time.format.DateTimeParseException ignored){}try{return OffsetDateTime.parse(text).toInstant();}catch(java.time.format.DateTimeParseException ignored){}return LocalDateTime.parse(text).toInstant(ZoneOffset.UTC);}catch(RuntimeException e){throw new ApiException(422,"INVALID_TIMELINE_DATE","A source timeline contains an invalid timestamp.");}}
 private ApiException unavailable(){return new ApiException(503,"TIMELINE_UNAVAILABLE","The complete timeline is temporarily unavailable. Retry when its source service is ready.");}
}
