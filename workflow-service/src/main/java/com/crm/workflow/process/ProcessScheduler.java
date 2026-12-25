package com.crm.workflow.process;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.data.domain.PageRequest;
import java.time.*;
@Component
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Repository and runner are injected managed services.")
public class ProcessScheduler {
 private final ProcessJobRepository jobs;private final ProcessJobRunner runner;
 public ProcessScheduler(ProcessJobRepository jobs,ProcessJobRunner runner){this.jobs=jobs;this.runner=runner;}
 @Scheduled(fixedDelayString="${crm.processes.poll-ms:2000}") public void poll(){for(Long id:jobs.due(LocalDateTime.now(ZoneOffset.UTC),PageRequest.of(0,25)))try{runner.execute(id);}catch(RuntimeException e){org.slf4j.LoggerFactory.getLogger(getClass()).warn("Process action {} will retry after transaction failure",id);}}
}
