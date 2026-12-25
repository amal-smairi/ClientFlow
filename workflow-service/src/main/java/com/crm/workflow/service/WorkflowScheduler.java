package com.crm.workflow.service;
import com.crm.workflow.repository.WorkflowLogRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.slf4j.*;
import java.time.LocalDateTime;
@Component
public class WorkflowScheduler {
    private static final Logger LOG=LoggerFactory.getLogger(WorkflowScheduler.class);
    private final WorkflowLogRepository logs;private final WorkflowJobRunner runner;
    public WorkflowScheduler(WorkflowLogRepository logs,WorkflowJobRunner runner){this.logs=logs;this.runner=runner;}
    @Scheduled(fixedDelayString="${crm.workflows.poll-ms:2000}")
    public void dispatchDue(){LocalDateTime now=LocalDateTime.now(java.time.ZoneOffset.UTC);for(Long id:logs.findDue(now,now.minusMinutes(5),PageRequest.of(0,25)))try{runner.execute(id);}catch(RuntimeException ex){LOG.warn("Workflow execution {} could not be claimed",id);}}
}
