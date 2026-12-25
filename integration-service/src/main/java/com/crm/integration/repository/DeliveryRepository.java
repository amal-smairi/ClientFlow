package com.crm.integration.repository;
import com.crm.integration.entity.DeliveryReceipt;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface DeliveryRepository extends JpaRepository<DeliveryReceipt,Long> {
    Optional<DeliveryReceipt> findByCompanyIdAndIdempotencyKey(String companyId,String key);
    List<DeliveryReceipt> findTop100ByCompanyIdOrderByCreatedAtDesc(String companyId);
}
