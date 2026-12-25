package com.crm.auth;

import com.crm.auth.config.MySqlUtcDataSourceConfiguration;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Manual, opt-in integration probe. No test runner invokes this main method. */
public final class MySqlUtcWallClockProbe {
    private MySqlUtcWallClockProbe() {}

    public static void main(String[] args) throws Exception {
        String url = System.getenv("CRM_MYSQL_CLOCK_TEST_URL");
        if (url == null || !url.startsWith("jdbc:mysql:")) {
            System.out.println("SKIPPED: set an isolated CRM_MYSQL_CLOCK_TEST_URL to run the clock probe.");
            return;
        }
        for (boolean serverPrepared : new boolean[] {false, true}) {
            try (HikariDataSource pool = new HikariDataSource()) {
                pool.setJdbcUrl(url);
                pool.setUsername(System.getenv("CRM_MYSQL_CLOCK_TEST_USER"));
                pool.setPassword(System.getenv("CRM_MYSQL_CLOCK_TEST_PASSWORD"));
                pool.setMaximumPoolSize(1);
                pool.addDataSourceProperty("useServerPrepStmts", Boolean.toString(serverPrepared));
                // Exercise the actual production property customizer, not copied driver flags.
                MySqlUtcDataSourceConfiguration.authMySqlUtcDataSource()
                        .postProcessBeforeInitialization(pool, "clockProbe");
                try (Connection connection = pool.getConnection(); Statement statement = connection.createStatement()) {
                    statement.execute("CREATE TEMPORARY TABLE uniq_utc_clock_probe ("
                            + "binding_type VARCHAR(20), d DATETIME(6), t TIMESTAMP(6))");
                    LocalDateTime expected = LocalDateTime.of(2026, 11, 24, 10, 15, 30);
                    try (PreparedStatement insert = connection.prepareStatement(
                            "INSERT INTO uniq_utc_clock_probe(binding_type,d,t) VALUES(?,?,?)")) {
                        insert.setString(1, "TIMESTAMP");
                        insert.setTimestamp(2, Timestamp.valueOf(expected));
                        insert.setTimestamp(3, Timestamp.valueOf(expected));
                        insert.executeUpdate();
                        insert.setString(1, "LOCAL_DATE_TIME");
                        insert.setObject(2, expected);
                        insert.setObject(3, expected);
                        insert.executeUpdate();
                    }
                    try (ResultSet rows = statement.executeQuery(
                            "SELECT d,t,DATE_FORMAT(d,'%Y-%m-%d %H:%i:%s'),"
                            + "DATE_FORMAT(t,'%Y-%m-%d %H:%i:%s'),@@session.time_zone,"
                            + "TIMESTAMPDIFF(SECOND,UTC_TIMESTAMP(),CURRENT_TIMESTAMP) "
                            + "FROM uniq_utc_clock_probe ORDER BY binding_type")) {
                        int count = 0;
                        while (rows.next()) {
                            count++;
                            if (!expected.equals(rows.getTimestamp(1).toLocalDateTime())
                                    || !expected.equals(rows.getTimestamp(2).toLocalDateTime())
                                    || !expected.equals(rows.getObject(1, LocalDateTime.class))
                                    || !expected.equals(rows.getObject(2, LocalDateTime.class))
                                    || !"2026-11-24 10:15:30".equals(rows.getString(3))
                                    || !"2026-11-24 10:15:30".equals(rows.getString(4))
                                    || !"+00:00".equals(rows.getString(5)) || rows.getInt(6) != 0) {
                                throw new IllegalStateException("UTC date-time binding or readback shifted.");
                            }
                        }
                        if (count != 2) throw new IllegalStateException("Expected both binding types.");
                    }
                }
            }
            System.out.println("PASS: UTC text and readback preserved; JVM=" + ZoneId.systemDefault()
                    + "; serverPrepared=" + serverPrepared);
        }
    }
}
