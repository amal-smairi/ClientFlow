package com.crm.marketing.repository;
import com.crm.marketing.entity.CampaignDelivery;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import javax.persistence.LockModeType;
import java.time.*;
import java.util.*;
public interface CampaignDeliveryRepository extends JpaRepository<CampaignDelivery,Long> {
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select d from CampaignDelivery d where d.id=:id") Optional<CampaignDelivery> locked(@Param("id") long id);
 @Query("select d.id from CampaignDelivery d where d.status='PENDING' and d.availableAt<=:now order by d.id") List<Long> due(@Param("now") LocalDateTime now,Pageable pageable);
 List<CampaignDelivery> findByRunIdAndCompanyIdOrderById(Long runId,String companyId);
 long countByRunIdAndStatus(Long runId,String status);
}
