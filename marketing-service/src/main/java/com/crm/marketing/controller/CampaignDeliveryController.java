package com.crm.marketing.controller;
import com.crm.marketing.delivery.*;
import com.crm.marketing.entity.CampaignMember;
import com.crm.common.api.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.*;
@RestController @RequestMapping({"/api/campaigns","/api/v1/campaigns"})
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Membership and send services are shared managed collaborators.")
public class CampaignDeliveryController {
 private final CampaignMembershipService members;private final CampaignSendService sends;
 public CampaignDeliveryController(CampaignMembershipService members,CampaignSendService sends){this.members=members;this.sends=sends;}
 @GetMapping("/{id}/members") public PageResponse<Map<String,Object>> members(@PathVariable long id,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size){return members.list(id,page,size);}
 @PostMapping("/{id}/members") @ResponseStatus(HttpStatus.CREATED) public List<Map<String,Object>> add(@PathVariable long id,@RequestBody Map<String,Object> body){Object raw=body.get("recordIds");if(!(raw instanceof List))throw ApiException.invalid("recordIds must be an array.");List<Long> ids=new ArrayList<>();try{for(Object value:(List<?>)raw)ids.add(Long.valueOf(value.toString()));}catch(RuntimeException e){throw ApiException.invalid("Each record ID must be a positive integer.");}List<Map<String,Object>> result=new ArrayList<>();for(CampaignMember member:members.add(id,String.valueOf(body.get("module")),ids))result.add(members.view(member));return result;}
 @PutMapping("/{id}/members/{memberId}") public Map<String,Object> status(@PathVariable long id,@PathVariable long memberId,@RequestBody Map<String,Object> body){return members.view(members.status(id,memberId,String.valueOf(body.get("status"))));}
 @PostMapping("/{id}/send") @ResponseStatus(HttpStatus.ACCEPTED) public Map<String,Object> send(@PathVariable long id,@RequestHeader("Idempotency-Key") String key,@RequestBody Map<String,Object> body){return sends.queue(id,key,body);}
 @GetMapping("/{id}/runs") public List<Map<String,Object>> runs(@PathVariable long id){return sends.list(id);}
 @GetMapping("/{id}/runs/{runId}") public Map<String,Object> run(@PathVariable long id,@PathVariable long runId){return sends.get(id,runId);}
}
