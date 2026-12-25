package com.crm.integration.repository;
import com.crm.integration.entity.IntegrationConnection;
import org.springframework.data.jpa.repository.*;
import java.util.*;
public interface ConnectionRepository extends JpaRepository<IntegrationConnection,Long> {
    @Modifying(clearAutomatically=true)
    @Query("update IntegrationConnection c set c.state=:state,c.lastTestedAt=:now,c.lastError=:error,c.version=coalesce(c.version,0)+1 where c.id=:id and c.mode=:mode and c.enabled=true")
    int deliveryState(@org.springframework.data.repository.query.Param("id") Long id,@org.springframework.data.repository.query.Param("mode") String mode,@org.springframework.data.repository.query.Param("state") String state,@org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now,@org.springframework.data.repository.query.Param("error") String error);
    Optional<IntegrationConnection> findByCompanyIdAndProvider(String companyId,String provider);
    List<IntegrationConnection> findByCompanyIdOrderByProvider(String companyId);
}
