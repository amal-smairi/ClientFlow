package com.crm.analytics.service;
import com.crm.analytics.report.*;
import com.crm.common.api.ApiException;
import com.crm.common.security.ActorContext;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
/** Metrics use permitted source records; unavailable modules remain null with explicit errors. */
@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="ReportSource is an injected shared service.")
public class DashboardService {
 private final ReportSource source;
 public DashboardService(ReportSource source){this.source=source;}
 public Map<String,Object> getDashboard(String companyId){return getDashboard(companyId,"UTC",null);}
 public Map<String,Object> getDashboard(String companyId,String timezone,String currency){
  ActorContext.requirePermission("VIEW_ANALYTICS");ActorContext.requireCompany(companyId);ZoneId zone;try{zone=ZoneId.of(timezone);}catch(DateTimeException e){throw ApiException.invalid("Unknown timezone.");}
  Map<String,Object> result=new LinkedHashMap<>(),availability=new LinkedHashMap<>();List<Map<String,Object>> errors=new ArrayList<>();
  Map<String,List<Map<String,Object>>> records=new HashMap<>();String[] modules={"contacts","leads","deals","tickets","activities"},counts={"totalCustomers","totalLeads","totalDeals","totalTickets","totalActivities"};
  for(int i=0;i<modules.length;i++){String module=modules[i];try{String accessModule=module.equals("tickets")?"cases":module;if(ActorContext.current().getAccess().hasHiddenFields(accessModule))throw ApiException.forbidden();if(module.equals("activities"))for(String activity:Arrays.asList("tasks","meetings","calls"))if(ActorContext.current().getAccess().hasHiddenFields(activity))throw ApiException.forbidden();List<Map<String,Object>> rows=source.fetch(module,null);records.put(module,rows);result.put(counts[i],rows.size());availability.put(module,"AVAILABLE");}catch(ApiException e){result.put(counts[i],null);availability.put(module,e.getStatus()==403?"FORBIDDEN":"UNAVAILABLE");Map<String,Object> error=new LinkedHashMap<>();error.put("module",module);error.put("message",e.getMessage());errors.add(error);}}
  List<Map<String,Object>> tickets=records.get("tickets"),activities=records.get("activities"),deals=records.get("deals"),leads=records.get("leads");
  result.put("openTickets",tickets==null?null:tickets.stream().filter(t->!Arrays.asList("RESOLVED","CLOSED").contains(t.get("status"))).count());
  result.put("recentActivities",activities==null?null:activities.stream().sorted(Comparator.comparing((Map<String,Object> a)->String.valueOf(a.get("createdAt"))).reversed()).limit(5).collect(java.util.stream.Collectors.toList()));
  Map<String,BigDecimal> revenue=new TreeMap<>();Map<String,Long> distribution=new TreeMap<>();Map<YearMonth,BigDecimal> monthlySales=new TreeMap<>();Map<YearMonth,Long> monthlyLeads=new TreeMap<>();long won=0;
  if(deals!=null)for(Map<String,Object> deal:deals){String stage=String.valueOf(deal.get("stage"));distribution.merge(stage,1L,Long::sum);if(!stage.equals("CLOSED_WON"))continue;won++;String code=String.valueOf(deal.getOrDefault("currency","UNSPECIFIED"));BigDecimal value=decimal(deal.get("value"));revenue.merge(code,value,BigDecimal::add);if((currency==null||currency.equalsIgnoreCase(code))&&deal.get("createdAt")!=null){Object date=deal.get("closedAt");if(date==null)date=deal.get("expectedCloseDate");if(date==null)date=deal.get("createdAt");monthlySales.merge(YearMonth.from(ReportEngine.parseInstant(date).atZone(zone)),value,BigDecimal::add);}}
  if(leads!=null)for(Map<String,Object> lead:leads)if(lead.get("createdAt")!=null)monthlyLeads.merge(YearMonth.from(ReportEngine.parseInstant(lead.get("createdAt")).atZone(zone)),1L,Long::sum);
  result.put("revenueByCurrency",deals==null?null:revenue);result.put("totalRevenue",deals==null?null:currency!=null?revenue.getOrDefault(currency,BigDecimal.ZERO):revenue.size()>1?null:revenue.values().stream().findFirst().orElse(BigDecimal.ZERO));result.put("closedWonDeals",deals==null?null:won);
  if(revenue.size()>1&&currency==null){Map<String,Object> error=new LinkedHashMap<>();error.put("module","deals");error.put("message","Select a currency to chart revenue. Amounts in different currencies are reported separately.");errors.add(error);}
  List<Map<String,Object>> pie=new ArrayList<>();for(Map.Entry<String,Long> e:distribution.entrySet()){Map<String,Object> p=new LinkedHashMap<>();p.put("name",e.getKey());p.put("value",e.getValue());pie.add(p);}result.put("dealDistribution",deals==null?null:pie);
  List<Map<String,Object>> trend=new ArrayList<>();YearMonth now=YearMonth.now(zone);for(int i=11;i>=0;i--){YearMonth month=now.minusMonths(i);Map<String,Object> point=new LinkedHashMap<>();point.put("name",month.toString());point.put("sales",deals==null||revenue.size()>1&&currency==null?null:monthlySales.getOrDefault(month,BigDecimal.ZERO));point.put("leads",leads==null?null:monthlyLeads.getOrDefault(month,0L));trend.add(point);}result.put("salesTrend",trend);result.put("availability",availability);result.put("errors",errors);result.put("timezone",zone.getId());result.put("currency",currency);return result;
 }
 private BigDecimal decimal(Object value){if(value==null)return BigDecimal.ZERO;try{return new BigDecimal(value.toString());}catch(NumberFormatException e){throw new ApiException(422,"INVALID_SOURCE_NUMBER","A deal has an invalid monetary value.");}}
}
