# Durable record imports

POST `/api/v1/platform/imports` with an `Idempotency-Key` and:

```json
{"module":"leads","rows":[{"firstName":"Ada","lastName":"Lovelace","email":"ada@example.test"}],"duplicateMode":"SKIP","matchFields":["email"]}
```

The server validates the current user's module read/write permissions, mapped writable fields, record ownership selection, supported record API and limits (1–1000 rows; 1 MB). Server-managed IDs, company fields and unknown columns are rejected. The authenticated company and owner are authoritative. Repeating a queue request with the same key returns its job; changing the input returns 409. Row input remains immutable.

GET `/imports?page=0&size=30` lists own jobs (company administrators see company jobs). GET `/{id}` gives status and counts; GET `/{id}/items?page=0&size=30` returns safe per-row receipts `{row,status,recordId,error,errorCode,attempts}`. Row numbers start at 1 for the first data row. Source row contents and transport credentials are never returned by these endpoints.

Job status: PENDING, RUNNING, COMPLETE, COMPLETED_WITH_ERRORS, BLOCKED, CANCELLED. Counts contain created, skipped, failed, pending, processing and cancelled. Pending excludes the processing count. A worker acquires a 120-second recoverable lease, processes a bounded batch, and uses a fresh 60-second original-user delegation for canonical reads/writes. No user bearer is retained. Every source create sends `import:<job UUID>:<row number>` as its idempotency key. Creation intent is committed before the request, so recovery after a crash or lost response replays the same create instead of treating its own newly created record as a duplicate.

SKIP builds a typed AND of exact EQ conditions over visible scalar match fields and skips an existing visible record; it never updates or merges it. Missing match values fail that row. This check does not introduce a global database uniqueness constraint or prevent concurrent interactive writes. Existing source constraints remain authoritative.

Transport errors, throttling and uncertain 409 responses retry with the original key and backoff, up to five attempts before blocking for review. Known validation failures are per-row errors. Revoked module/field permissions block the job. Retry is POST `/{id}/retry` for BLOCKED or COMPLETED_WITH_ERRORS jobs and resets failed rows only; successful receipts stay untouched. Input cannot be edited during retry.

POST `/{id}/cancel` stops between rows and preserves records already imported. An in-flight row may finish; remaining unstarted rows become CANCELLED. Cancelled jobs do not resume. A new explicit job can import a corrected selection.

Operational settings: `crm.imports.dispatch-enabled` (default true), `crm.imports.batch-size` (default 5, bounded 1–10), `crm.imports.poll-ms` (default 1000), `crm.imports.initial-delay-ms` (default 10000). `CRM_GATEWAY_URL` and `AUTH_SERVICE_URL` configure the scoped HTTP adapters. Workers call the authentication delegation endpoint as platform-service and do not impersonate administrators. Job status, item receipts and claims are persisted in V8 `bulk_import_jobs`/`bulk_import_items`; opaque lease tokens fence stale workers.

Isolated tests exercise HTTP validation/ownership, exact duplicate matching (including plus-address encoding), source timeout, process-crash recovery, lease contention, revocation, failed-row-only retry, cancellation and payload limits using H2 and explicit MockRest fixtures. They do not write to the existing MySQL databases.
