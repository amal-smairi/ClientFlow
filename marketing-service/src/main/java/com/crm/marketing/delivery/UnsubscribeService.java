package com.crm.marketing.delivery;
import com.crm.marketing.entity.*;
import com.crm.marketing.repository.*;
import com.crm.common.api.ApiException;
import com.crm.common.events.DomainEvents;
import com.crm.common.security.SystemDelegation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Token, repository and delegated audit services are injected managed collaborators.")
public class UnsubscribeService {
 private final UnsubscribeTokens tokens;private final CampaignMemberRepository members;private final CampaignRepository campaigns;private final CampaignSuppressionRepository suppressions;private final SystemDelegation delegation;private final DomainEvents events;
 public UnsubscribeService(UnsubscribeTokens tokens,CampaignMemberRepository members,CampaignRepository campaigns,CampaignSuppressionRepository suppressions,SystemDelegation delegation,DomainEvents events){this.tokens=tokens;this.members=members;this.campaigns=campaigns;this.suppressions=suppressions;this.delegation=delegation;this.events=events;}
 @Transactional(readOnly=true) public Map<String,Object> preview(String token){UnsubscribeTokens.Claims c=tokens.verify(token);CampaignMember m=member(c);Campaign campaign=campaigns.findById(c.campaignId).orElseThrow(ApiException::notFound);if(!c.companyId.equals(campaign.getCompanyId()))throw ApiException.notFound();Map<String,Object> result=new LinkedHashMap<>();result.put("campaignName",campaign.getName());result.put("status",m.getStatus());result.put("canUnsubscribe",!"UNSUBSCRIBED".equals(m.getStatus()));Optional<CampaignSuppression> s=suppressions.findByCompanyIdAndEmail(c.companyId,m.getEmail().toLowerCase(Locale.ROOT));result.put("globalSuppressionStatus",s.isPresent()?s.get().getStatus():"NOT_REQUESTED");return result;}
 @Transactional public long unsubscribe(String token){UnsubscribeTokens.Claims c=tokens.verify(token);CampaignMember m=member(c);String email=m.getEmail().toLowerCase(Locale.ROOT);CampaignSuppression suppression=suppressions.findByCompanyIdAndEmail(c.companyId,email).orElseGet(CampaignSuppression::new);if(suppression.getId()==null){suppression.setCompanyId(c.companyId);suppression.setEmail(email);suppressions.saveAndFlush(suppression);}members.unsubscribeEmail(c.companyId,email);delegation.run(c.companyId,()->events.publish("campaigns",c.campaignId,"MEMBER_UNSUBSCRIBED",Collections.singletonMap("memberId",c.memberId)));return suppression.getId();}
 private CampaignMember member(UnsubscribeTokens.Claims c){return members.findByIdAndCompanyIdAndCampaignId(c.memberId,c.companyId,c.campaignId).orElseThrow(ApiException::notFound);}
}
