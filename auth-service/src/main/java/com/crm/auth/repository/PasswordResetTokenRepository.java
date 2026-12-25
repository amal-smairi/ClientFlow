package com.crm.auth.repository;
import java.util.List;
import java.util.Optional;
import javax.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import com.crm.auth.entity.PasswordResetToken;
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from PasswordResetToken t where t.tokenHash=:hash")
    Optional<PasswordResetToken> findForConsumption(@Param("hash") String hash);
    List<PasswordResetToken> findByUserIdAndUsedAtIsNull(Long userId);
}
