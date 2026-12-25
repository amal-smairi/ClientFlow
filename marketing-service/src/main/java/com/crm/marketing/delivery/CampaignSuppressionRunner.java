package com.crm.marketing.delivery;
import com.crm.marketing.client.UnsubscribeIntegrationClient;
import com.crm.marketing.entity.CampaignSuppression;
import com.crm.marketing.repository.CampaignSuppressionRepository;
import com.crm.common.security.SystemDelegation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Repository, delegation and provider proxies are injected managed services.")
public class CampaignSuppressionRunner {
 private final CampaignSuppressionRepository repository;private final UnsubscribeIntegrationClient integration;private final SystemDelegation delegation;
 public CampaignSuppressionRunner(CampaignSuppressionRepository repository,UnsubscribeIntegrationClient integration,SystemDelegation delegation){this.repository=repository;this.integration=integration;this.delegation=delegation;}
 @Transactional public void execute(long id){CampaignSuppression s=repository.locked(id).orElse(null);if(s==null||!s.getStatus().equals("PENDING")||s.getAvailableAt().isAfter(LocalDateTime.now(ZoneOffset.UTC)))return;s.setAttempts(s.getAttempts()+1);Map<String,Object> body=new LinkedHashMap<>();body.put("companyId",s.getCompanyId());body.put("email",s.getEmail());body.put("reason","SIGNED_CAMPAIGN_UNSUBSCRIBE");try{Map<String,Object> result=delegation.call(s.getCompanyId(),()->integration.register(body));if(result==null||!s.getEmail().equalsIgnoreCase(String.valueOf(result.get("email"))))throw new IllegalStateException("Suppression acknowledgement missing");s.setStatus("REGISTERED");s.setRegisteredAt(LocalDateTime.now(ZoneOffset.UTC));s.setError(null);}catch(RuntimeException e){s.setError("Global suppression registration is pending. Campaign delivery is already suppressed.");s.setAvailableAt(LocalDateTime.now(ZoneOffset.UTC).plusSeconds(Math.min(3600L,30L*s.getAttempts())));}}
}
