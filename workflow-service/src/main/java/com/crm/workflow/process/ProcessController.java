package com.crm.workflow.process;
import com.crm.common.api.PageResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import java.util.*;
@RestController @RequestMapping({"/api/workflows","/api/v1/workflows"})
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Definition and runtime services are injected managed collaborators.")
public class ProcessController {
 private final ProcessDefinitionService definitions;private final ProcessRuntime runtime;
 public ProcessController(ProcessDefinitionService definitions,ProcessRuntime runtime){this.definitions=definitions;this.runtime=runtime;}
 @GetMapping("/processes") public PageResponse<Map<String,Object>> definitions(@RequestParam(required=false) String kind,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size){return definitions.list(kind,page,size);}
 @GetMapping("/processes/{id}") public Map<String,Object> definition(@PathVariable long id){return definitions.get(id);}
 @PostMapping("/processes") @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> create(@RequestBody Map<String,Object> body){return definitions.create(body);}
 @PutMapping("/processes/{id}") public Map<String,Object> update(@PathVariable long id,@RequestBody Map<String,Object> body){return definitions.update(id,body);}
 @DeleteMapping("/processes/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable long id){definitions.delete(id);}
 @PostMapping("/processes/{id}/publish") public Map<String,Object> publish(@PathVariable long id,@RequestBody(required=false) Map<String,Object> body){return definitions.publish(id,body);}
 @PostMapping("/processes/{id}/pause") public Map<String,Object> pause(@PathVariable long id,@RequestBody(required=false) Map<String,Object> body){return definitions.pause(id,true,body);}
 @PostMapping("/processes/{id}/resume") public Map<String,Object> resume(@PathVariable long id,@RequestBody(required=false) Map<String,Object> body){return definitions.pause(id,false,body);}
 @GetMapping("/processes/{id}/versions") public List<ProcessVersion> versions(@PathVariable long id){return definitions.versions(id);}
 @PostMapping({"/processes/{id}/execute","/processes/{id}/instances"}) @ResponseStatus(HttpStatus.ACCEPTED) public Map<String,Object> start(@PathVariable long id,@RequestBody Map<String,Object> body){return runtime.start(id,body);}
 @GetMapping("/instances") public PageResponse<Map<String,Object>> instances(@RequestParam(required=false) String kind,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size,@RequestParam(defaultValue="false") boolean mine,@RequestParam(defaultValue="false") boolean active){return runtime.list(kind,page,size,mine,active);}
 @GetMapping("/instances/{id}") public Map<String,Object> instance(@PathVariable long id){return runtime.get(id);}
 @PostMapping("/instances/{id}/transition") public Map<String,Object> transition(@PathVariable long id,@RequestBody Map<String,Object> body){return runtime.transition(id,body);}
 @PostMapping("/instances/{id}/decisions") public Map<String,Object> decide(@PathVariable long id,@RequestBody Map<String,Object> body){return runtime.decide(id,body);}
 @PostMapping("/instances/{id}/cancel") public Map<String,Object> cancel(@PathVariable long id){return runtime.cancel(id);}
 @PostMapping("/process-executions/{id}/retry") public Map<String,Object> retry(@PathVariable long id){return runtime.retry(id);}
}
