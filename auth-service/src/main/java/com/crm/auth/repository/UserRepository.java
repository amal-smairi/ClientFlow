package com.crm.auth.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.crm.auth.entity.User;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmail(String email);

    @org.springframework.data.jpa.repository.Query("SELECT u FROM User u WHERE LOWER(u.username)=LOWER(:username) OR LOWER(u.email)=LOWER(:email)")
    Optional<User> findByUsernameOrEmail(@org.springframework.data.repository.query.Param("username") String username, @org.springframework.data.repository.query.Param("email") String email);

    List<User> findByCompanyName(String companyName);

    List<User> findByCompanyId(String companyId);

    @org.springframework.data.jpa.repository.Query("SELECT u FROM User u LEFT JOIN FETCH u.roles r LEFT JOIN FETCH r.permissions WHERE LOWER(u.username) = LOWER(:usernameOrEmail) OR LOWER(u.email) = LOWER(:usernameOrEmail)")
    Optional<User> findUserWithRolesAndPermissions(
            @org.springframework.data.repository.query.Param("usernameOrEmail") String usernameOrEmail);
}
