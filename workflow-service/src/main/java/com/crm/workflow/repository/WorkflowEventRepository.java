package com.crm.workflow.repository;
import com.crm.workflow.entity.WorkflowEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface WorkflowEventRepository extends JpaRepository<WorkflowEvent,Long> {
    Optional<WorkflowEvent> findByCompanyIdAndEventId(String companyId,String eventId);
}
