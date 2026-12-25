package com.crm.auth;

import static org.junit.jupiter.api.Assertions.*;

import com.crm.auth.config.MySqlUtcDataSourceConfiguration;
import com.zaxxer.hikari.HikariDataSource;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Properties;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanPostProcessor;

class MySqlUtcDataSourceTest {
    private final BeanPostProcessor processor =
            MySqlUtcDataSourceConfiguration.authMySqlUtcDataSource();

    @Test
    void customizesRealHikariBeforeStartupAndPreservesUnrelatedSettings() {
        try (HikariDataSource pool = new HikariDataSource()) {
            pool.setJdbcUrl("jdbc:mysql://localhost/crm?serverTimezone=Asia/Kolkata&useSSL=true");
            pool.setMaximumPoolSize(7);
            pool.setConnectionInitSql("SET @crm_connection = 1");
            pool.addDataSourceProperty("cachePrepStmts", "true");
            pool.addDataSourceProperty("socketTimeout", "8000");
            pool.addDataSourceProperty("connectionTimeZone", "America/New_York");
            pool.addDataSourceProperty("forceConnectionTimeZoneToSession", "false");
            pool.addDataSourceProperty("preserveInstants", "true");
            String timezone = TimeZone.getDefault().getID();

            processor.postProcessBeforeInitialization(pool, "dataSource");

            assertEquals("+00:00", pool.getDataSourceProperties().getProperty("connectionTimeZone"));
            assertEquals("true", pool.getDataSourceProperties().getProperty("forceConnectionTimeZoneToSession"));
            assertEquals("false", pool.getDataSourceProperties().getProperty("preserveInstants"));
            assertEquals("true", pool.getDataSourceProperties().getProperty("cachePrepStmts"));
            assertEquals("8000", pool.getDataSourceProperties().getProperty("socketTimeout"));
            assertEquals(7, pool.getMaximumPoolSize());
            assertEquals("SET @crm_connection = 1", pool.getConnectionInitSql());
            assertNull(pool.getHikariPoolMXBean());
            assertEquals(timezone, TimeZone.getDefault().getID());
        }
    }

    @Test
    void h2HikariRetainsItsPropertiesAndNeverStartsThePool() {
        try (HikariDataSource pool = new HikariDataSource()) {
            pool.setJdbcUrl("jdbc:h2:mem:auth-utc-test;MODE=MySQL");
            pool.addDataSourceProperty("existingSetting", "kept");
            Properties properties = pool.getDataSourceProperties();
            processor.postProcessBeforeInitialization(pool, "dataSource");
            assertSame(properties, pool.getDataSourceProperties());
            assertEquals("kept", properties.getProperty("existingSetting"));
            assertNull(properties.getProperty("connectionTimeZone"));
            assertNull(properties.getProperty("forceConnectionTimeZoneToSession"));
            assertNull(properties.getProperty("preserveInstants"));
            assertNull(pool.getHikariPoolMXBean());
        }
    }

    @Test
    void connectorDriverPropertiesOverrideConflictingUrlOptionsWithoutNetwork() throws Exception {
        try (HikariDataSource pool = new HikariDataSource()) {
            pool.setJdbcUrl("jdbc:mysql://localhost/crm?connectionTimeZone=Asia/Kolkata&forceConnectionTimeZoneToSession=false&preserveInstants=true");
            processor.postProcessBeforeInitialization(pool, "dataSource");
            Class<?> connectionUrl = Class.forName("com.mysql.cj.conf.ConnectionUrl");
            Method factory = connectionUrl.getMethod("getConnectionUrlInstance", String.class, Properties.class);
            Object parsed = factory.invoke(null, pool.getJdbcUrl(), pool.getDataSourceProperties());
            Object host = connectionUrl.getMethod("getMainHost").invoke(parsed);
            Map<?, ?> driverProperties = (Map<?, ?>) host.getClass().getMethod("getHostProperties").invoke(host);
            assertEquals("+00:00", driverProperties.get("connectionTimeZone"));
            assertEquals("true", driverProperties.get("forceConnectionTimeZoneToSession"));
            assertEquals("false", driverProperties.get("preserveInstants"));
            assertNull(pool.getHikariPoolMXBean());
        }
    }
}
