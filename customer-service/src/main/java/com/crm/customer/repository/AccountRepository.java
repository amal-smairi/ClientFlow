package com.crm.customer.repository;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.crm.customer.entity.Account;
public interface AccountRepository extends JpaRepository<Account,Long> {
 List<Account> findByCompanyIdAndNameAndIsDeletedFalse(String companyId,String name);
}
