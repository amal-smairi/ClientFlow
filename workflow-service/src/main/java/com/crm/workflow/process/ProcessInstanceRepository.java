package com.crm.workflow.process;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import javax.persistence.LockModeType;
import java.util.*;
public interface ProcessInstanceRepository extends JpaRepository<ProcessInstance,Long> {
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select i from ProcessInstance i where i.id=:id") Optional<ProcessInstance> locked(@Param("id") long id);
 Optional<ProcessInstance> findByIdAndCompanyId(Long id,String companyId);
 Optional<ProcessInstance> findByCompanyIdAndDefinitionIdAndIdempotencyKey(String companyId,Long definitionId,String key);
 @Query("select i from ProcessInstance i where i.companyId=:company and (:admin=true or i.createdBy=:user or exists(select p.id from ProcessParticipant p where p.instanceId=i.id and p.userId=:user)) and (:mine=false or i.createdBy=:user) and (:active=false or i.status not in ('COMPLETED','APPROVED','REJECTED','CANCELLED')) and (:kind is null or i.kind=:kind) and i.module in :modules order by i.createdAt desc,i.id desc") Page<ProcessInstance> scoped(@Param("company") String company,@Param("user") long user,@Param("admin") boolean admin,@Param("kind") String kind,@Param("modules") Collection<String> modules,@Param("mine") boolean mine,@Param("active") boolean active,Pageable pageable);
}
