package com.crm.common.events;
import com.crm.common.security.*;import com.fasterxml.jackson.databind.ObjectMapper;import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;import java.util.*;
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring/JPA manages the shared collaborators; retaining their references is intentional.")
public class DomainEvents {
 private final JdbcTemplate jdbc;private final ObjectMapper mapper;
 public DomainEvents(JdbcTemplate jdbc,ObjectMapper mapper){this.jdbc=jdbc;this.mapper=mapper;}
 public void publish(String module,Long id,String action,Map<String,Object> data){
 if(!TransactionSynchronizationManager.isActualTransactionActive())throw new IllegalStateException("Domain events require the record transaction.");
 Actor actor=ActorContext.current();String eventId=UUID.randomUUID().toString();String encoded;try{encoded=mapper.writeValueAsString(data==null?Collections.emptyMap():data);}catch(com.fasterxml.jackson.core.JsonProcessingException e){throw new IllegalArgumentException("Event could not be encoded",e);}
 String entity=module.toUpperCase(Locale.ROOT).replace('-','_');Map<String,String> names=new HashMap<>();names.put("LEADS","LEAD");names.put("CONTACTS","CONTACT");names.put("CUSTOMERS","CUSTOMER");names.put("ACCOUNTS","ACCOUNT");names.put("DEALS","DEAL");names.put("TASKS","TASK");names.put("MEETINGS","MEETING");names.put("CALLS","CALL");entity=names.getOrDefault(entity,entity.endsWith("S")?entity.substring(0,entity.length()-1):entity);
 jdbc.update("INSERT INTO crm_outbox (id,company_id,entity_type,entity_id,trigger_event,data_json,status,attempts,available_at,created_at) VALUES (?,?,?,?,?,?,'PENDING',0,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",eventId,actor.getCompanyId(),entity,id,action,encoded);
 jdbc.update("INSERT INTO crm_audit_entries (company_id,module_key,record_id,actor_id,action,description,created_at) VALUES (?,?,?,?,?,?,CURRENT_TIMESTAMP)",actor.getCompanyId(),module,id,actor.getUserId(),action,action.toLowerCase(Locale.ROOT).replace('_',' ')+" "+module);
 }
 public void record(String module,Long id,String action,Map<String,Object> data){publish(module,id,action,data);}
}
