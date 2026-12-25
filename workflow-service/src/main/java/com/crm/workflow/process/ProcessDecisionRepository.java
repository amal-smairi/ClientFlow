package com.crm.workflow.process;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface ProcessDecisionRepository extends JpaRepository<ProcessDecision,Long> {
 boolean existsByInstanceIdAndStageKeyAndUserId(Long instanceId,String stageKey,Long userId);
 long countByInstanceIdAndStageKeyAndDecision(Long instanceId,String stageKey,String decision);
 List<ProcessDecision> findByInstanceIdOrderByCreatedAtAsc(Long instanceId);
}
