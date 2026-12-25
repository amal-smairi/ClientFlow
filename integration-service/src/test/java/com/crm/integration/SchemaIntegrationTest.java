package com.crm.integration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import static org.junit.jupiter.api.Assertions.*;
@DataJpaTest(properties={"spring.datasource.url=jdbc:h2:mem:integration_schema;MODE=MySQL;DB_CLOSE_DELAY=-1", "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=", "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect", "spring.jpa.hibernate.ddl-auto=validate", "eureka.client.enabled=false", "spring.flyway.enabled=true"})
@AutoConfigureTestDatabase(replace=AutoConfigureTestDatabase.Replace.NONE)
class SchemaIntegrationTest {
    @org.springframework.beans.factory.annotation.Autowired com.crm.integration.repository.ConnectionRepository connections;
    @Test void migrationAndRepositoryKeepCompanyBoundaries(){com.crm.integration.entity.IntegrationConnection connection=new com.crm.integration.entity.IntegrationConnection();connection.setCompanyId("company-a");connection.setProvider("SMTP");connections.saveAndFlush(connection);assertTrue(connections.findByCompanyIdAndProvider("company-a","SMTP").isPresent());assertFalse(connections.findByCompanyIdAndProvider("company-b","SMTP").isPresent());}

}
