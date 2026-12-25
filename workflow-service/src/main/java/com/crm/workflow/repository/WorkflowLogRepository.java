package com.crm.workflow.repository;
import com.crm.workflow.entity.WorkflowLog;
import org.springframework.data.jpa.repository.*;
import javax.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.*;
public interface WorkflowLogRepository extends JpaRepository<WorkflowLog, Long> {
    List<WorkflowLog> findByCompanyIdAndEventIdOrderById(String companyId,String eventId);
    Optional<WorkflowLog> findByCompanyIdAndEventIdAndRuleId(String companyId, String eventId, Long ruleId);
    Optional<WorkflowLog> findByIdAndCompanyId(Long id, String companyId);
    List<WorkflowLog> findTop100ByCompanyIdOrderByCreatedAtDesc(String companyId);
    List<WorkflowLog> findByCompanyIdAndRuleIdOrderByCreatedAtDesc(String companyId, Long ruleId);
    List<WorkflowLog> findByCompanyIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(String companyId, String entityType, Long entityId);
    @Modifying
    @Query(value="UPDATE workflow_logs SET status='SKIPPED', output_data='Cancelled because the rule was disabled', version=COALESCE(version,0)+1 WHERE company_id=:company AND rule_id=:rule AND status IN ('PENDING','RETRYING')",nativeQuery=true)
    int cancelPending(@org.springframework.data.repository.query.Param("company") String company,@org.springframework.data.repository.query.Param("rule") Long rule);
    @Query("select w.id from WorkflowLog w where ((w.status in ('PENDING','RETRYING') and w.availableAt <= :now) or (w.status = 'RUNNING' and w.lockedAt < :stale)) order by w.availableAt")
    List<Long> findDue(@org.springframework.data.repository.query.Param("now") LocalDateTime now, @org.springframework.data.repository.query.Param("stale") LocalDateTime stale, org.springframework.data.domain.Pageable pageable);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from WorkflowLog w where w.id = :id")
    Optional<WorkflowLog> findForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
}
