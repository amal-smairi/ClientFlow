package com.crm.common.config;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class MySqlUtcDataSourceTest {
    private final BeanPostProcessor processor =
            MySqlUtcDataSourceConfiguration.crmMySqlUtcDataSource();

    @Test
    void forcesOnlyUtcDriverPropertiesWithoutOpeningConnections() {
        Properties defaults = new Properties();
        defaults.setProperty("cachePrepStmts", "true");
        Properties original = new Properties(defaults);
        original.setProperty("socketTimeout", "8000");
        original.setProperty("connectionTimeZone", "America/New_York");
        original.setProperty("forceConnectionTimeZoneToSession", "false");
        original.setProperty("preserveInstants", "true");
        Pool pool = new Pool();
        pool.setJdbcUrl("jdbc:mysql://localhost/crm?serverTimezone=Asia/Kolkata&useSSL=true");
        pool.setDataSourceProperties(original);
        String timezone = TimeZone.getDefault().getID();

        assertSame(pool, processor.postProcessBeforeInitialization(pool, "dataSource"));

        assertEquals("+00:00", pool.getDataSourceProperties().getProperty("connectionTimeZone"));
        assertEquals("true", pool.getDataSourceProperties().getProperty("forceConnectionTimeZoneToSession"));
        assertEquals("false", pool.getDataSourceProperties().getProperty("preserveInstants"));
        assertEquals("8000", pool.getDataSourceProperties().getProperty("socketTimeout"));
        assertEquals("true", pool.getDataSourceProperties().getProperty("cachePrepStmts"));
        assertEquals("America/New_York", original.getProperty("connectionTimeZone"));
        assertEquals("true", original.getProperty("preserveInstants"));
        assertEquals("jdbc:mysql://localhost/crm?serverTimezone=Asia/Kolkata&useSSL=true", pool.getJdbcUrl());
        assertEquals(timezone, TimeZone.getDefault().getID());
        assertEquals(0, pool.connectionCalls);
    }

    @Test
    void leavesH2AndNonDatasourceBeansUntouched() {
        Pool pool = new Pool();
        pool.setJdbcUrl("jdbc:h2:mem:utc-test;MODE=MySQL");
        Properties original = new Properties();
        original.setProperty("connectionTimeZone", "custom-h2-setting");
        pool.setDataSourceProperties(original);
        assertSame(pool, processor.postProcessBeforeInitialization(pool, "dataSource"));
        assertSame(original, pool.getDataSourceProperties());
        assertNull(original.getProperty("forceConnectionTimeZoneToSession"));
        assertNull(original.getProperty("preserveInstants"));
        Object ordinaryBean = new Object();
        assertSame(ordinaryBean, processor.postProcessBeforeInitialization(ordinaryBean, "other"));
        assertEquals(0, pool.connectionCalls);
    }

    @Test
    void appliesAfterPropertyBindingAndBeforePoolInitialization() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        MySqlUtcDataSourceConfiguration.class,
                        ConfigurationPropertiesAutoConfiguration.class))
                .withUserConfiguration(PoolConfiguration.class)
                .withPropertyValues("test.datasource.jdbc-url=jdbc:mysql+srv://crm.example/database")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    assertTrue(context.getBean(Pool.class).initializedWithUtc);
                    assertEquals(0, context.getBean(Pool.class).connectionCalls);
                });
    }

    @Test
    void rejectsUnsupportedMysqlPoolRatherThanPretendingUtcWasApplied() {
        DriverManagerDataSource unsupported = new DriverManagerDataSource();
        unsupported.setUrl("jdbc:mysql://localhost/crm");
        assertThrows(org.springframework.beans.factory.BeanInitializationException.class,
                () -> processor.postProcessBeforeInitialization(unsupported, "unsupported"));
    }

    @Configuration(proxyBeanMethods = false)
    static class PoolConfiguration {
        @Bean
        @ConfigurationProperties("test.datasource")
        Pool testPool() {
            return new Pool();
        }
    }

    public static final class Pool extends AbstractDataSource implements InitializingBean {
        private String jdbcUrl;
        private Properties properties;
        private int connectionCalls;
        private boolean initializedWithUtc;

        public String getJdbcUrl() { return jdbcUrl; }
        public void setJdbcUrl(String jdbcUrl) { this.jdbcUrl = jdbcUrl; }
        public Properties getDataSourceProperties() { return properties; }
        public void setDataSourceProperties(Properties properties) { this.properties = properties; }

        @Override
        public void afterPropertiesSet() {
            initializedWithUtc = properties != null
                    && "+00:00".equals(properties.getProperty("connectionTimeZone"))
                    && "true".equals(properties.getProperty("forceConnectionTimeZoneToSession"))
                    && "false".equals(properties.getProperty("preserveInstants"));
        }

        @Override
        public Connection getConnection() throws SQLException {
            connectionCalls++;
            throw new SQLException("Tests must not open a database connection.");
        }

        @Override
        public Connection getConnection(String username, String password) throws SQLException {
            return getConnection();
        }
    }
}
