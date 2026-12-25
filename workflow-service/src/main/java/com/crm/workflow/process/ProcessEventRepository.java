package com.crm.workflow.process;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface ProcessEventRepository extends JpaRepository<ProcessEvent,Long> {List<ProcessEvent> findTop200ByInstanceIdAndCompanyIdOrderByCreatedAtDesc(Long id,String companyId);}
