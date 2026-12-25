package com.crm.analytics;
import com.crm.analytics.entity.Report;
import com.crm.analytics.repository.ReportRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.data.domain.PageRequest;
import static org.junit.jupiter.api.Assertions.*;
@DataJpaTest(properties={"spring.datasource.url=jdbc:h2:mem:reports;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","spring.jpa.database-platform=org.hibernate.dialect.H2Dialect","spring.jpa.hibernate.ddl-auto=validate","spring.jpa.show-sql=false","eureka.client.enabled=false","crm.outbox.enabled=false"})
@AutoConfigureTestDatabase(replace=AutoConfigureTestDatabase.Replace.NONE)
class SchemaIntegrationTest {
 @Autowired ReportRepository reports;
 @Test void reportSchemaAndScopedPagesPreserveDefinition(){Report report=new Report();report.setCompanyId("a");report.setName("Leads");report.setData("{\"module\":\"leads\"}");reports.saveAndFlush(report);assertNotNull(report.getVersion());assertTrue(reports.findByIdAndCompanyIdAndIsDeletedFalse(report.getId(),"a").isPresent());assertFalse(reports.findByIdAndCompanyIdAndIsDeletedFalse(report.getId(),"b").isPresent());assertEquals(1,reports.findByCompanyIdAndIsDeletedFalseAndNameContainingIgnoreCase("a","",PageRequest.of(0,25)).getTotalElements());assertEquals("{\"module\":\"leads\"}",reports.getById(report.getId()).getData());}
}
