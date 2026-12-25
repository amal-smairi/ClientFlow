package com.crm.platform.controller;
import com.crm.platform.service.SampleDataJobs;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/platform/sample-data")
public class SampleDataController {
    private final SampleDataJobs jobs;
    public SampleDataController(SampleDataJobs jobs){this.jobs=jobs;}
    @GetMapping public Map<String,Object> status(){return jobs.status();}
    @PostMapping public Map<String,Object> request(@RequestBody Map<String,String> body){return jobs.request(body.getOrDefault("action","CREATE"));}
}
