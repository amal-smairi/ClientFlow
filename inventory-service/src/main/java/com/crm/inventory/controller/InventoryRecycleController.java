package com.crm.inventory.controller;
import com.crm.common.records.*;import com.crm.common.records.store.*;import com.crm.common.security.*;import com.crm.common.api.*;import com.crm.common.events.DomainEvents;
import javax.persistence.*;import org.springframework.transaction.annotation.Transactional;import org.springframework.web.bind.annotation.*;import java.util.*;
@RestController @RequestMapping("/api/v1/inventory/recycle-bin") @Transactional
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The Spring-managed inventory service is retained intentionally.")
public class InventoryRecycleController {
 @PersistenceContext private EntityManager em;private final com.crm.inventory.service.InventoryService inventory;
 public InventoryRecycleController(com.crm.inventory.service.InventoryService inventory){this.inventory=inventory;}
 @GetMapping public List<Map<String,Object>> list(){ActorContext.requireAdmin();List<StoredRecord> records=em.createQuery("select r from StoredRecord r where r.companyId=:company and r.deleted=true order by r.deletedAt desc",StoredRecord.class).setParameter("company",ActorContext.current().getCompanyId()).setMaxResults(1000).getResultList();List<Map<String,Object>> out=new ArrayList<>();for(StoredRecord r:records){Map<String,Object> m=new LinkedHashMap<>();m.put("module",r.getModule());m.put("id",r.getId());m.put("name",r.getDisplayName());m.put("deletedAt",r.getDeletedAt());out.add(m);}return out;}
 @PostMapping("/{module}/{id}/restore") public Map<String,Object> restore(@PathVariable String module,@PathVariable long id){return inventory.restore(module,id);}
}
