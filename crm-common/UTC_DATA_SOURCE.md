# UTC database date-and-time contract

CRM database date-and-time fields represent UTC `LocalDateTime` values. JDBC workers also bind `Timestamp.valueOf(utcLocalDateTime)` and read `Timestamp.toLocalDateTime()`. These timestamp wrappers carry the intended UTC clock text; their JVM-local instant interpretation must not cause a second timezone conversion.

Before a MySQL pool starts, common services and the independent auth configuration force three Connector/J properties:

| Property | Value | Purpose |
| --- | --- | --- |
| `connectionTimeZone` | `+00:00` | Select UTC explicitly. |
| `forceConnectionTimeZoneToSession` | `true` | Make `CURRENT_TIMESTAMP`, leases, and due-time comparisons use a UTC session. |
| `preserveInstants` | `false` | Preserve the application's date-and-time text for timestamp wrappers instead of shifting it according to the JVM timezone. |

The last setting is intentional for this application's UTC `LocalDateTime` data model. It is not a general recommendation for databases storing Java `Instant`, `Date`, or `OffsetDateTime` values. Connector/J documents the distinction between [preserving instants and preserving the displayed date-and-time value](https://dev.mysql.com/doc/connector-j/en/connector-j-time-instants.html).

The processor preserves unrelated pool/driver settings, does not open connections, does not alter H2, and does not change the process-wide JVM timezone. New or restarted pools are needed for existing sessions to receive the settings. Custom connection initialization SQL must retain the UTC session timezone.

`MySqlUtcDataSourceTest` verifies property binding order, conflicting-property overrides, unrelated settings, H2 nonmutation, and the unchanged JVM timezone. The optional `com.crm.auth.MySqlUtcWallClockProbe` main method is compiled with auth tests but is never invoked by the test runner. It only connects when `CRM_MYSQL_CLOCK_TEST_URL` explicitly names an isolated MySQL database; user/password come from `CRM_MYSQL_CLOCK_TEST_USER` and `CRM_MYSQL_CLOCK_TEST_PASSWORD`. Keep credentials out of the URL.

Run the probe with compiled auth/test classes plus runtime dependencies on the Java classpath, first with `-Duser.timezone=Asia/Kolkata`, optionally again with UTC or another JVM timezone. It uses the actual auth pool processor and connection-local temporary tables. Both client and server prepared statements must preserve `2026-11-24 10:15:30` in `DATETIME` and `TIMESTAMP`, through both `Timestamp` and `LocalDateTime` bindings and readback. It also checks session timezone `+00:00` and zero difference between MySQL current time and UTC time. No existing CRM tables or records are changed.

Historical timestamps are not rewritten automatically: an old shifted value needs evidence about its writer/timezone before correction.
