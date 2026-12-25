package com.crm.marketing.repository;
import com.crm.marketing.entity.CampaignSuppression;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import javax.persistence.LockModeType;
import java.time.*;
import java.util.*;
public interface CampaignSuppressionRepository extends JpaRepository<CampaignSuppression,Long> {
 Optional<CampaignSuppression> findByCompanyIdAndEmail(String companyId,String email);
 boolean existsByCompanyIdAndEmail(String companyId,String email);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select s from CampaignSuppression s where s.id=:id") Optional<CampaignSuppression> locked(@Param("id") long id);
 @Query("select s.id from CampaignSuppression s where s.status='PENDING' and s.availableAt<=:now order by s.id") List<Long> due(@Param("now") LocalDateTime now,Pageable pageable);
}
