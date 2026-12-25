package com.crm.customer.controller;
import java.util.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import com.crm.common.api.PageResponse;
import com.crm.customer.entity.Note;
import com.crm.customer.service.CustomerRecords;
@RestController @RequestMapping("/api/v1")
public class CustomerRecordController {
 @Autowired private CustomerRecords records;
 @GetMapping("/{module:leads|contacts|accounts|tasks|meetings|calls|activities}")
 public PageResponse<Object> list(@PathVariable String module,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="30") int size,@RequestParam(required=false) String search,@RequestParam(required=false) String sort,@RequestParam(required=false) String filter) { return records.list(module,page,size,search,sort,filter); }
 @PostMapping("/{module:leads|contacts|accounts|tasks|meetings|calls|activities}") @ResponseStatus(HttpStatus.CREATED)
 @com.crm.common.api.IdempotentCreate
 public Object create(@PathVariable String module,@RequestBody Map<String,Object> body){return records.create(module,body);}
 @GetMapping("/{module:leads|contacts|accounts|tasks|meetings|calls|activities}/{id}")
 public Object find(@PathVariable String module,@PathVariable long id){return records.find(module,id);}
 @PutMapping("/{module:leads|contacts|accounts|tasks|meetings|calls|activities}/{id}")
 public Object update(@PathVariable String module,@PathVariable long id,@RequestBody Map<String,Object> body){return records.update(module,id,body);}
 @DeleteMapping("/{module:leads|contacts|accounts|tasks|meetings|calls|activities}/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
 public void delete(@PathVariable String module,@PathVariable long id){records.delete(module,id);}
 @GetMapping("/{module:leads|contacts|accounts}/{id}/notes") public List<Note> notes(@PathVariable String module,@PathVariable long id){return records.notes(module,id);}
 @PostMapping("/{module:leads|contacts|accounts}/{id}/notes") @ResponseStatus(HttpStatus.CREATED)
 public Note note(@PathVariable String module,@PathVariable long id,@RequestBody Map<String,Object> body){return records.addNote(module,id,body);}
 @DeleteMapping("/{module:leads|contacts|accounts}/{id}/notes/{noteId}") @ResponseStatus(HttpStatus.NO_CONTENT)
 public void deleteNote(@PathVariable String module,@PathVariable long id,@PathVariable long noteId){records.deleteNote(module,id,noteId);}
 @GetMapping("/{module:leads|contacts|accounts|tasks|meetings|calls|activities}/{id}/timeline") public List<Map<String,Object>> timeline(@PathVariable String module,@PathVariable long id){return records.timeline(module,id);}
 @GetMapping("/{module:leads|contacts|accounts|activities}/recycle-bin") public List<Map<String,Object>> recycle(@PathVariable String module){return records.recycleBin(module);}
 @PostMapping("/{module:leads|contacts|accounts|activities}/{id}/restore") public Object restore(@PathVariable String module,@PathVariable long id){return records.restore(module,id);}
 @GetMapping("/accounts/migration-report") public List<Map<String,Object>> migrationReport(){return records.migrationReport();}
}
