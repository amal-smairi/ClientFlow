package com.crm.analytics;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class LegacyMigrationTest {
 @Test void additiveMigrationKeepsExistingIdsAndOrganization(){
  DriverManagerDataSource data=new DriverManagerDataSource("jdbc:h2:mem:legacy_"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa","");JdbcTemplate jdbc=new JdbcTemplate(data);
  jdbc.execute("CREATE TABLE reports(id BIGINT AUTO_INCREMENT PRIMARY KEY,name VARCHAR(200) NOT NULL,type VARCHAR(50),description TEXT,data JSON,created_by BIGINT,created_at DATETIME,company_id VARCHAR(50))");
  jdbc.update("INSERT INTO reports(id,name,company_id,created_by) VALUES(41,'Existing report','a',7)");
  jdbc.update("UPDATE reports SET data='{\"module\":\"leads\"}' FORMAT JSON WHERE id=41");
  Flyway.configure().dataSource(data).locations("classpath:db/migration","classpath:db/common").baselineOnMigrate(true).baselineVersion("0").load().migrate();
  assertEquals("Existing report",jdbc.queryForObject("SELECT name FROM reports WHERE id=41",String.class));
  assertEquals("a",jdbc.queryForObject("SELECT company_id FROM reports WHERE id=41",String.class));
  assertEquals("{\"module\":\"leads\"}",jdbc.queryForObject("SELECT data FROM reports WHERE id=41",String.class));
  assertEquals(0L,jdbc.queryForObject("SELECT version FROM reports WHERE id=41",Long.class));
 }
}
