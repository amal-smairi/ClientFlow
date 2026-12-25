# Campaign implementation

Canonical API: `/api/v1/campaigns`; legacy `/api/campaigns` is retained. GET lists use the standard paged envelope on v1 and arrays on legacy routes. CRUD has signed company scope, creator/admin writes, typed filters, validation, lifecycle transitions, optimistic versions, soft deletion, `/recycle-bin`, `/{id}/restore`, and `/{id}/timeline`. Mutations persist audit and outbox events in the record transaction.

Membership:
- GET `/{id}/members?page=0&size=25`
- POST `/{id}/members` with `{module:'leads'|'contacts',recordIds:[...]}` (1–100 per request). Email/name come from the actual permitted source record, not an arbitrary browser recipient. Existing opt-outs survive re-adds.
- PUT `/{id}/members/{memberId}` with `{status:'ACTIVE'|'UNSUBSCRIBED'|'BOUNCED'}`.

Delivery:
- Activate an EMAIL campaign, add members, configure/test the persisted SMTP sandbox connection.
- POST `/{id}/send` with `Idempotency-Key` and `{subject,body,scheduledAt?}` or `{templateId,scheduledAt?}`. At most 1000 active members are queued per run. Duplicate email targets are suppressed. Templates come from the canonical platform record API.
- GET `/{id}/runs` and `/{id}/runs/{runId}` expose persistent per-recipient evidence. `counts` distinguishes PENDING, SENT, SANDBOX_VALIDATED, UNKNOWN, FAILED, SKIPPED. Sandbox delivery never increases actual sentCount. UNKNOWN receipts stop and require review.
- Future sends persist a SCHEDULED run and recipient due times, activating a scheduled draft only when due. Senders are freshly authorized before transport. Every queued recipient receives an immutable signed unsubscribe link. The public `/api/v1/public/campaigns/unsubscribe` endpoint previews a token on GET and consumes it on POST. Tokens bind purpose, company, campaign, member, and expiry. Local opt-out suppresses matching email across company campaigns immediately; a durable registration job records central integration suppression, with truthful PENDING/REGISTERED status. No GET mutates preferences.

The worker uses persistent jobs and stable integration delivery keys. A crashed transaction can retry without repeating a confirmed transport send. Opt-outs/deletion/paused state are checked before delivery; transient contact attempts are bounded. Repeating the same send key and content returns the original run; a changed payload conflicts.

Only SMTP and webhook integration adapters exist elsewhere; campaign transport here supports plain text EMAIL. Engagement callbacks, segment expansion, SMS/social delivery, rich HTML campaign composition, automated reply detection and advanced marketing journeys remain roadmap items. Do not label SANDBOX_VALIDATED as delivered to a mailbox.

Platform owns new templates/segments. The scoped legacy `/api/campaigns/templates` adapter and old local tables remain for preservation; legacy configurations still need reviewed migration into platform records. No cross-database silent merges occur.

Flyway is additive; automatic schema updates are disabled. Back up existing MySQL data before migration. Verification uses isolated H2 schemas, legacy migration preservation, owner/company checks, same-key record creation, membership opt-outs, signed anonymous unsubscribe, durable scheduling, queued-run idempotency, recipient deduplication, uncertain delivery and retry tests, plus SpotBugs.

Copied recipient fields are masked when current source fields or sharing prohibit access. Member pages verify the current source record; delivery evidence hides target addresses under private source sharing unless an administrator is viewing it. Existing local campaign suppression requires a consent review before reactivation.
