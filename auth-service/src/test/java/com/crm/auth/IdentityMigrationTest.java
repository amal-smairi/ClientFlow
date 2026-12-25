package com.crm.auth;
import static org.assertj.core.api.Assertions.*;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
class IdentityMigrationTest {
    @Test void legacyUsersSurviveAdditiveMigration() throws Exception {
        String url="jdbc:h2:mem:legacy-auth;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE";
        try(Connection connection=DriverManager.getConnection(url,"sa","");Statement sql=connection.createStatement()) {
            sql.execute("CREATE TABLE users(id BIGINT PRIMARY KEY,username VARCHAR(50),email VARCHAR(100),password VARCHAR(255),company_id VARCHAR(36))");
            sql.execute("INSERT INTO users VALUES(42,'legacy','legacy@example.test','existing-hash','legacy-company')");
        }
        Flyway.configure().dataSource(url,"sa","").baselineOnMigrate(true).baselineVersion("0").load().migrate();
        try(Connection connection=DriverManager.getConnection(url,"sa","");Statement sql=connection.createStatement();
                ResultSet result=sql.executeQuery("SELECT id,email,password,token_version,row_version,profile_id,organization_role_id FROM users")) {
            assertThat(result.next()).isTrue();assertThat(result.getLong("id")).isEqualTo(42);
            assertThat(result.getString("email")).isEqualTo("legacy@example.test");
            assertThat(result.getString("password")).isEqualTo("existing-hash");
            assertThat(result.getLong("token_version")).isZero();assertThat(result.getLong("row_version")).isZero();
            assertThat(result.getObject("profile_id")).isNull();assertThat(result.getObject("organization_role_id")).isNull();
            assertThat(result.next()).isFalse();
        }
    }
}
