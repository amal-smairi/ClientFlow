package com.crm.integration.service;
import com.crm.integration.repository.EmailMessageRepository;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.data.domain.PageRequest;
import java.time.*;
@Component
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="The injected repository and runner are shared managed collaborators.")
public class EmailMessageScheduler {
 private final EmailMessageRepository repository;private final EmailMessageRunner runner;
 public EmailMessageScheduler(EmailMessageRepository repository,EmailMessageRunner runner){this.repository=repository;this.runner=runner;}
 @Scheduled(fixedDelayString="${crm.email.poll-ms:2000}") public void poll(){for(Long id:repository.due(LocalDateTime.now(ZoneOffset.UTC),PageRequest.of(0,25)))try{runner.execute(id);}catch(RuntimeException e){org.slf4j.LoggerFactory.getLogger(getClass()).warn("Message {} will retry after transaction failure",id);}}
}
