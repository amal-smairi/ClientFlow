package com.crm.support;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class LegacyMigrationTest {
 @Test void additiveMigrationKeepsExistingIdsAndOrganization(){
  DriverManagerDataSource data=new DriverManagerDataSource("jdbc:h2:mem:legacy_"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa","");JdbcTemplate jdbc=new JdbcTemplate(data);
  jdbc.execute("CREATE TABLE IF NOT EXISTS tickets (\n id BIGINT AUTO_INCREMENT PRIMARY KEY,subject VARCHAR(200) NOT NULL,description TEXT,status VARCHAR(20),priority VARCHAR(20),category VARCHAR(50),customer_id BIGINT,assigned_to BIGINT,created_by BIGINT,company_id VARCHAR(36),\n created_at DATETIME,updated_at DATETIME,resolved_at DATETIME,sla_deadline DATETIME,resolution_time BIGINT,first_response_time DATETIME,\n is_deleted BOOLEAN NOT NULL DEFAULT FALSE,deleted_at DATETIME\n)");
  jdbc.execute("CREATE TABLE IF NOT EXISTS ticket_responses (\n id BIGINT AUTO_INCREMENT PRIMARY KEY,message TEXT NOT NULL,responded_by BIGINT,responder_type VARCHAR(20),company_id VARCHAR(36),ticket_id BIGINT,created_at DATETIME,\n CONSTRAINT fk_ticket_response FOREIGN KEY(ticket_id) REFERENCES tickets(id)\n)");
  jdbc.update("INSERT INTO tickets(id,subject,company_id,created_by) VALUES(41,'Existing case','a',7)");
  jdbc.update("INSERT INTO ticket_responses(id,message,ticket_id) VALUES(51,'Existing response',41)");
  Flyway.configure().dataSource(data).locations("classpath:db/migration","classpath:db/common").baselineOnMigrate(true).baselineVersion("0").load().migrate();
  assertEquals("Existing case",jdbc.queryForObject("SELECT subject FROM tickets WHERE id=41",String.class));
  assertEquals("a",jdbc.queryForObject("SELECT company_id FROM tickets WHERE id=41",String.class));
  assertEquals(0L,jdbc.queryForObject("SELECT version FROM tickets WHERE id=41",Long.class));
  assertEquals("a",jdbc.queryForObject("SELECT company_id FROM ticket_responses WHERE id=51",String.class));
  assertEquals("Existing response",jdbc.queryForObject("SELECT message FROM ticket_responses WHERE id=51",String.class));
 }
}
