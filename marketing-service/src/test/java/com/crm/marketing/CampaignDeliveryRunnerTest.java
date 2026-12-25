package com.crm.marketing;
import com.crm.marketing.client.CampaignIntegrationClient;
import com.crm.marketing.entity.*;
import com.crm.marketing.repository.*;
import com.crm.marketing.delivery.CampaignDeliveryRunner;
import com.crm.common.security.SystemDelegation;
import com.crm.common.events.DomainEvents;
import org.junit.jupiter.api.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.Callable;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class CampaignDeliveryRunnerTest {
 private CampaignDeliveryRepository deliveries;private CampaignRunRepository runs;private CampaignMemberRepository members;private CampaignRepository campaigns;private CampaignIntegrationClient integration;private SystemDelegation delegation;private CampaignDeliveryRunner runner;private CampaignDelivery delivery;private CampaignRun run;private CampaignMember member;private Campaign campaign;
 @BeforeEach void setup()throws Exception{
  deliveries=mock(CampaignDeliveryRepository.class);runs=mock(CampaignRunRepository.class);members=mock(CampaignMemberRepository.class);campaigns=mock(CampaignRepository.class);integration=mock(CampaignIntegrationClient.class);delegation=mock(SystemDelegation.class);
  when(delegation.call(anyString(),any())).thenAnswer(i->((Callable<?>)i.getArgument(1)).call());doAnswer(i->{((Runnable)i.getArgument(1)).run();return null;}).when(delegation).run(anyString(),any());com.crm.marketing.client.QueuedAuthorizationClient authorization=mock(com.crm.marketing.client.QueuedAuthorizationClient.class);when(authorization.check(anyMap())).thenReturn(Collections.singletonMap("authorized",true));runner=new CampaignDeliveryRunner(deliveries,runs,members,campaigns,integration,delegation,mock(DomainEvents.class),authorization,mock(CampaignSuppressionRepository.class));
  campaign=new Campaign();campaign.setId(1L);campaign.setCompanyId("a");campaign.setStatus(Campaign.CampaignStatus.ACTIVE);
  run=new CampaignRun();run.setId(2L);run.setCampaignId(1L);run.setCompanyId("a");run.setSubject("News");run.setBody("Hello");
  member=new CampaignMember();member.setId(3L);member.setCampaignId(1L);member.setCompanyId("a");member.setEmail("sri@example.invalid");
  delivery=new CampaignDelivery();delivery.setId(4L);delivery.setRunId(2L);delivery.setMemberId(3L);delivery.setCompanyId("a");delivery.setTarget(member.getEmail());delivery.setAvailableAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));
  when(deliveries.locked(4L)).thenReturn(Optional.of(delivery));when(runs.findById(2L)).thenReturn(Optional.of(run));when(members.findById(3L)).thenReturn(Optional.of(member));when(campaigns.findById(1L)).thenReturn(Optional.of(campaign));when(deliveries.countByRunIdAndStatus(anyLong(),anyString())).thenAnswer(i->delivery.getStatus().equals(i.getArgument(1))?1L:0L);
 }
 @Test void sandboxEvidenceDoesNotIncreaseActualSendCountOrRepeatOnRetry(){Map<String,Object> receipt=new HashMap<>();receipt.put("status","SANDBOX_VALIDATED");receipt.put("deliveryId",91L);when(integration.send(anyMap(),anyString())).thenReturn(receipt);runner.execute(4);runner.execute(4);assertEquals("SANDBOX_VALIDATED",delivery.getStatus());assertEquals("SANDBOX_VALIDATED",run.getStatus());assertEquals(0,campaign.getSentCount());assertEquals(91L,delivery.getDeliveryId());verify(integration,times(1)).send(anyMap(),eq("campaign:2:4"));}
 @Test void confirmedTransportSendIncrementsCountOnce(){when(integration.send(anyMap(),anyString())).thenReturn(Collections.singletonMap("status","SENT"));runner.execute(4);runner.execute(4);assertEquals(1,campaign.getSentCount());assertEquals("COMPLETED",run.getStatus());verify(integration,times(1)).send(anyMap(),eq("campaign:2:4"));}
 @Test void uncertainReceiptRequiresReviewWithoutResending(){when(integration.send(anyMap(),anyString())).thenReturn(Collections.singletonMap("status","UNKNOWN"));runner.execute(4);runner.execute(4);assertEquals("UNKNOWN",delivery.getStatus());assertEquals("REVIEW_REQUIRED",run.getStatus());verify(integration,times(1)).send(anyMap(),anyString());}
 @Test void unsubscribeAndTenantMismatchSkipBeforeNetwork(){member.setStatus("UNSUBSCRIBED");runner.execute(4);assertEquals("SKIPPED",delivery.getStatus());assertEquals("SKIPPED",run.getStatus());verifyNoInteractions(integration);delivery.setStatus("PENDING");member.setStatus("ACTIVE");member.setCompanyId("b");runner.execute(4);assertEquals("SKIPPED",delivery.getStatus());verifyNoInteractions(integration);}
 @Test void pausedCampaignWaitsAndTransientRetriesKeepSameDeliveryKey(){campaign.setStatus(Campaign.CampaignStatus.PAUSED);runner.execute(4);assertEquals("PENDING",delivery.getStatus());verifyNoInteractions(integration);campaign.setStatus(Campaign.CampaignStatus.ACTIVE);when(integration.send(anyMap(),anyString())).thenThrow(new IllegalStateException("offline"));for(int i=0;i<3;i++){delivery.setAvailableAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));runner.execute(4);}assertEquals("FAILED",delivery.getStatus());assertEquals("COMPLETED_WITH_ERRORS",run.getStatus());verify(integration,times(3)).send(anyMap(),eq("campaign:2:4"));}
}
