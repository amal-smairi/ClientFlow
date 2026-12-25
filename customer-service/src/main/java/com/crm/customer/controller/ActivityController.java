package com.crm.customer.controller;
import com.crm.customer.entity.*;
import com.crm.customer.service.CustomerRecords;
import com.crm.common.api.ApiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.*;
import java.util.stream.*;
@RestController @RequestMapping("/api") public class ActivityController {
 @Autowired private CustomerRecords records;
 @GetMapping("/activities/customer/{customerId}") public List<Activity> byCustomer(@PathVariable Long customerId,@RequestParam String companyId){records.find("contacts",customerId);return records.legacyList("activities",companyId,null).stream().map(Activity.class::cast).filter(a->customerId.equals(a.getCustomerId())).collect(Collectors.toList());}
 @GetMapping("/activities") public List<Object> all(@RequestParam String companyId){return records.legacyList("activities",companyId,null);}
 @PostMapping("/activities") @ResponseStatus(HttpStatus.CREATED) public Object create(@RequestBody Map<String,Object> body){return records.create("activities",body);}
 @DeleteMapping("/activities/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable long id){records.delete("activities",id);}
 @GetMapping("/notes/customer/{customerId}") public List<Note> notes(@PathVariable long customerId){return records.notes("contacts",customerId);}
 @PostMapping("/notes") @ResponseStatus(HttpStatus.CREATED) public Note note(@RequestBody Map<String,Object> body){Object id=body.get("customerId");if(id==null)throw ApiException.invalid("Choose a contact for this note.");return records.addNote("contacts",Long.parseLong(id.toString()),body);}
 @PutMapping("/notes/{id}") public Note updateNote(@PathVariable long id,@RequestBody Map<String,Object> body){return records.updateLegacyNote(id,body);}
 @DeleteMapping("/notes/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void deleteNote(@PathVariable long id){records.deleteLegacyNote(id);}
}
