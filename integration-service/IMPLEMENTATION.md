# Integration implementation

Canonical `/api/v1/integrations` retains `/api/integrations` aliases. Admin routes:

- GET `/connections` and `/connections/{provider}`
- PUT `/connections/{provider}` `{enabled,mode:'SANDBOX'|'LIVE'}`; disabled is disconnected.
- POST `/connections/{provider}/test` performs adapter/configuration readiness checks. Sandbox yields SANDBOX_READY; a live readiness check does not claim provider connectivity. A successful actual live transport send can set CONNECTED.
- GET `/deliveries` returns scoped persistent receipts, never secrets or response bodies.

POST `/email/send` and `/webhook/send` accept `Idempotency-Key` (or matching body idempotencyKey). Email fields are `{to,cc?,bcc?,subject,body,html?}`. Webhooks accept validated HTTP request fields. Repeated keys return the existing receipt; altered content conflicts. Receipt statuses distinguish SANDBOX_VALIDATED, SENT, FAILED, PENDING and UNKNOWN. An uncertain transport acknowledgement is never retried as a new send. Each receipt is persisted in a separate transaction before provider traffic.

SMTP, WEBHOOK and an optional OpenAI Responses text adapter are implemented. Google/Microsoft calendar, WhatsApp and telephony entries remain explicitly disconnected/unavailable. No real provider is enabled by a local UI toggle alone.

Live delivery is disabled by default (`CRM_INTEGRATIONS_LIVE_ENABLED`/matching application setting). Use environment-based SMTP credentials and approved webhook host allowlists; inspect application.yml for exact variables. Sandbox validates and records an attempt without sending externally. Webhooks require HTTPS/443, reject credentials/redirects/private metadata addresses, and recheck actual resolved IPs with a guarded HTTP client DNS resolver. Integration email compose permits admin, narrowly scoped services, and users with customer/deal write permission; webhook delivery and connection administration remain admin/service restricted.

Flyway adds durable connection/receipt tables, `ddl-auto=validate` checks them. H2 migration, idempotency, sandbox truthfulness, uncertain transport and SSRF tests pass with zero SpotBugs findings. No live SMTP or webhook endpoint was contacted for verification.


Individual email history is functional at `/api/v1/integrations/messages` (legacy alias retained). POST requires `Idempotency-Key` and `{to,cc?,bcc?,subject,body,html?,scheduledAt?,referenceModule?,referenceId?}`. GET lists a paged owner-scoped history (administrators see their company); optional referenceModule/referenceId filters provide per-record history. GET `/{id}` reads a message, POST `/{id}/cancel` cancels QUEUED/SCHEDULED items. Messages and recipient lists are immutable after queueing. A persisted worker uses a stable delivery key, checks fresh sender authorization, and stores exact SANDBOX_VALIDATED, SENT, SKIPPED, UNKNOWN or FAILED evidence. An unavailable authorization service cannot cause a send. Related records must be verified with the initiating user's current bearer. No bearer token is persisted.

Central `/email/suppressions` records opt-outs by normalized company/email. Only admins or the exact marketing service issuer may register suppressions. Any suppressed To/CC/BCC recipient stops the entire message and produces a SKIPPED receipt without transport traffic. Marketing public token handling uses a durable registration queue; until registration is confirmed, its API explicitly reports PENDING. SMTP acknowledgement is evidence of acceptance by the configured transport, not proof of inbox reading.

## Optional text assistance

`GET /api/v1/integrations/ai/capabilities` reports the real connection state, task list and request budget. `POST /ai/generate` requires a stable `Idempotency-Key` and `{task,text}`; tasks are SUMMARIZE, REWRITE, EXTRACT, RECOMMEND, SENTIMENT and TRANSLATE. `GET /ai/requests/{id}` and `/ai/usage` expose owner/company scoped receipts. Current CRM read permission is required, including on replays. Prompts and provider keys are not stored in receipts; generated output is owner/Admin restricted.

SANDBOX records `SANDBOX_VALIDATED`, null output and zero tokens without making a provider request. Live use requires a company Admin to enable the LLM connection plus explicit server variables `CRM_AI_LIVE_ENABLED=true`, `CRM_AI_OPENAI_API_KEY` and `CRM_AI_MODEL`; ambient unrelated API keys are not used. The fixed [OpenAI Responses endpoint](https://platform.openai.com/docs/api-reference/responses/create) receives `store:false`, at most 1024 output tokens and no tools. No live provider was contacted during verification; provider response, refusal, incomplete result and timeout behavior use controlled HTTP fixtures.

New requests are limited to 60 per user/minute. `crm.ai.live-daily-limit` defaults to 100 new live requests per company/UTC day (configurable 1–10000); failed or uncertain attempts consume a slot, while replays do not. The server records actual returned token usage. Interrupted requests older than five minutes become UNKNOWN and are not automatically resent. This is a request cap, not an exact currency cost cap. Review a live provider's billing and retention settings before enabling it.
