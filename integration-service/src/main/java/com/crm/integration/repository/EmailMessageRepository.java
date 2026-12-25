package com.crm.integration.repository;
import com.crm.integration.entity.EmailMessage;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import javax.persistence.LockModeType;
import java.time.*;
import java.util.*;
public interface EmailMessageRepository extends JpaRepository<EmailMessage,Long> {
 Optional<EmailMessage> findByCompanyIdAndIdempotencyKey(String companyId,String key);
 Optional<EmailMessage> findByIdAndCompanyId(Long id,String companyId);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select m from EmailMessage m where m.id=:id") Optional<EmailMessage> locked(@Param("id") long id);
 @Query("select m.id from EmailMessage m where m.status in ('QUEUED','SCHEDULED') and m.availableAt<=:now order by m.id") List<Long> due(@Param("now") LocalDateTime now,Pageable pageable);
 @Query("select m from EmailMessage m where m.companyId=:company and (:admin=true or m.ownerUserId=:owner) and (:module is null or m.referenceModule=:module) and (:record is null or m.referenceId=:record)") Page<EmailMessage> scoped(@Param("company") String company,@Param("admin") boolean admin,@Param("owner") long owner,@Param("module") String module,@Param("record") Long record,Pageable pageable);
}
