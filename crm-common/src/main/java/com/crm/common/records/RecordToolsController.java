package com.crm.common.records;

import com.crm.common.api.ApiException;
import com.crm.common.events.DomainEvents;
import com.crm.common.security.*;
import java.util.*;
import javax.persistence.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Local record capabilities and explicit shares; no caller-supplied table names. */
@RestController
@RequestMapping({"/api/v1/{module}/{id}","/api/v1/platform/records/{module}/{id}"})
@Transactional
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The Spring-managed database, reference client and event publisher are retained intentionally.")
public class RecordToolsController {
    @PersistenceContext private EntityManager em;
    private final JdbcTemplate jdbc;
    private final ReferenceClient references;
    private final DomainEvents events;
    private final String application;private final ModuleResolver modules;

    public RecordToolsController(JdbcTemplate jdbc,ReferenceClient references,DomainEvents events,ModuleResolver modules,String application){this.modules=modules;this.jdbc=jdbc;this.references=references;this.events=events;this.application=application;}

    @GetMapping("/access")
    public Map<String,Boolean> access(@PathVariable String module,@PathVariable long id){
        String key=canonical(module);Map<String,Object> row=requireRecord(key,id);if(row.get("_policy_module")!=null)key=row.get("_policy_module").toString();
        boolean write=ActorContext.current().can("WRITE_"+definition(key).getPermission());
        if(write)try{RecordAccessRules.requireWrite(em,key,id,owner(row));}catch(ApiException denied){if(denied.getStatus()!=403)throw denied;write=false;}
        Map<String,Boolean> result=new LinkedHashMap<>();result.put("canWrite",write);result.put("canDelete",write&&ActorContext.current().can("DELETE_"+definition(key).getPermission()));return result;
    }

    @GetMapping("/shares")
    public List<Map<String,Object>> shares(@PathVariable String module,@PathVariable long id){
        ActorContext.requireAdmin();String key=canonical(module);requireRecord(key,id);
        return jdbc.query("SELECT user_id,access_level,created_by,created_at FROM crm_record_shares WHERE company_id=? AND module_key=? AND record_id=? ORDER BY user_id",(rs,index)->{
            Map<String,Object> share=new LinkedHashMap<>();share.put("userId",rs.getLong("user_id"));share.put("access",rs.getString("access_level"));share.put("createdBy",rs.getLong("created_by"));share.put("createdAt",rs.getTimestamp("created_at").toLocalDateTime());return share;
        },ActorContext.current().getCompanyId(),key,id);
    }

    @PostMapping("/shares")
    public Map<String,Object> share(@PathVariable String module,@PathVariable long id,@RequestBody Map<String,Object> body){
        ActorContext.requireAdmin();String key=canonical(module);requireRecord(key,id);long user=ReferenceClient.id(body.get("userId"));references.user(user);
        String level=String.valueOf(body.get("access"));if(!Arrays.asList("READ","WRITE").contains(level))throw ApiException.invalid("Access must be READ or WRITE.");
        String company=ActorContext.current().getCompanyId();
        int changed=jdbc.update("UPDATE crm_record_shares SET access_level=?,created_by=?,created_at=CURRENT_TIMESTAMP WHERE company_id=? AND module_key=? AND record_id=? AND user_id=?",level,ActorContext.current().getUserId(),company,key,id,user);
        if(changed==0)jdbc.update("INSERT INTO crm_record_shares(company_id,module_key,record_id,user_id,access_level,created_by,created_at) VALUES(?,?,?,?,?,?,CURRENT_TIMESTAMP)",company,key,id,user,level,ActorContext.current().getUserId());
        events.publish(key,id,"SHARED",Collections.singletonMap("userId",user));Map<String,Object> result=new LinkedHashMap<>();result.put("userId",user);result.put("access",level);return result;
    }

    @DeleteMapping("/shares/{userId}")
    public void unshare(@PathVariable String module,@PathVariable long id,@PathVariable long userId){
        ActorContext.requireAdmin();String key=canonical(module);requireRecord(key,id);jdbc.update("DELETE FROM crm_record_shares WHERE company_id=? AND module_key=? AND record_id=? AND user_id=?",ActorContext.current().getCompanyId(),key,id,userId);events.publish(key,id,"UNSHARED",Collections.singletonMap("userId",userId));
    }

    private String canonical(String module){return module.equals("customers")?"contacts":module.equals("tickets")?"cases":module;}
    private ModuleDefinition definition(String module){return modules.get(module.equals("activities")?"tasks":module);}
    private Map<String,Object> requireRecord(String module,long id){
        ActorContext.requirePermission("READ_"+definition(module).getPermission());String table=null;
        if(application.equals("customer-service")){
            Map<String,String> tables=new HashMap<>();tables.put("leads","leads");tables.put("contacts","customers");tables.put("accounts","accounts");for(String key:Arrays.asList("activities","tasks","meetings","calls"))tables.put(key,"activities");table=tables.get(module);
        }else if(application.equals("sales-service")&&module.equals("deals"))table="deals";
        else if(application.equals("marketing-service")&&module.equals("campaigns"))table="campaigns";
        else if(application.equals("support-service")&&module.equals("cases"))table="tickets";
        else if(application.equals("inventory-service")&&ModuleCatalog.isInventory(module)||application.equals("platform-service")&&!ModuleCatalog.isInventory(module)&&definition(module).getApiPath().startsWith("/api/v1/platform/records/"))table="crm_records";
        if(table==null)throw ApiException.notFound();
        List<Map<String,Object>> rows=jdbc.queryForList("SELECT * FROM "+table+" WHERE id=? AND company_id=?",id,ActorContext.current().getCompanyId());
        if(rows.isEmpty())throw ApiException.notFound();Map<String,Object> row=rows.get(0);Object deleted=row.get("is_deleted");
        if(Boolean.TRUE.equals(deleted)||deleted instanceof Number&&((Number)deleted).intValue()!=0)throw ApiException.notFound();
        if(table.equals("crm_records")&&!module.equals(row.get("module_key")))throw ApiException.notFound();
        if(Arrays.asList("tasks","meetings","calls").contains(module)){String type=module.equals("tasks")?"TASK":module.equals("meetings")?"MEETING":"CALL";if(!type.equals(row.get("type")))throw ApiException.notFound();}
        String effective=module;if(module.equals("activities")){String type=String.valueOf(row.get("type"));effective=type.equals("TASK")?"tasks":type.equals("MEETING")?"meetings":"calls";}RecordAccessRules.requireRead(em,effective,id,owner(row));row.put("_policy_module",effective);return row;
    }
    private Object owner(Map<String,Object> row){Object owner=row.get("assigned_to");if(owner==null)owner=row.get("created_by");if(owner==null)owner=row.get("performed_by");return owner;}
}
