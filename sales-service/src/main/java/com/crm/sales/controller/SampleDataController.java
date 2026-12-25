package com.crm.sales.controller;
import java.util.*;
import com.crm.sales.service.SalesSamples;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
@RestController public class SampleDataController {
 @Autowired private SalesSamples samples;
 @PostMapping("/api/v1/setup/sample-data/sales") public Map<String,Object> sampleData(@RequestBody Map<String,Object> body){return samples.execute(body);}
}
