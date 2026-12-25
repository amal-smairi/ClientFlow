package com.crm.marketing.controller;
import com.crm.marketing.entity.Campaign;
import com.crm.marketing.service.CampaignService;
import com.crm.common.security.ActorContext;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import javax.servlet.http.HttpServletRequest;
import java.util.*;
@RestController
@RequestMapping({"/api/campaigns","/api/v1/campaigns"})
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="CampaignService is an injected managed service.")
public class CampaignController {
 private final CampaignService service;
 public CampaignController(CampaignService service){this.service=service;}
 @GetMapping public Object list(@RequestParam(required=false) String companyId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size,@RequestParam(required=false) String search,@RequestParam(required=false) String sort,@RequestParam(required=false) String filter,HttpServletRequest request){ActorContext.requireCompany(companyId);return request.getRequestURI().startsWith("/api/v1/")?service.list(page,size,search,sort,filter):service.legacy(companyId);}
 @com.crm.common.api.IdempotentCreate @PostMapping @ResponseStatus(HttpStatus.CREATED) public Campaign create(@RequestBody Map<String,Object> values){return service.create(values);}
 @GetMapping("/{id}") public Campaign get(@PathVariable long id){return service.get(id);}
 @PutMapping("/{id}") public Campaign update(@PathVariable long id,@RequestBody Map<String,Object> values){return service.update(id,values);}
 @PutMapping("/{id}/status") public Campaign status(@PathVariable long id,@RequestParam String status){return service.status(id,status);}
 @GetMapping("/status/{status}") public List<Campaign> statusList(@PathVariable String status,@RequestParam(required=false) String companyId){return service.legacy(companyId).stream().filter(c->c.getStatus().name().equalsIgnoreCase(status)).collect(java.util.stream.Collectors.toList());}
 @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable long id){service.delete(id);}
 @GetMapping("/{id}/timeline") public List<Map<String,Object>> timeline(@PathVariable long id){return service.timeline(id);}
 @GetMapping("/recycle-bin") public List<Campaign> recycle(){return service.recycle();}
 @PostMapping("/{id}/restore") public Campaign restore(@PathVariable long id){return service.restore(id);}
}
