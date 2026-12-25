package com.crm.workflow.process;
import com.fasterxml.jackson.databind.*;
import org.springframework.stereotype.Service;
import java.time.*;
import java.util.*;
@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The job repository and version service are injected managed collaborators.")
public class ProcessQueue {
 private final ProcessJobRepository jobs;private final ProcessDefinitionService definitions;private final ObjectMapper mapper;
 public ProcessQueue(ProcessJobRepository jobs,ProcessDefinitionService definitions,ObjectMapper mapper){this.jobs=jobs;this.definitions=definitions;this.mapper=mapper.copy();}
 public void enqueue(ProcessInstance instance,JsonNode items,boolean steps){instance.setSequence(instance.getSequence()+1);int index=0;if(items!=null)for(JsonNode item:items){JsonNode action=steps?item.get("action"):item;ProcessJob job=new ProcessJob();job.setCompanyId(instance.getCompanyId());job.setInstanceId(instance.getId());job.setSequence(instance.getSequence());job.setStepIndex(index);job.setStepKey(steps?item.path("key").asText():"action-"+index);job.setActionType(action.path("type").asText());job.setParamsJson(action.path("params").toString());job.setConditionJson(steps&&item.hasNonNull("condition")?item.get("condition").toString():null);job.setDelaySeconds(steps?item.path("delaySeconds").asInt(0):0);job.setStatus(index==0?"PENDING":"WAITING");if(index==0)job.setAvailableAt(LocalDateTime.now(ZoneOffset.UTC).plusSeconds(job.getDelaySeconds()));jobs.save(job);index++;}if(index==0)finish(instance);else instance.setStatus("RUNNING");jobs.flush();}
 public void advance(ProcessInstance instance,ProcessJob completed){jobs.flush();for(ProcessJob next:jobs.findByInstanceIdAndSequenceOrderByStepIndexAsc(instance.getId(),instance.getSequence()))if(next.getStepIndex()>completed.getStepIndex()&&"WAITING".equals(next.getStatus())){next.setStatus("PENDING");next.setAvailableAt(LocalDateTime.now(ZoneOffset.UTC).plusSeconds(next.getDelaySeconds()));return;}finish(instance);}
 private void finish(ProcessInstance i){i.setError(null);if(i.getKind().equals("APPROVAL")){i.setStatus(i.getState());return;}if(i.getKind().equals("BLUEPRINT")){JsonNode d=definitions.snapshot(i);boolean outgoing=false;for(JsonNode t:d.path("transitions"))if(t.path("from").asText().equals(i.getState()))outgoing=true;i.setStatus(outgoing?"ACTIVE":"COMPLETED");return;}i.setStatus("COMPLETED");i.setState("COMPLETED");}
}
