package com.crm.sales.controller;
import com.crm.common.api.PageResponse;
import com.crm.sales.entity.*;
import com.crm.sales.service.*;
import java.time.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
@RestController @RequestMapping("/api/v1")
public class SalesRecordController {
 @Autowired private DealRecords deals;
 @Autowired private PipelineService pipelines;
 @GetMapping("/deals") public PageResponse<Map<String,Object>> list(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="30") int size,@RequestParam(required=false) String search,@RequestParam(required=false) String sort,@RequestParam(required=false) String filter){PageResponse<Deal> result=deals.list(page,size,search,sort,filter);List<Map<String,Object>> rows=new ArrayList<>();for(Deal deal:result.getContent())rows.add(money(deal));return new PageResponse<>(rows,result.getTotalElements(),result.getNumber(),result.getSize());}
 @PostMapping("/deals") @ResponseStatus(org.springframework.http.HttpStatus.CREATED) public Map<String,Object> create(@RequestBody Map<String,Object> body,@RequestHeader(value="Idempotency-Key",required=false) String key){return money(deals.create(body,key));}
 @GetMapping("/deals/{id}") public Map<String,Object> find(@PathVariable long id){return money(deals.find(id));}
 @PutMapping("/deals/{id}") public Map<String,Object> update(@PathVariable long id,@RequestBody Map<String,Object> body){return money(deals.update(id,body));}
 @DeleteMapping("/deals/{id}") @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT) public void delete(@PathVariable long id){deals.delete(id);}
 @GetMapping("/deals/{id}/stage-history") public List<Map<String,Object>> stages(@PathVariable long id){List<Map<String,Object>> rows=new ArrayList<>();for(DealStageHistory history:deals.stageHistory(id))rows.add(money(history));return rows;}
 @GetMapping("/deals/{id}/timeline") public List<Map<String,Object>> timeline(@PathVariable long id){return deals.timeline(id);}
 @GetMapping("/deals/recycle-bin") public List<Map<String,Object>> recycle(){return deals.recycleBin();}
 @PostMapping("/deals/{id}/restore") public Map<String,Object> restore(@PathVariable long id){return money(deals.restore(id));}
 @GetMapping("/pipelines") public List<Map<String,Object>> pipelines(){return pipelines.all();}
 @PostMapping("/pipelines") @ResponseStatus(org.springframework.http.HttpStatus.CREATED) public Map<String,Object> createPipeline(@RequestBody Map<String,Object> body){return pipelines.create(body);}
 @PutMapping("/pipelines/{id}") public Map<String,Object> rename(@PathVariable long id,@RequestBody Map<String,Object> body){return pipelines.rename(id,body);}
 @GetMapping("/pipelines/{id}/stages") public List<PipelineStage> pipelineStages(@PathVariable long id){return pipelines.stages(id);}
 @PutMapping("/pipelines/{id}/stages") public List<PipelineStage> replace(@PathVariable long id,@RequestBody Map<String,Object> body){return pipelines.replace(id,body);}
 @GetMapping("/forecasts") public List<Map<String,Object>> forecast(@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to,@RequestParam(required=false) Long pipelineId){List<Map<String,Object>> result=deals.forecast(from,to,pipelineId);for(Map<String,Object> row:result)row.replaceAll((key,value)->value instanceof java.math.BigDecimal?((java.math.BigDecimal)value).toPlainString():value);return result;}
 private Map<String,Object> money(Object value){Map<String,Object> result=deals.data(value);Object amount=result.get("value");if(amount instanceof java.math.BigDecimal)result.put("value",((java.math.BigDecimal)amount).toPlainString());return result;}
}
