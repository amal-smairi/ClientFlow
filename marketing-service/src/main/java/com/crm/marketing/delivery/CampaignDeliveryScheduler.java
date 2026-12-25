package com.crm.marketing.delivery;
import com.crm.marketing.repository.CampaignDeliveryRepository;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.data.domain.PageRequest;
import java.time.*;
@Component
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Runner and repository are injected managed services.")
public class CampaignDeliveryScheduler {
 private final CampaignDeliveryRepository deliveries;private final CampaignDeliveryRunner runner;
 public CampaignDeliveryScheduler(CampaignDeliveryRepository deliveries,CampaignDeliveryRunner runner){this.deliveries=deliveries;this.runner=runner;}
 @Scheduled(fixedDelayString="${crm.campaigns.poll-ms:2000}") public void poll(){for(Long id:deliveries.due(LocalDateTime.now(ZoneOffset.UTC),PageRequest.of(0,25)))try{runner.execute(id);}catch(RuntimeException e){org.slf4j.LoggerFactory.getLogger(getClass()).warn("Campaign delivery {} will be retried after transaction failure",id);}}
}
