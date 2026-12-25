package com.crm.workflow;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import static org.junit.jupiter.api.Assertions.*;
@DataJpaTest(properties={"spring.datasource.url=jdbc:h2:mem:workflow_schema;MODE=MySQL;DB_CLOSE_DELAY=-1", "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=", "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect", "spring.jpa.hibernate.ddl-auto=validate", "eureka.client.enabled=false", "spring.flyway.enabled=true"})
@AutoConfigureTestDatabase(replace=AutoConfigureTestDatabase.Replace.NONE)
class SchemaIntegrationTest {
    @org.springframework.beans.factory.annotation.Autowired com.crm.workflow.repository.WorkflowRuleRepository rules;
    @Test void migrationAndRepositoryKeepCompanyBoundaries(){com.crm.workflow.entity.WorkflowRule rule=new com.crm.workflow.entity.WorkflowRule();rule.setCompanyId("company-a");rule.setName("Example");rule.setEntityType("LEAD");rule.setTriggerEvent("CREATED");rule.setActionType("SEND_NOTIFICATION");rules.saveAndFlush(rule);assertEquals(1,rules.findByCompanyIdAndIsDeletedFalseOrderByPriorityDesc("company-a").size());assertTrue(rules.findByCompanyIdAndIsDeletedFalseOrderByPriorityDesc("company-b").isEmpty());}

}
