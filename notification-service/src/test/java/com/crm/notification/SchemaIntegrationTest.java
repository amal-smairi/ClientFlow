package com.crm.notification;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import static org.junit.jupiter.api.Assertions.*;
@DataJpaTest(properties={"spring.datasource.url=jdbc:h2:mem:notification_schema;MODE=MySQL;DB_CLOSE_DELAY=-1", "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=", "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect", "spring.jpa.hibernate.ddl-auto=validate", "eureka.client.enabled=false", "spring.flyway.enabled=true"})
@AutoConfigureTestDatabase(replace=AutoConfigureTestDatabase.Replace.NONE)
class SchemaIntegrationTest {
    @org.springframework.beans.factory.annotation.Autowired com.crm.notification.repository.NotificationRepository notifications;
    @Test void migrationAndRepositoryKeepCompanyBoundaries(){com.crm.notification.entity.Notification value=new com.crm.notification.entity.Notification();value.setCompanyId("company-a");value.setRecipientUserId(7L);value.setType(com.crm.notification.entity.Notification.NotificationType.IN_APP);value.setTitle("Reminder");notifications.saveAndFlush(value);assertEquals(1,notifications.findByCompanyIdAndRecipientUserIdAndIsDeletedFalseOrderByCreatedAtDesc("company-a",7L).size());assertTrue(notifications.findByCompanyIdAndRecipientUserIdAndIsDeletedFalseOrderByCreatedAtDesc("company-b",7L).isEmpty());}

}
