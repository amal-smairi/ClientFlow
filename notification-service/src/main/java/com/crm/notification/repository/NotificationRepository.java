package com.crm.notification.repository;
import com.crm.notification.entity.Notification;
import org.springframework.data.jpa.repository.*;
import java.util.*;
public interface NotificationRepository extends JpaRepository<Notification,Long> {
    List<Notification> findByCompanyIdAndRecipientUserIdAndIsDeletedFalseOrderByCreatedAtDesc(String company,Long user);
    List<Notification> findByCompanyIdAndRecipientUserIdAndTypeAndReadAtIsNullAndIsDeletedFalseOrderByCreatedAtDesc(String company,Long user,Notification.NotificationType type);
    long countByCompanyIdAndRecipientUserIdAndTypeAndReadAtIsNullAndIsDeletedFalse(String company,Long user,Notification.NotificationType type);
    Optional<Notification> findByIdAndCompanyIdAndIsDeletedFalse(Long id,String company);
    long countByCompanyIdIsNullAndRecipientUserIdIn(Collection<Long> recipients);
    @Modifying @Query("update Notification n set n.companyId=:company where n.companyId is null and n.recipientUserId in :recipients")
    int scopeLegacy(@org.springframework.data.repository.query.Param("company") String company,@org.springframework.data.repository.query.Param("recipients") Collection<Long> recipients);
    Optional<Notification> findByCompanyIdAndIdempotencyKey(String company,String key);
}
