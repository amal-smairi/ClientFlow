package com.crm.auth.repository;
import java.util.*;
import com.crm.auth.entity.OrganizationRole;
import org.springframework.data.jpa.repository.JpaRepository;
public interface OrganizationRoleRepository extends JpaRepository<OrganizationRole,Long>{List<OrganizationRole> findByCompanyIdAndIsDeletedFalseOrderByName(String companyId);}
