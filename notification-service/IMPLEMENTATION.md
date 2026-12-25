# Notification implementation

Canonical `/api/v1/notifications` retains `/api/notifications` aliases. Own-user/company checks protect user list/unread/count/read/read-all operations; administrators may inspect authorized company recipients. There are no cross-company reads by supplied user ID.

POST `/send` and POST root support company-scoped persistent `Idempotency-Key` dedupe. Changed recipient/content on the same key conflicts. Supported channels are IN_APP and EMAIL only. In-app notices become DELIVERED after persistence. EMAIL calls integration-service with a stable key and preserves actual SENT, SANDBOX_VALIDATED, SKIPPED or DELIVERY_UNKNOWN evidence. SMS/PUSH are rejected, never simulated as delivered. Only admins/service actors may send EMAIL through this channel. Ordinary sales compose goes through the authorized integration email endpoint.

POST `/access-request` `{message}` safely routes to an active same-company administrator; arbitrary recipient/actor fields do not provide a permission bypass. Ordinary cross-user notices require appropriate module write permission and verified same-company directory recipients. Background service actors use the persisted organization and caller-validated assignment IDs; producer services must validate assignment references.

Legacy rows without companyId are preserved and hidden until an admin calls POST `/admin/backfill-legacy` `{dryRun:true}` (default dry run). It only adopts legacy rows addressed to users verified in the administrator's company. Unresolved rows remain for review; no guessed company assignment occurs.

Flyway preserves IDs/messages/recipient relationships and initializes optimistic versions. Tests cover own-user and organization isolation, header/body key agreement, real-channel receipts, unsupported transports, access request routing, safe legacy dry run, fresh schema and legacy data preservation. No real external notification was sent during verification.
