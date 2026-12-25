package com.crm.analytics;
import com.crm.analytics.report.ReportScheduleTime;
import com.crm.common.api.ApiException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.sql.Timestamp;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReportScheduleTimeTest {
 @Test void springGapShiftsByTransitionAndFallOverlapRunsOnlyOnce(){
  assertEquals(Instant.parse("2027-03-14T07:30:00Z"),ReportScheduleTime.next("DAILY","America/New_York","02:30",null,Instant.parse("2027-03-14T06:00:00Z")));
  assertEquals(Instant.parse("2027-11-07T05:30:00Z"),ReportScheduleTime.next("DAILY","America/New_York","01:30",null,Instant.parse("2027-11-07T00:00:00Z")));
  assertEquals(Instant.parse("2027-11-08T06:30:00Z"),ReportScheduleTime.next("DAILY","America/New_York","01:30",null,Instant.parse("2027-11-07T05:45:00Z")));
 }
 @Test void weeklyUsesIsoWeekdayAndDailyCrossesYearBoundary(){
  assertEquals(Instant.parse("2026-11-30T03:30:00Z"),ReportScheduleTime.next("WEEKLY","Asia/Kolkata","09:00",1,Instant.parse("2026-11-24T10:00:00Z")));
  assertEquals(Instant.parse("2027-01-01T00:00:00Z"),ReportScheduleTime.next("DAILY","UTC","00:00",null,Instant.parse("2026-12-31T23:59:59Z")));
 }
 @Test void invalidZoneFrequencyAndWeekdaysFailValidation(){
  assertThrows(ApiException.class,()->ReportScheduleTime.next("WEEKLY","UTC","09:00",null,Instant.now()));
  assertThrows(ApiException.class,()->ReportScheduleTime.next("DAILY","Unknown/Zone","09:00",null,Instant.now()));
  assertThrows(ApiException.class,()->ReportScheduleTime.next("HOURLY","UTC","09:00",null,Instant.now()));
 }
 @Test void jdbcDateTimeTypesPreserveUtcClockTextAndNullableDates(){
  LocalDateTime value=LocalDateTime.parse("2026-11-24T10:15:30.123456");
  assertEquals("2026-11-24T10:15:30.123456Z",ReportScheduleTime.iso(value));
  assertEquals(ReportScheduleTime.iso(value),ReportScheduleTime.iso(Timestamp.valueOf(value)));
  assertEquals(value,ReportScheduleTime.jdbcTimestamp(value).toLocalDateTime());
  assertEquals(value,ReportScheduleTime.jdbcTimestamp(Timestamp.valueOf(value)).toLocalDateTime());
  assertNull(ReportScheduleTime.iso(null));
  assertEquals(503,assertThrows(ApiException.class,()->ReportScheduleTime.iso("unexpected JDBC representation")).getStatus());
 }
}
