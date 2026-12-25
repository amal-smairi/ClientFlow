package com.crm.auth.repository;
import java.util.Optional;
import javax.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import com.crm.auth.entity.AuthBootstrapGuard;
public interface AuthBootstrapGuardRepository extends JpaRepository<AuthBootstrapGuard,Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from AuthBootstrapGuard g where g.id=1")
    Optional<AuthBootstrapGuard> lockBootstrap();
}
