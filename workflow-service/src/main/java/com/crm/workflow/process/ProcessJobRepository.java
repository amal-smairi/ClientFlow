package com.crm.workflow.process;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import javax.persistence.LockModeType;
import java.time.*;
import java.util.*;
public interface ProcessJobRepository extends JpaRepository<ProcessJob,Long> {
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select j from ProcessJob j where j.id=:id") Optional<ProcessJob> locked(@Param("id") long id);
 @Query("select j.id from ProcessJob j where j.status='PENDING' and j.availableAt<=:now order by j.id") List<Long> due(@Param("now") LocalDateTime now,Pageable pageable);
 List<ProcessJob> findByInstanceIdOrderBySequenceAscStepIndexAsc(Long instanceId);
 List<ProcessJob> findByInstanceIdAndSequenceOrderByStepIndexAsc(Long instanceId,int sequence);
 @Modifying(clearAutomatically=true,flushAutomatically=true) @Query("update ProcessJob j set j.status='CANCELLED',j.version=j.version+1 where j.instanceId=:id and j.status in ('PENDING','WAITING','FAILED')") int cancel(@Param("id") long instanceId);
}
