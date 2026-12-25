package com.crm.analytics.report;

import com.crm.common.api.ApiException;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;

/** One local occurrence per day/week; DST gaps advance and overlaps use the earlier offset. */
public final class ReportScheduleTime {
    private ReportScheduleTime() {}

    /** Connector/J may expose DATETIME as LocalDateTime; H2 commonly returns Timestamp. */
    public static Timestamp jdbcTimestamp(Object value) {
        return Timestamp.valueOf(local(value));
    }

    public static String iso(Object value) {
        return value==null?null:local(value).toInstant(ZoneOffset.UTC).toString();
    }

    private static LocalDateTime local(Object value) {
        if(value instanceof LocalDateTime)return (LocalDateTime)value;
        if(value instanceof Timestamp)return ((Timestamp)value).toLocalDateTime();
        throw new ApiException(503,"REPORT_SCHEDULE_DATE_INVALID","The persisted report schedule date could not be read.");
    }

    public static Instant next(String frequency, String zone, String time, Integer weekday, Instant after) {
        if(frequency==null||zone==null||time==null||after==null)throw ApiException.invalid("Choose a timezone, time and schedule frequency.");
        try {
            ZoneId timezone = ZoneId.of(zone);
            LocalTime localTime = LocalTime.parse(time);
            if (localTime.getSecond() != 0 || localTime.getNano() != 0
                    || !Arrays.asList("DAILY", "WEEKLY").contains(frequency)
                    || frequency.equals("WEEKLY") && (weekday == null || weekday < 1 || weekday > 7)) {
                throw ApiException.invalid("Use DAILY or WEEKLY, HH:mm, a timezone and an ISO weekday for weekly schedules.");
            }
            LocalDate start = after.atZone(timezone).toLocalDate();
            for (int day = 0; day <= 8; day++) {
                LocalDate date = start.plusDays(day);
                if (frequency.equals("WEEKLY") && date.getDayOfWeek().getValue() != weekday) continue;
                ZonedDateTime candidate = date.atTime(localTime).atZone(timezone).withEarlierOffsetAtOverlap();
                if (candidate.toInstant().isAfter(after)) return candidate.toInstant();
            }
            throw ApiException.invalid("The schedule has no supported next occurrence.");
        } catch (DateTimeException invalid) {
            throw ApiException.invalid("Choose a valid timezone, HH:mm time and schedule frequency.");
        }
    }
}
