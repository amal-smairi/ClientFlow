package com.crm.workflow.process;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface ProcessVersionRepository extends JpaRepository<ProcessVersion,Long> {
 Optional<ProcessVersion> findByDefinitionIdAndVersionNumberAndCompanyId(Long id,int version,String companyId);
 List<ProcessVersion> findByDefinitionIdAndCompanyIdOrderByVersionNumberDesc(Long id,String companyId);
}
