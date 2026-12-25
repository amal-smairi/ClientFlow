package com.crm.marketing;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class LegacyMigrationTest {
 @Test void additiveMigrationKeepsExistingIdsAndOrganization(){
  DriverManagerDataSource data=new DriverManagerDataSource("jdbc:h2:mem:legacy_"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa","");JdbcTemplate jdbc=new JdbcTemplate(data);
  jdbc.execute("CREATE TABLE IF NOT EXISTS campaigns (\n id BIGINT AUTO_INCREMENT PRIMARY KEY,name VARCHAR(200) NOT NULL,description VARCHAR(500),type VARCHAR(20),status VARCHAR(20),company_id VARCHAR(36),\n start_date DATETIME,end_date DATETIME,budget DOUBLE,goal VARCHAR(255),target_audience INTEGER,sent_count INTEGER,open_count INTEGER,click_count INTEGER,conversion_count INTEGER,bounce_rate DOUBLE,\n is_deleted BOOLEAN NOT NULL DEFAULT FALSE,deleted_at DATETIME,created_by BIGINT,created_at DATETIME,updated_at DATETIME\n)");
  jdbc.execute("CREATE TABLE IF NOT EXISTS email_templates (\n id BIGINT AUTO_INCREMENT PRIMARY KEY,name VARCHAR(200) NOT NULL,subject VARCHAR(200) NOT NULL,body TEXT,company_id VARCHAR(36),category VARCHAR(50),active BOOLEAN NOT NULL DEFAULT TRUE,created_by BIGINT,created_at DATETIME\n)");
  jdbc.execute("CREATE TABLE IF NOT EXISTS segments (\n id BIGINT AUTO_INCREMENT PRIMARY KEY,name VARCHAR(100) NOT NULL,description VARCHAR(300),criteria VARCHAR(500),company_id VARCHAR(36),member_count INTEGER,created_by BIGINT,created_at DATETIME\n)");
  jdbc.update("INSERT INTO campaigns(id,name,company_id,created_by) VALUES(41,'Existing campaign','a',7)");
  Flyway.configure().dataSource(data).locations("classpath:db/migration","classpath:db/common").baselineOnMigrate(true).baselineVersion("0").load().migrate();
  assertEquals("Existing campaign",jdbc.queryForObject("SELECT name FROM campaigns WHERE id=41",String.class));
  assertEquals("a",jdbc.queryForObject("SELECT company_id FROM campaigns WHERE id=41",String.class));
  assertEquals(0L,jdbc.queryForObject("SELECT version FROM campaigns WHERE id=41",Long.class));
 }
}
