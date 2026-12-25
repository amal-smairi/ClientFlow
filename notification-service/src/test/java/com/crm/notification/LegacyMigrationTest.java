package com.crm.notification;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class LegacyMigrationTest {
    @Test void additiveMigrationPreservesExistingRowsAndIds(){
        DriverManagerDataSource data=new DriverManagerDataSource("jdbc:h2:mem:legacy_"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa","");
        JdbcTemplate jdbc=new JdbcTemplate(data);
        jdbc.execute("CREATE TABLE notifications(id BIGINT AUTO_INCREMENT PRIMARY KEY,type VARCHAR(20) NOT NULL,title VARCHAR(200) NOT NULL,message TEXT,recipient_email VARCHAR(255),recipient_phone VARCHAR(255),recipient_user_id BIGINT,status VARCHAR(20),source VARCHAR(255),reference_type VARCHAR(255),reference_id BIGINT,sent_at TIMESTAMP,read_at TIMESTAMP,retry_count INTEGER,error_message TEXT,is_deleted BOOLEAN DEFAULT FALSE,deleted_at TIMESTAMP,updated_at TIMESTAMP,created_at TIMESTAMP)");
        jdbc.update("INSERT INTO notifications(id,type,title,message,recipient_user_id,status) VALUES(41,'IN_APP','Existing reminder','Preserve me',7,'SENT')");

        Flyway.configure().dataSource(data).baselineOnMigrate(true).baselineVersion("0").load().migrate();
        assertEquals("Preserve me",jdbc.queryForObject("SELECT message FROM notifications WHERE id=41",String.class));
        assertEquals(0L,jdbc.queryForObject("SELECT version FROM notifications WHERE id=41",Long.class));
        assertNull(jdbc.queryForObject("SELECT company_id FROM notifications WHERE id=41",String.class));
        assertEquals(7L,jdbc.queryForObject("SELECT recipient_user_id FROM notifications WHERE id=41",Long.class));

    }
}
