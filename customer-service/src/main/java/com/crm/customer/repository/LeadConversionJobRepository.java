package com.crm.customer.repository;
import java.util.Optional;
import javax.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import com.crm.customer.entity.LeadConversionJob;
public interface LeadConversionJobRepository extends JpaRepository<LeadConversionJob,Long> {
 Optional<LeadConversionJob> findByCompanyIdAndLeadId(String companyId,Long leadId);
 Optional<LeadConversionJob> findByCompanyIdAndIdempotencyKey(String companyId,String key);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select j from LeadConversionJob j where j.id=:id")
 Optional<LeadConversionJob> findLocked(@Param("id") Long id);
}
