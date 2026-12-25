package com.crm.workflow.repository;
import com.crm.workflow.entity.WorkflowRule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface WorkflowRuleRepository extends JpaRepository<WorkflowRule, Long> {
    List<WorkflowRule> findByCompanyIdAndIsDeletedFalseOrderByPriorityDesc(String companyId);
    Optional<WorkflowRule> findByIdAndCompanyIdAndIsDeletedFalse(Long id, String companyId);
    List<WorkflowRule> findByCompanyIdAndEntityTypeAndTriggerEventAndActiveTrueAndIsDeletedFalseOrderByPriorityDesc(String companyId, String entityType, String triggerEvent);
}
