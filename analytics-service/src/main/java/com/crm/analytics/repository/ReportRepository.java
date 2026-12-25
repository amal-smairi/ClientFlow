package com.crm.analytics.repository;
import com.crm.analytics.entity.Report;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.*;
import java.util.*;
public interface ReportRepository extends JpaRepository<Report,Long> {
 Optional<Report> findByIdAndCompanyIdAndIsDeletedFalse(Long id,String companyId);
 Page<Report> findByCompanyIdAndIsDeletedFalseAndNameContainingIgnoreCase(String companyId,String search,Pageable pageable);
}
