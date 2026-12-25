package com.crm.auth.repository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.crm.auth.entity.AuthMailOutbox;
public interface AuthMailOutboxRepository extends JpaRepository<AuthMailOutbox,Long> {
    @org.springframework.data.jpa.repository.Lock(javax.persistence.LockModeType.PESSIMISTIC_WRITE)
    List<AuthMailOutbox> findTop20ByStatusAndNextAttemptAtLessThanEqualOrderById(String status,LocalDateTime now);
    long countByCompanyIdAndStatus(String companyId,String status);
}
