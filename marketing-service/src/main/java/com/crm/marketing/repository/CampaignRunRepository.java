package com.crm.marketing.repository;
import com.crm.marketing.entity.CampaignRun;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface CampaignRunRepository extends JpaRepository<CampaignRun,Long> {
 Optional<CampaignRun> findByCompanyIdAndCampaignIdAndIdempotencyKey(String companyId,Long campaignId,String key);
 Optional<CampaignRun> findByIdAndCompanyIdAndCampaignId(Long id,String companyId,Long campaignId);
 List<CampaignRun> findTop100ByCompanyIdAndCampaignIdOrderByCreatedAtDesc(String companyId,Long campaignId);
}
