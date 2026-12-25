package com.crm.marketing.repository;
import com.crm.marketing.entity.CampaignMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.*;
import java.util.*;
public interface CampaignMemberRepository extends JpaRepository<CampaignMember,Long> {
 Page<CampaignMember> findByCompanyIdAndCampaignId(String companyId,Long campaignId,Pageable pageable);
 Optional<CampaignMember> findByCompanyIdAndCampaignIdAndModuleAndRecordId(String companyId,Long campaignId,String module,Long recordId);
 Optional<CampaignMember> findByIdAndCompanyIdAndCampaignId(Long id,String companyId,Long campaignId);
 List<CampaignMember> findByCompanyIdAndCampaignIdAndStatus(String companyId,Long campaignId,String status);
 @org.springframework.data.jpa.repository.Modifying(clearAutomatically=true,flushAutomatically=true)
 @org.springframework.data.jpa.repository.Query("update CampaignMember m set m.status='UNSUBSCRIBED',m.updatedAt=CURRENT_TIMESTAMP,m.version=m.version+1 where m.companyId=:company and lower(m.email)=:email")
 int unsubscribeEmail(@org.springframework.data.repository.query.Param("company") String company,@org.springframework.data.repository.query.Param("email") String email);
 long countByCompanyIdAndCampaignId(String companyId,Long campaignId);
}
