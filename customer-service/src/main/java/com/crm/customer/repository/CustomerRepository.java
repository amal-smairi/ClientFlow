package com.crm.customer.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.crm.customer.entity.Customer;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    List<Customer> findByCompanyId(String companyId);

    Optional<Customer> findByEmailAndCompanyId(String email, String companyId);

    List<Customer> findByCompanyIdAndStatus(String companyId, Customer.CustomerStatus status);

    List<Customer> findByCompanyIdAndCompanyContainingIgnoreCase(String companyId, String company);

    @org.springframework.data.jpa.repository.Query("select c from Customer c where c.companyId=:companyId and (lower(c.firstName) like lower(concat('%',:firstName,'%')) or lower(c.lastName) like lower(concat('%',:lastName,'%')))")
    List<Customer> findByCompanyIdAndFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCase(
        @org.springframework.data.repository.query.Param("companyId") String companyId,
        @org.springframework.data.repository.query.Param("firstName") String firstName,
        @org.springframework.data.repository.query.Param("lastName") String lastName);
}
