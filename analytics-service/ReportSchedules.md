# Scheduled report exports

This release provides persisted, **Admin-only** daily/weekly report schedules and local CSV downloads. It does not send email or claim provider delivery. Existing interactive reports remain available through their original routes.

## API

Base: `/api/v1/analytics`. Every schedule, run, status, mutation and download requires a currently authenticated Admin in the record's company.

| Method/path | Result |
| --- | --- |
| `GET/POST /report-schedules` | Paged list / create schedule. |
| `GET/PUT/DELETE /report-schedules/{id}` | Read, update future scheduling, or cancel future/unfinished work. |
| `GET /report-schedules/{id}/runs` | Paged persisted run history. |
| `POST /report-schedules/{id}/runs` | Queue an explicit run; requires a stable `Idempotency-Key` (8–128 characters). |
| `GET /scheduled-report-runs/{id}` | Persisted status and safe receipts. |
| `POST /scheduled-report-runs/{id}/cancel` | Cancel pending/retrying work, or prevent a running result from being published. |
| `POST /scheduled-report-runs/{id}/retry` | Retry a failed/blocked run under fresh authorization. |
| `GET /scheduled-report-runs/{id}/download` | Authenticated CSV bytes for a completed run; `Cache-Control: no-store`. |

Create/update fields are `{name,reportId,frequency,time,timezone,dayOfWeek,enabled,rowVersion?}`. Example: `{name:'Daily leads',reportId:42,frequency:'DAILY',time:'09:00',timezone:'Asia/Kolkata',dayOfWeek:null,enabled:true}`. Weekly schedules use ISO weekday 1 (Monday) through 7 (Sunday). Use an existing saved report ID. The schedule response adds `{id,ownerId,cancelled,rowVersion,nextRunAt,createdAt,updatedAt}`; timestamps are UTC ISO strings with `Z`.

Run responses contain `{id,scheduleId,reportId,ownerId,status,attempts,errorCode,error,rowCount,sourceRecordCount,byteCount,sha256,downloadAvailable,scheduledFor,availableAt,createdAt,finishedAt}`. States are `PENDING`, `RUNNING`, `RETRY_PENDING`, `COMPLETE`, `FAILED`, `BLOCKED`, and `CANCELLED`. Failure messages contain no source rows or bearer tokens. Source failures remain failures with null counts; they do not produce valid zero totals.

Schedules retain their original creator as execution owner. Pausing (`enabled:false`) stops future timed occurrences but permits an explicit manual run. Cancellation stops future/unfinished work and retains completed history; create a new schedule to resume a cancelled one. Updates affect future scheduling; queued runs retain their report ID. Reports use current definitions and source records at generation time, rather than reconstructing a historical snapshot for `scheduledFor`.

## Time and durability

Each schedule stores a timezone and local `HH:mm`, with its next occurrence persisted as UTC. A daylight-saving gap shifts forward by the transition duration (02:30 becomes 03:30 during a one-hour gap). Overlaps use the earlier offset and execute once. Weekly scheduling follows the selected local weekday across DST/year boundaries.

JDBC date-and-time reads support both MySQL `LocalDateTime` and `java.sql.Timestamp`. Schedule/run projections and recurring enqueueing treat either representation as UTC clock text, including microseconds; they do not reinterpret it in the JVM timezone.

The worker atomically inserts a due run and advances the schedule. After downtime, each schedule queues one catch-up occurrence and advances to its next future local occurrence, avoiding an unbounded missed-day backlog. Jobs use two-minute leases and fenced completion. Expired leases recover after restart; a stale worker cannot overwrite a newer completed file. Transient source/storage failures retry with bounded backoff, at most five attempts. Permanent validation failures require an explicit retry; revoked access becomes `BLOCKED`.

## Authorization and storage

Before source reads and again before publication, the worker obtains a fresh 60-second delegation for the original owner. Auth grants **analytics-service only** the exact `GET /api/v1/analytics/reports/{id}/run` scope when the user remains an enabled Admin. Existing bounded source/reference GETs are permitted for the report engine; other reports, configuration and all mutations remain excluded. No JWT is stored in a schedule or job. The report engine and source APIs apply fresh permissions, sharing and field rules. Downloads independently require a current Admin and the matching company.

CSV generation reuses `ReportService.run` and `ReportEngine.csv`, including formula escaping. It supports at most 5000 source rows, 50 columns, and 5 MB per file. Files have random server-generated names, owner-only POSIX permissions where supported, and persisted size/SHA-256 receipts checked on download. Raw paths are never returned. Cancellation or an expired lease discards unpublished files.

Set `CRM_REPORT_EXPORT_ROOT` to a private persistent directory; `crm.report-schedules.directory` is an explicit property override and `CRM_REPORT_EXPORT_DIRECTORY` is a compatible alias. The default is ignored `.runtime/report-exports` under the service working directory. Keep this directory on a persistent volume and back it up with the database; a missing or modified file returns an explicit error. Container recreation without that volume does not retain exports. Files are not automatically delivered or uploaded.

`crm.report-schedules.dispatch-enabled=false` disables automatic polling for isolated tests. The default poll is five seconds (`crm.report-schedules.poll-ms`). Companies support at most 100 active/paused schedules. Completed history/files require ordinary storage retention management; automatic retention rules are outside this increment.

## Validation

Isolated H2/MockMvc tests cover timezone/DST rules, company/Admin boundaries, stable manual requests, durable catch-up, expired/replaced leases, restart recovery, fresh owner checks before/after source reads, current-Admin downloads, cancellation, sanitized source retries, CSV formula escaping, byte limits and persisted file integrity. Auth/common tests cover the narrow delegation issuer/path, fresh role/disable checks and mutation denial. Real MySQL runtime verification remains a separate stack gate.
