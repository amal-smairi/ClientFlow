package com.crm.marketing.service;
import com.crm.common.api.*;
import com.crm.common.events.DomainEvents;
import com.crm.common.records.*;
import com.crm.common.security.*;
import com.crm.marketing.entity.Campaign;
import javax.persistence.EntityManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Injected JPA, event and JDBC collaborators have framework-managed lifetimes.")
public class CampaignService {
 private final EntityManager em;private final DomainEvents events;private final JdbcTemplate jdbc;
 public CampaignService(EntityManager em,DomainEvents events,JdbcTemplate jdbc){this.em=em;this.events=events;this.jdbc=jdbc;}
 private JpaRecords<Campaign> records(){return new JpaRecords<>(em,Campaign.class,ModuleCatalog.get("campaigns"));}
 @Transactional(readOnly=true) public PageResponse<Campaign> list(int page,int size,String search,String sort,String filter){return records().list(page,size,search,sort,filter);}
 @Transactional(readOnly=true) public Campaign get(long id){Campaign c=records().find(id);if(!ActorContext.current().getCompanyId().equals(c.getCompanyId()))throw ApiException.notFound();return c;}
 @Transactional public Campaign lock(long id){Campaign c=get(id);records().writable(c);em.lock(c,javax.persistence.LockModeType.PESSIMISTIC_WRITE);return c;}
 @Transactional public Campaign create(Map<String,Object> values){Campaign c=records().create(values);validate(c);em.flush();event(c,"CREATED");return c;}
 @Transactional public Campaign update(long id,Map<String,Object> values){Campaign c=get(id);records().writable(c);checkVersion(c,values);if(values.containsKey("status"))transition(c,values.get("status"));records().apply(c,values);validate(c);em.flush();event(c,"UPDATED");return c;}
 @Transactional public Campaign status(long id,String status){return update(id,Collections.singletonMap("status",status));}
 @Transactional public void delete(long id){Campaign c=get(id);records().delete(id);event(c,"DELETED");}
 @Transactional(readOnly=true) public List<Campaign> legacy(String companyId){ActorContext.requireCompany(companyId);ActorContext.requirePermission("READ_CAMPAIGNS");return em.createQuery("select c from Campaign c where c.companyId=:company and c.isDeleted=false order by c.createdAt desc",Campaign.class).setParameter("company",ActorContext.current().getCompanyId()).setMaxResults(5000).getResultList();}
 @Transactional(readOnly=true) public List<Campaign> recycle(){ActorContext.requireAdmin();return em.createQuery("select c from Campaign c where c.companyId=:company and c.isDeleted=true order by c.deletedAt desc",Campaign.class).setParameter("company",ActorContext.current().getCompanyId()).setMaxResults(1000).getResultList();}
 @Transactional public Campaign restore(long id){ActorContext.requireAdmin();Campaign c=em.find(Campaign.class,id);if(c==null||!ActorContext.current().getCompanyId().equals(c.getCompanyId())||!c.isDeleted())throw ApiException.notFound();c.setDeleted(false);c.setDeletedAt(null);event(c,"RESTORED");return c;}
 @Transactional(readOnly=true) public List<Map<String,Object>> timeline(long id){get(id);return jdbc.query("SELECT id,actor_id,action,description,created_at FROM crm_audit_entries WHERE company_id=? AND module_key='campaigns' AND record_id=? ORDER BY created_at DESC,id DESC LIMIT 200",(rs,index)->{Map<String,Object> row=new LinkedHashMap<>();row.put("id",rs.getLong("id"));row.put("actorId",rs.getLong("actor_id"));row.put("action",rs.getString("action"));row.put("description",rs.getString("description"));java.sql.Timestamp timestamp=rs.getTimestamp("created_at");row.put("createdAt",timestamp==null?null:timestamp.toLocalDateTime());return row;},ActorContext.current().getCompanyId(),id);}
 private void validate(Campaign c){if(c.getType()==null)throw ApiException.invalid("Campaign type is required.");if(c.getStatus()==null)throw ApiException.invalid("Campaign status is required.");if(c.getName().length()>200||c.getDescription()!=null&&c.getDescription().length()>500||c.getGoal()!=null&&c.getGoal().length()>255)throw ApiException.invalid("Campaign text exceeds its allowed length.");if(c.getBudget()!=null&&(!Double.isFinite(c.getBudget())||c.getBudget()<0))throw ApiException.invalid("Budget must be a finite non-negative number.");if(c.getStatus()==Campaign.CampaignStatus.SCHEDULED&&c.getStartDate()==null)throw ApiException.invalid("A scheduled campaign requires a start date.");if(c.getStartDate()!=null&&c.getEndDate()!=null&&c.getEndDate().isBefore(c.getStartDate()))throw ApiException.invalid("Campaign end must be after its start.");}
 private void checkVersion(Campaign c,Map<String,Object> body){if(body.containsKey("version")&&!String.valueOf(c.getVersion()).equals(String.valueOf(body.get("version"))))throw new ApiException(409,"CONFLICT","The campaign changed. Refresh before saving.");}
 private void transition(Campaign c,Object value){if(value==null)return;String next=value.toString().toUpperCase(Locale.ROOT);String current=c.getStatus().name();if(current.equals(next))return;Map<String,List<String>> allowed=new HashMap<>();allowed.put("DRAFT",Arrays.asList("SCHEDULED","ACTIVE","CANCELLED"));allowed.put("SCHEDULED",Arrays.asList("DRAFT","ACTIVE","CANCELLED"));allowed.put("ACTIVE",Arrays.asList("PAUSED","COMPLETED","CANCELLED"));allowed.put("PAUSED",Arrays.asList("ACTIVE","COMPLETED","CANCELLED"));allowed.put("COMPLETED",Collections.emptyList());allowed.put("CANCELLED",Collections.emptyList());if(!allowed.getOrDefault(current,Collections.emptyList()).contains(next))throw ApiException.invalid("This campaign status transition is not allowed.");}
 private void event(Campaign c,String action){Map<String,Object> data=new LinkedHashMap<>();data.put("name",c.getName());data.put("status",c.getStatus());data.put("type",c.getType());data.put("budget",c.getBudget());events.publish("campaigns",c.getId(),action,data);}
}
