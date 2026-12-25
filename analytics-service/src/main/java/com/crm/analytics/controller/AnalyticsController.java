package com.crm.analytics.controller;
import com.crm.analytics.entity.Report;
import com.crm.analytics.report.ReportService;
import com.crm.analytics.service.DashboardService;
import com.crm.common.api.PageResponse;
import com.crm.common.security.ActorContext;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import javax.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.*;
@RestController
@RequestMapping({"/api/analytics","/api/v1/analytics"})
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The injected services are managed collaborators.")
public class AnalyticsController {
 private final DashboardService dashboard;private final ReportService reports;
 public AnalyticsController(DashboardService dashboard,ReportService reports){this.dashboard=dashboard;this.reports=reports;}
 @GetMapping("/dashboard") public Map<String,Object> dashboard(@RequestParam(required=false) String companyId,@RequestParam(defaultValue="UTC") String timezone,@RequestParam(required=false) String currency){return dashboard.getDashboard(companyId,timezone,currency);}
 @GetMapping("/reports") public Object list(@RequestParam(required=false) String companyId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size,@RequestParam(required=false) String search,HttpServletRequest request){ActorContext.requireCompany(companyId);PageResponse<Report> result=reports.list(page,size,search);return request.getRequestURI().startsWith("/api/v1/")?result:result.getContent();}
 @GetMapping("/reports/{id}") public Report get(@PathVariable long id){return reports.get(id);}
 @com.crm.common.api.IdempotentCreate @PostMapping("/reports") @ResponseStatus(HttpStatus.CREATED) public Report create(@RequestBody Map<String,Object> body){return reports.create(body);}
 @PutMapping("/reports/{id}") public Report update(@PathVariable long id,@RequestBody Map<String,Object> body){return reports.update(id,body);}
 @DeleteMapping("/reports/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable long id){reports.delete(id);}
 @RequestMapping(value="/reports/{id}/run",method={RequestMethod.POST,RequestMethod.GET}) public Map<String,Object> run(@PathVariable long id){return reports.run(id);}
 @GetMapping("/reports/{id}/export") public ResponseEntity<byte[]> export(@PathVariable long id){return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=report-"+id+".csv").contentType(new MediaType("text","csv",StandardCharsets.UTF_8)).body(reports.export(id).getBytes(StandardCharsets.UTF_8));}
}
