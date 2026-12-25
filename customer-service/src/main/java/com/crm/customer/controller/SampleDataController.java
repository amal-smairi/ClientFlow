package com.crm.customer.controller;
import java.util.*;
import com.crm.customer.service.CustomerSamples;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
@RestController public class SampleDataController {
 @Autowired private CustomerSamples samples;
 @PostMapping("/api/v1/setup/sample-data/customer") public Map<String,Object> sampleData(@RequestBody Map<String,Object> body){return samples.execute(body);}
}
