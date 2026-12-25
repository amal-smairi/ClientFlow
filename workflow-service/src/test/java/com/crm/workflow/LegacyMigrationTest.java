package com.crm.workflow;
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
        jdbc.execute("CREATE TABLE workflow_rules(id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36),name VARCHAR(200) NOT NULL,entity_type VARCHAR(50) NOT NULL,trigger_event VARCHAR(50) NOT NULL,action_type VARCHAR(50) NOT NULL)");
        jdbc.execute("CREATE TABLE workflow_logs(id BIGINT AUTO_INCREMENT PRIMARY KEY,rule_id BIGINT,rule_name VARCHAR(100),entity_type VARCHAR(50),entity_id BIGINT,trigger_event VARCHAR(50),action_type VARCHAR(50),status VARCHAR(20),input_data TEXT,output_data TEXT,executed_at TIMESTAMP,created_at TIMESTAMP)");
        jdbc.execute("CREATE TABLE workflow_actions(id BIGINT AUTO_INCREMENT PRIMARY KEY,name VARCHAR(100),type VARCHAR(50))");
        jdbc.update("INSERT INTO workflow_rules(id,company_id,name,entity_type,trigger_event,action_type) VALUES(3,'company-a','Existing rule','LEAD','CREATED','SEND_NOTIFICATION')");
        jdbc.update("INSERT INTO workflow_logs(id,rule_id,status,input_data) VALUES(72,3,'SUCCESS','{\"legacy\":true}')");

        Flyway.configure().dataSource(data).baselineOnMigrate(true).baselineVersion("0").load().migrate();
        assertEquals("{\"legacy\":true}",jdbc.queryForObject("SELECT input_data FROM workflow_logs WHERE id=72",String.class));
        assertEquals("company-a",jdbc.queryForObject("SELECT company_id FROM workflow_logs WHERE id=72",String.class));
        assertEquals(0L,jdbc.queryForObject("SELECT version FROM workflow_logs WHERE id=72",Long.class));
        assertEquals("Existing rule",jdbc.queryForObject("SELECT name FROM workflow_rules WHERE id=3",String.class));

    }
}
