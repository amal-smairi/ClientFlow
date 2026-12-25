# Published webforms and live segments

The V17 migration adds publication snapshots, immutable accepted submissions, worker leases and anonymous request budgets. Existing generic `webforms` and `segments` records remain the configuration store. No existing records are published by migration.

## Form configuration

Create or update the draft using `/api/v1/platform/webforms` or the generic `/api/v1/platform/records/webforms` routes:

```json
{
  "name": "Contact sales",
  "module": "leads",
  "fields": {
    "inputs": [{"key":"firstName"},{"key":"lastName"},{"key":"email","required":true}],
    "fixedValues": {"industry":"Website inquiry"},
    "consentText": "Use my information to respond to this request.",
    "description": "Tell us how we can help.",
    "submitLabel": "Send request",
    "successMessage": "Thank you. Your request has been received."
  }
}
```

Targets are Leads, Contacts and Cases (`module: "tickets"`). Public inputs support scalar field types, with required fields and current target field permissions validated. Owner, relationship and server identity fields cannot be public inputs or fixed values. Safe initial statuses and the `WEBFORM` lead/contact source are selected by the server. Legacy input arrays normalize into this schema when saved.

The generic record response and dedicated form response include `enabled`, `publishedVersion`, `hasUnpublishedChanges` and `runtimeStatus`. Administrators additionally receive `publicUrl: "/forms/<token>"` and `publicApiPath: "/api/v1/public/forms/<token>"`. Source criteria or fixed values are redacted when the configuration reader lacks current source permissions, or is another owner while the source uses private record sharing.

| Endpoint | Behavior |
|---|---|
| `GET/POST /api/v1/platform/webforms` | Paged list / create validated draft; creation supports `Idempotency-Key`. |
| `GET/PUT/DELETE /api/v1/platform/webforms/{id}` | Read/update draft / soft delete under normal module and row permissions. |
| `POST /api/v1/platform/webforms/{id}/publish` | Administrator publishes an immutable snapshot and random capability token. Optional body `{ "version": 3 }` checks the current draft record version. |
| `POST /api/v1/platform/webforms/{id}/disable` | Administrator disables acceptance and blocks queued submissions. Optional record version as above. |
| `GET /api/v1/platform/webforms/{id}/versions` | Administrator reads immutable published versions. |
| `GET /api/v1/platform/webforms/{id}/submissions?page=0&size=25` | Administrator reads private operational receipts and accepted values. |
| `POST /api/v1/platform/webforms/{id}/submissions/{receipt}/retry` | Administrator retries a blocked, failed or unknown receipt with its original publisher, target, values and source key. |

Draft changes and a generic `active` property cannot alter the current publication. Soft deleting a draft disables its public capability while preserving private submission evidence. Publication requires exactly one onboarded public company. Another company's configuration cannot select a different public company.

## Anonymous endpoints

`GET /api/v1/public/forms/{token}` returns only `{name,description,inputs,consentText,submitLabel,successMessage}`. Each input has its permitted key, label, type, required flag and applicable options/bounds. It contains no source record IDs, fixed routing values, publisher or company identity. Publisher access is freshly checked.

`POST` at the same URL requires UTF-8 `application/json`, one stable `Idempotency-Key`, and:

```json
{"values":{"firstName":"Ada","lastName":"Lovelace","email":"ada@example.test"},"consent":true,"honeyPot":""}
```

The request is bounded to 32 KB, 24 JSON nesting levels and 30 fields. Consent is mandatory and a populated honey pot is rejected. Anonymous budgets are persisted as short-lived IP hashes: 20 submissions per ten-minute bucket and 120 reads per minute per token/address. The controller uses the actual connection address rather than trusting arbitrary forwarding headers; a shared reverse proxy therefore imposes a conservative shared budget unless deployment supplies a trusted client-address layer. A company can have at most 2,000 pending/running submissions and a form accepts at most 2,000 submissions per UTC day.

The response is `202 {receipt,status}`. Poll `GET /api/v1/public/forms/{token}/submissions/{receipt}` for the same coarse response. Public states are `PENDING`, `PROCESSING`, `COMPLETE`, and `NEEDS_REVIEW`. Source IDs, accepted personal information and private errors never appear in these receipts. Public successful responses use `Cache-Control: no-store` and `Referrer-Policy: no-referrer`.

## Delivery and recovery

Acceptance freezes the original publisher, target API path, published version, public values, complete source payload and consent text/time. The queue stores no bearer token. Each dispatch mints an exact POST delegation for the original publisher, verifies current identity/profile metadata, and revalidates the source schema and field permissions. The original publisher must retain administrator access. A changed company, disabled/deleted form, changed target or revoked access blocks dispatch.

The worker creates only a first-party CRM record behind the gateway, with stable key `webform:<receipt UUID>`. Canonical record creation receipts make retries safe after lost responses or a worker restart. Short claims release the database connection before network work; abandoned two-minute leases can be recovered. Transient failures retry up to five times before becoming `UNKNOWN`. Administrator retry keeps the same immutable source key and original publisher, including after another administrator republishes the form. Disable stops work that has not reached source creation; a source request already committed remains a real record.

Private states are `PENDING`, `RUNNING`, `RETRYING`, `COMPLETE`, `BLOCKED`, `FAILED`, and `UNKNOWN`. Completion requires a confirmed source record ID. The worker performs no provider, email, webhook or notification delivery. Standard domain creation events remain the source service's responsibility. UTC timestamp wrappers follow the common MySQL `preserveInstants=false` date/time contract.

Dispatch settings: `crm.webforms.dispatch-enabled` (default true), `crm.webforms.initial-delay-ms` (10000), and `crm.webforms.poll-ms` (2000). Source transport uses configured `CRM_GATEWAY_URL` and `AUTH_SERVICE_URL`/`crm.auth.url`; no public-supplied URL is requested.

## Live segments

Generic segment records contain `{name,module,criteria}`. Sources are Leads, Contacts, Accounts and Deals. Conditions are typed trees:

```json
{"operator":"AND","conditions":[{"field":"annualRevenue","operator":"GTE","value":"100.01"},{"field":"name","operator":"CONTAINS","value":"Acme"}]}
```

Leaf operators: `EQ`, `NE`, `CONTAINS`, `GT`, `GTE`, `LT`, `LTE`, `IS_EMPTY`, `IS_NOT_EMPTY`. Empty comparisons omit `value`. Groups require children; unknown fields/operators, malformed numeric/date values, executable strings and inaccessible fields fail validation. Trees are bounded to depth eight and 100 nodes.

`POST /api/v1/platform/segments/{id}/resolve` accepts `{page,size,fields?,sort?}` and returns `{content,totalElements,number,size,totalPages}`. Page size is 1–100. It queries current source records through `DeveloperRecordClient` with the original caller bearer and source ACL, rather than saving sample or cached members. The stored criteria cannot be overridden by the request. Upstream service failures become `503 SEGMENT_SOURCE_UNAVAILABLE`; they do not produce a successful empty page.

## Coverage and limits

27 focused tests cover normalization, current field and private-record permissions, public projection, immutable snapshots, consent/input bounds, tenant isolation, real scoped transport, durable deduplication, disable/delete, publisher role revocation, original-publisher retry, lost-response/crash recovery, rate limits, live source changes and error handling. The full platform verification gate also exercises existing metadata, import, appointment, developer and record behavior.

Webform custom-module targets, public relationship selectors, cross-origin embedding administration, campaign expansion from segments, and additional segment sources remain outside this bounded implementation. They must remain explicit roadmap gaps.
