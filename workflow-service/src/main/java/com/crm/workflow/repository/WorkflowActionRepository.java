package com.crm.workflow.repository;
import com.crm.workflow.entity.WorkflowAction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface WorkflowActionRepository extends JpaRepository<WorkflowAction, Long> {
    List<WorkflowAction> findByCompanyId(String companyId);
    Optional<WorkflowAction> findByIdAndCompanyId(Long id, String companyId);
}
