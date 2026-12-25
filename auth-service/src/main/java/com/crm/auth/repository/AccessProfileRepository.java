package com.crm.auth.repository;
import java.util.*;
import com.crm.auth.entity.AccessProfile;
import org.springframework.data.jpa.repository.JpaRepository;
public interface AccessProfileRepository extends JpaRepository<AccessProfile,Long>{List<AccessProfile> findByCompanyIdAndIsDeletedFalseOrderByName(String companyId);}
