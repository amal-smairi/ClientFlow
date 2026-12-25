# Analytics implementation

Canonical API: `/api/v1/analytics` (legacy `/api/analytics` remains an adapter).

- `GET /dashboard?timezone=UTC&currency=INR` uses permitted canonical source pages. Unavailable metrics are null with `errors:[{module,message}]` and `availability`; they are never substituted with valid zeroes. Revenue is separated by currency; charts use year-month keys for the last 12 months.
- `GET /reports?page=0&size=25&search=...` returns the shared paged envelope; legacy GET returns its content array. Create/update accepts `{name,type,description,data}`. `data` is a JSON string or object with `{module,fields,filter,groupBy,aggregate,timezone}`.
- `POST /reports/{id}/run` returns `{columns:[{key,label}],rows,totalRows,sourceRecordCount,timezone,generatedAt}`. `GET /reports/{id}/export` streams the same result as formula-safe CSV. Saved definitions are scoped to the signed company; only their creator or an administrator may modify/delete them.

Modules: leads, contacts, accounts, deals, campaigns, tickets (cases alias), activities. All source calls preserve the original user's bearer and source permissions. Fields and routes are whitelisted. Conditions are typed JSON AND/OR trees supported by the source API. Aggregation supports COUNT, SUM, AVG, MIN, MAX. Currency aggregation rejects multiple currencies unless grouped by currency. Date grouping supports `createdAt:day`, `:month`, `:year` with a real IANA timezone. Records without an explicit offset are interpreted as UTC. Runs over 5000 matching records fail with `REPORT_TOO_LARGE`; narrow the source filter. No arbitrary SQL or code is accepted.

Flyway creates an empty schema or adds missing columns to legacy data, keeping IDs and company ownership. Legacy JSON definitions are retained as text and validated when run; old sample blobs cannot become executable reports. `ddl-auto=validate` is deliberate. Back up existing MySQL databases before running migrations. Tests use isolated H2 databases only.

Verification: pure calculation/CSV/error/permission tests plus H2 schema and legacy migration tests; reactor `verify` includes SpotBugs. Scheduled report exports, targets, territories, incentives, and a distributed snapshot/large report job engine remain roadmap work.
