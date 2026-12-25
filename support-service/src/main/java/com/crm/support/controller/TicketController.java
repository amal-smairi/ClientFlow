package com.crm.support.controller;
import com.crm.support.entity.*;
import com.crm.support.service.TicketService;
import com.crm.common.security.ActorContext;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import javax.servlet.http.HttpServletRequest;
import java.util.*;
@RestController
@RequestMapping({"/api/tickets","/api/v1/tickets"})
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="TicketService is an injected managed service.")
public class TicketController {
 private final TicketService service;
 public TicketController(TicketService service){this.service=service;}
 @GetMapping public Object list(@RequestParam(required=false) String companyId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size,@RequestParam(required=false) String search,@RequestParam(required=false) String sort,@RequestParam(required=false) String filter,HttpServletRequest request){ActorContext.requireCompany(companyId);return request.getRequestURI().startsWith("/api/v1/")?service.list(page,size,search,sort,filter):service.legacy(companyId);}
 @GetMapping("/{id}") public Ticket get(@PathVariable long id){return service.get(id);}
 @com.crm.common.api.IdempotentCreate @PostMapping @ResponseStatus(HttpStatus.CREATED) public Ticket create(@RequestBody Map<String,Object> values){return service.create(values);}
 @PutMapping("/{id}") public Ticket update(@PathVariable long id,@RequestBody Map<String,Object> values){return service.update(id,values);}
 @PutMapping("/{id}/status") public Ticket status(@PathVariable long id,@RequestParam String status){return service.status(id,status);}
 @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable long id){service.delete(id);}
 @GetMapping("/status/{status}") public List<Ticket> byStatus(@PathVariable String status,@RequestParam(required=false) String companyId){return service.legacy(companyId).stream().filter(t->t.getStatus().name().equalsIgnoreCase(status)).collect(java.util.stream.Collectors.toList());}
 @GetMapping("/customer/{customerId}") public List<Ticket> byCustomer(@PathVariable long customerId,@RequestParam(required=false) String companyId){return service.legacy(companyId).stream().filter(t->Objects.equals(t.getCustomerId(),customerId)).collect(java.util.stream.Collectors.toList());}
 @GetMapping("/search") public List<Ticket> search(@RequestParam String keyword,@RequestParam(required=false) String companyId){return service.legacy(companyId).stream().filter(t->t.getSubject().toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT))).collect(java.util.stream.Collectors.toList());}
 @GetMapping("/{id}/responses") public List<TicketResponse> responses(@PathVariable long id){return service.responses(id);}
 @PostMapping("/{id}/responses") @ResponseStatus(HttpStatus.CREATED) public TicketResponse respond(@PathVariable long id,@RequestBody Map<String,Object> body){return service.addResponse(id,body.get("message") instanceof String?(String)body.get("message"):null);}
 @GetMapping("/{id}/timeline") public List<Map<String,Object>> timeline(@PathVariable long id){return service.timeline(id);}
 @GetMapping("/recycle-bin") public List<Ticket> recycle(){return service.recycle();}
 @PostMapping("/{id}/restore") public Ticket restore(@PathVariable long id){return service.restore(id);}
}
