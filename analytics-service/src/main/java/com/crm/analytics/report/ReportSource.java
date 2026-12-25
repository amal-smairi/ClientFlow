package com.crm.analytics.report;
import com.crm.analytics.client.RecordSourceClient;
import com.crm.common.api.ApiException;
import com.crm.common.security.ActorContext;
import org.springframework.stereotype.Service;
import java.util.*;
@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The Feign proxy is an injected shared service.")
public class ReportSource {
 private final RecordSourceClient client;
 public ReportSource(RecordSourceClient client){this.client=client;}
 @SuppressWarnings("unchecked") public List<Map<String,Object>> fetch(String module,String filter){
  ActorContext.requirePermission(module.equals("deals")?"READ_DEALS":module.equals("tickets")?"READ_TICKETS":module.equals("campaigns")?"READ_CAMPAIGNS":"READ_CUSTOMERS");
  List<Map<String,Object>> rows=new ArrayList<>();Set<Object> seen=new HashSet<>();Long expectedTotal=null;
  for(int page=0;page<50;page++){
   Map<String,Object> response;
   try{response=client.page(module,page,100,"id,asc",filter);}catch(feign.FeignException e){if(e.status()==403)throw ApiException.forbidden();if(e.status()==400)throw ApiException.invalid("The source module rejected this report filter.");throw new ApiException(503,"SOURCE_UNAVAILABLE","The "+module+" service is unavailable. No report totals were produced.");}
   if(response==null||!(response.get("content") instanceof List)||!(response.get("totalElements") instanceof Number))throw new ApiException(503,"SOURCE_INVALID","The source module returned an invalid paginated response.");
   long total=((Number)response.get("totalElements")).longValue();if(expectedTotal==null)expectedTotal=total;else if(expectedTotal.longValue()!=total)throw new ApiException(503,"SOURCE_CHANGED","The source changed during reporting. Run the report again.");if(total>5000)throw new ApiException(422,"REPORT_TOO_LARGE","Narrow the report filter to at most 5000 source records.");
   List<?> content=(List<?>)response.get("content");for(Object row:content){if(!(row instanceof Map))throw new ApiException(503,"SOURCE_INVALID","The source module returned an invalid record.");Map<String,Object> record=(Map<String,Object>)row;if(!ActorContext.current().getCompanyId().equals(record.get("companyId")))throw new ApiException(503,"SOURCE_SCOPE_ERROR","A source record failed the organization boundary check.");if(record.get("id")==null||!seen.add(record.get("id")))throw new ApiException(503,"SOURCE_CHANGED","The source returned overlapping pages. Run the report again.");rows.add(new LinkedHashMap<>(record));}
   if(rows.size()>=total)return rows;if(content.isEmpty())throw new ApiException(503,"SOURCE_INCOMPLETE","The source changed during reporting. Run the report again.");
  }
  throw new ApiException(422,"REPORT_TOO_LARGE","Narrow the report filter to at most 5000 source records.");
 }
}
