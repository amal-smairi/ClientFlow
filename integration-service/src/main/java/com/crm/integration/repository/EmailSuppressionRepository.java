package com.crm.integration.repository;
import com.crm.integration.entity.EmailSuppression;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface EmailSuppressionRepository extends JpaRepository<EmailSuppression,Long> {
 boolean existsByCompanyIdAndEmailIn(String companyId,Collection<String> email);
 Optional<EmailSuppression> findByCompanyIdAndEmail(String companyId,String email);
 List<EmailSuppression> findTop100ByCompanyIdOrderByCreatedAtDesc(String companyId);
 Optional<EmailSuppression> findByIdAndCompanyId(Long id,String companyId);
}
