package com.crm.common.security;
import com.crm.common.api.ApiException;import org.springframework.jdbc.core.JdbcTemplate;import org.springframework.dao.EmptyResultDataAccessException;
import java.util.*;
/** Guards compatibility endpoints until callers move to the scoped v1 repositories. */
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring/JPA manages the shared collaborators; retaining their references is intentional.")
public class LegacyRowGuard {
 private final JdbcTemplate jdbc;private final Set<String> tables;
 private static final Map<String,String> TABLES=new HashMap<>();
 static{for(String name:Arrays.asList("leads","customers","deals","opportunities","followups","campaigns","tickets","activities","notes","reports"))TABLES.put(name,name);}
 public LegacyRowGuard(JdbcTemplate jdbc,String application){this.jdbc=jdbc;this.tables=new HashSet<>();if(application.equals("customer-service"))tables.addAll(Arrays.asList("leads","customers","accounts","activities","notes","reports"));if(application.equals("sales-service"))tables.addAll(Arrays.asList("deals","opportunities","followups"));if(application.equals("marketing-service"))tables.add("campaigns");if(application.equals("support-service"))tables.add("tickets");if(application.equals("analytics-service"))tables.add("reports");}
 public void check(String method,String path,Actor actor){
 if(path.startsWith("/api/v1/"))return;if(path.matches("/api/analytics/reports/[0-9]+")&&tables.contains("reports")){checkRow("reports",Long.parseLong(path.substring(path.lastIndexOf('/')+1)),actor,!"GET".equals(method));return;}String[] p=path.split("/");if(p.length<3)return;String canonical=p[2].equals("customers")?"contacts":p[2].equals("tickets")?"cases":p[2];if(!actor.isAdmin()&&!"ORG".equals(actor.getAccess().readMode(canonical)))throw new ApiException(403,"CANONICAL_API_REQUIRED","Use the canonical CRM API for records with private sharing rules.");if(p.length<4)return;String table=TABLES.get(p[2]);if(table==null||!tables.contains(table))return;
 if(p[3].matches("[0-9]+"))checkRow(table,Long.parseLong(p[3]),actor,!"GET".equals(method)&&!"HEAD".equals(method));
 if((p[2].equals("notes")||p[2].equals("activities"))&&p.length>4&&p[3].equals("customer")&&p[4].matches("[0-9]+"))checkRow("customers",Long.parseLong(p[4]),actor,false);
 }
 public void checkReference(String table,Object id,Actor actor){if(id!=null&&tables.contains(table)){try{checkRow(table,Long.parseLong(id.toString()),actor,false);}catch(NumberFormatException e){throw ApiException.invalid("Invalid related record ID.");}}}
 private void checkRow(String table,long id,Actor actor,boolean write){
 try{Map<String,Object> row=jdbc.queryForMap("SELECT * FROM "+table+" WHERE id = ?",id);Object company=row.get("company_id");if(company==null||!actor.getCompanyId().equals(company.toString()))throw ApiException.notFound();
 if(Boolean.TRUE.equals(row.get("is_deleted"))||Integer.valueOf(1).equals(row.get("is_deleted")))throw ApiException.notFound();
 if(write&&!actor.isAdmin()){Object owner=row.get("assigned_to");if(owner==null)owner=row.get("created_by");if(owner==null)owner=row.get("performed_by");if(!(owner instanceof Number)||((Number)owner).longValue()!=actor.getUserId())throw ApiException.forbidden();}
 }catch(EmptyResultDataAccessException e){throw ApiException.notFound();}}
}
