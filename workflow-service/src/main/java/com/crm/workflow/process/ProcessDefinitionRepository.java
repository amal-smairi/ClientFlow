package com.crm.workflow.process;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import javax.persistence.LockModeType;
import java.util.*;
public interface ProcessDefinitionRepository extends JpaRepository<ProcessDefinition,Long> {
 Optional<ProcessDefinition> findByIdAndCompanyIdAndDeletedFalse(Long id,String companyId);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select d from ProcessDefinition d where d.id=:id and d.companyId=:company and d.deleted=false") Optional<ProcessDefinition> locked(@Param("id") long id,@Param("company") String company);
 @Query("select d from ProcessDefinition d where d.companyId=:company and d.deleted=false and (:kind is null or d.kind=:kind) and (:admin=true or d.status='PUBLISHED') and d.module in :modules order by d.createdAt desc")
 Page<ProcessDefinition> scoped(@Param("company") String company,@Param("kind") String kind,@Param("admin") boolean admin,@Param("modules") Collection<String> modules,Pageable pageable);
}
