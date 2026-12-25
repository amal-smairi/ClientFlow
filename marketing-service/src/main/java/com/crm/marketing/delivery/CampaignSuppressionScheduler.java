package com.crm.marketing.delivery;
import com.crm.marketing.repository.CampaignSuppressionRepository;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.data.domain.PageRequest;
import java.time.*;
@Component
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Repository and registration runner are injected managed services.")
public class CampaignSuppressionScheduler {
 private final CampaignSuppressionRepository repository;private final CampaignSuppressionRunner runner;
 public CampaignSuppressionScheduler(CampaignSuppressionRepository repository,CampaignSuppressionRunner runner){this.repository=repository;this.runner=runner;}
 @Scheduled(fixedDelayString="${crm.campaigns.suppression-poll-ms:2000}") public void poll(){for(Long id:repository.due(LocalDateTime.now(ZoneOffset.UTC),PageRequest.of(0,25)))try{runner.execute(id);}catch(RuntimeException e){org.slf4j.LoggerFactory.getLogger(getClass()).warn("Suppression {} is pending after transaction failure",id);}}
}
