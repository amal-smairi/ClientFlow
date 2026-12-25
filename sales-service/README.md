# Sales service

`/api/v1/deals` provides paginated, sorted, filtered, company-scoped deal CRUD with owner writes and soft deletion. `/api/deals` remains a compatibility adapter. Optional `Idempotency-Key` on create serializes repeated requests and returns the same deal; a different payload with the same key gets 409. Linked account/contact references are checked with the customer service using the original authenticated bearer.

Pipeline APIs: GET/POST `/api/v1/pipelines`, PUT `/{id}` `{name}`, GET `/{id}/stages`, PUT `/{id}/stages` `{stages:[{code,label,probability,closed,won,position}]}`. Administration requires Admin. Every pipeline has open, closed-won and closed-lost stages; codes are unique. In-use stages cannot be removed or change their open/won/lost meaning. Deal stage codes are configurable strings, not a fixed Java enum. Stage changes persist value/currency/probability snapshots in `/api/v1/deals/{id}/stage-history` and `/timeline`.

`GET /api/v1/forecasts?from=YYYY-MM-DD&to=YYYY-MM-DD&pipelineId=optional` returns per-currency open, weighted, won and lost totals without combining currencies. Dates are inclusive expected closing dates, not current-year assumptions. Decimal arithmetic preserves reproducible totals. Won/lost probabilities are fixed to 100/0. ISO currencies are validated; INR is the initial default. Quotas, territory forecasts, deal splits and incentives are separate roadmap work.

Admin recovery: GET `/api/v1/deals/recycle-bin`, POST `/api/v1/deals/{id}/restore`. Legacy follow-up and opportunity routes enforce current-company context, ownership and soft deletion too.

Flyway retains legacy deal IDs, amounts and named pipelines; creates corresponding stage history; and adds compound indexes. Hibernate validates instead of updating schema. Back up before migration. Test migrations and MockMvc journeys run only on isolated H2, with remote references replaced by explicit fixtures.

Optional admin/internal-service POST `/api/v1/setup/sample-data/sales` `{action:"CREATE"|"REMOVE",currency?:"INR"}` persists a per-company sample manifest and three marked deals. It confirms the authoritative customer sample references through that service's idempotent setup endpoint. `CHECK_REFERENCES` reports active deals/opportunities linked to given contact/account IDs for safe customer sample removal. Edited samples or new follow-ups return `CONFLICT`; unchanged marked samples are soft deleted and real deals remain. Platform handles durable orchestration and sales-before-customer removal. No sample data is created on startup. Sales seed events use `SAMPLE_CREATED` rather than normal creation events.

Required production configuration: `CRM_JWT_SECRET`, `CRM_DB_USER`, `CRM_DB_PASSWORD`; optional `SALES_DB_URL`, `AUTH_SERVICE_URL`, `CUSTOMER_SERVICE_URL`. Only the explicit `dev` profile has a development signing-key fallback. Verification: `mvn -pl sales-service -am verify`.
