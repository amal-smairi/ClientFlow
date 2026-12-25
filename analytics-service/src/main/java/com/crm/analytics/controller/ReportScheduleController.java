package com.crm.analytics.controller;

import com.crm.analytics.report.ReportScheduleService;
import com.crm.common.api.PageResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/analytics")
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The shared schedule service is managed by Spring.")
public class ReportScheduleController {
    private final ReportScheduleService schedules;
    public ReportScheduleController(ReportScheduleService schedules){this.schedules=schedules;}
    @GetMapping("/report-schedules") public PageResponse<Map<String,Object>> list(@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="25")int size){return schedules.list(page,size);}
    @PostMapping("/report-schedules") @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> create(@RequestBody Map<String,Object> body){return schedules.save(null,body);}
    @GetMapping("/report-schedules/{id}") public Map<String,Object> get(@PathVariable String id){return schedules.get(id);}
    @PutMapping("/report-schedules/{id}") public Map<String,Object> update(@PathVariable String id,@RequestBody Map<String,Object> body){return schedules.save(id,body);}
    @DeleteMapping("/report-schedules/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void cancelSchedule(@PathVariable String id){schedules.cancelSchedule(id);}
    @GetMapping("/report-schedules/{id}/runs") public PageResponse<Map<String,Object>> runs(@PathVariable String id,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="25")int size){return schedules.runs(id,page,size);}
    @PostMapping("/report-schedules/{id}/runs") @ResponseStatus(HttpStatus.ACCEPTED) public Map<String,Object> queue(@PathVariable String id,@RequestHeader("Idempotency-Key")String key){return schedules.queue(id,key);}
    @GetMapping("/scheduled-report-runs/{id}") public Map<String,Object> run(@PathVariable String id){return schedules.info(id);}
    @PostMapping("/scheduled-report-runs/{id}/cancel") public Map<String,Object> cancelRun(@PathVariable String id){return schedules.cancelRun(id);}
    @PostMapping("/scheduled-report-runs/{id}/retry") public Map<String,Object> retry(@PathVariable String id){return schedules.retry(id);}
    @GetMapping("/scheduled-report-runs/{id}/download") public ResponseEntity<byte[]> download(@PathVariable String id){return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=scheduled-report-"+safe(id)+".csv").header(HttpHeaders.CACHE_CONTROL,"no-store").contentType(new MediaType("text","csv",StandardCharsets.UTF_8)).body(schedules.download(id));}
    private String safe(String id){return id.matches("[a-f0-9-]{36}")?id:"export";}
}
