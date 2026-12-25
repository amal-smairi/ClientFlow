package com.crm.customer.controller;
import java.util.*;
import com.crm.customer.dto.LeadConversionRequest;
import com.crm.customer.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/v1")
public class LeadConversionController {
 @Autowired private LeadConversionService conversions;
 @Autowired private ConversionTransactions transactions;
 @PostMapping("/leads/{id}/convert") public Map<String,Object> convert(@PathVariable long id,@RequestHeader("Idempotency-Key") String key,@RequestBody LeadConversionRequest request){return conversions.convert(id,key,request);}
 @PostMapping("/lead-conversions/{id}/retry") public Map<String,Object> retry(@PathVariable long id){return conversions.retry(id);}
 @GetMapping("/leads/{id}/conversion") public Map<String,Object> byLead(@PathVariable long id){return transactions.byLead(id);}
 @GetMapping("/lead-conversions/{id}") public Map<String,Object> status(@PathVariable long id){return transactions.result(id);}
}
