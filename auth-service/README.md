# Identity service

All routes are available under both `/api/auth` and `/api/v1/auth`.

- `GET /bootstrap` returns `registrationOpen`. Only the first public registration can create the company's first administrator. A database lock serializes concurrent attempts. Supplied public roles and company IDs are ignored.
- `POST /register` supports that bootstrap and, afterwards, authenticated administrator creation of same-company users. Existing users need an administrator invitation.
- `POST /login` returns the existing frontend auth response plus a signed JWT carrying `uid`, `companyId`, `roles`, `permissions`, and `ver`. Tokens expire after 15 minutes by default.
- `GET /users` and `/users/company/{companyId}` return the caller's company directory. They require authentication. Profile updates are self/admin; role, permission, enabled status, and invitation mutations require a same-company administrator. The last enabled administrator cannot be removed.
- `GET /me` validates the signed token against the current database user/version and returns fresh roles and permissions. Other CRM services introspect this endpoint to enforce revocation.
- `POST /logout` revokes the user's existing sessions. Password resets, role/permission changes, and status changes also revoke sessions.
- `POST /forgot-password` with `{email}` always returns the same generic message. Known active users receive a queued, expiring recovery email.
- `POST /reset-password` with `{token,newPassword}` consumes a 30-minute single-use reset link. Only the token hash is stored in the recovery table.
- `POST /invitations` with `{email,fullName,role}` queues an administrator-issued invitation. `POST /invitations/accept` with `{token,newPassword}` consumes its 24-hour link and enables the account.
- `GET /mail-status` is administrator-only and reports configured transport and same-company pending/sent/failed counts. It never returns recovery links.

## Configuration

Production requires `CRM_JWT_SECRET` with at least 64 UTF-8 bytes, database credentials through `CRM_DB_USER`/`CRM_DB_PASSWORD`, and an `AUTH_DB_URL`. The JWT secret has no production fallback. Recovery URLs use `CRM_PUBLIC_URL`.

An explicit `dev` profile supplies a development-only JWT key and database defaults. In that profile SMTP targets the local sandbox at `localhost:1025` by default. Production email is disabled until configured: set `CRM_MAIL_MODE=smtp`, `CRM_MAIL_DISPATCH_ENABLED=true`, `CRM_SMTP_HOST`, `CRM_SMTP_PORT`, and the appropriate authentication/TLS settings. No external mail is sent by tests.

Recovery emails use a persistent outbox. The payload containing the link is AES-GCM encrypted using a key derived from the signing secret. Delivery is retried with backoff; SMTP acceptance is required before `SENT` is recorded. The encrypted link is removed after acceptance or expiry. Drain queued recovery mail before rotating the signing secret. Disconnected transport leaves mail pending and never reports successful delivery.

## Data and verification

Flyway runs an additive migration instead of Hibernate schema updates. Version 1 creates missing tables; version 2 adds session and optimistic-lock versions to existing user tables. Existing users, IDs, password hashes, roles, and configured permissions are retained. Back up an existing database before deploying migrations.

`mvn -pl auth-service -am verify` executes behavioral security/recovery tests against isolated in-memory H2 databases, exercises legacy migration preservation, and runs SpotBugs. Test fixtures use synthetic users and a mocked mail transport.

Custom access configuration is per company: `/api/v1/auth/profiles`, `/organization-roles`, `/users/{id}/access-profile`, `/sharing-defaults`, `/permissions`, and paged `/access-audit`. Coarse enum roles remain compatible. Assigning a profile replaces coarse role permission defaults; explicit user grants remain additive. Administrators retain administrative authority. Parent roles manage descendants, not peers. `/me` supplies current effective module sharing, managed user IDs and field policies to the shared backend security layer. Profile/assignment changes revoke affected sessions. Access changes have append-only audit entries. API writes validate parent cycles, cross-company IDs, known permission names, typed field/sharing rules, duplicate names, and optional echoed rowVersion.

Narrow internal authorization is POST `/api/auth/internal/authorization` (also v1) `{companyId,userId,anyPermissions}` → `{authorized}`. Only 5-minute-or-shorter signed internal JWTs from integration/workflow/marketing services are accepted. It reads current enabled status and effective profile permissions without returning user details.

POST `/api/auth/internal/delegations` `{companyId,userId,method,path}` → `{token,expiresIn:60}` permits platform/workflow services to run durable user jobs without retaining a long-lived bearer. Issued HS512 JWTs contain the real user/session version and `scopeMethod`, `scopePath`, `delegatedBy`, issuer `uniq-crm-delegated`. Mutations are confined to one exact canonical record operation; normal authorized GET/HEAD reference reads cover canonical collection/item/access paths plus `/me` and the same-company directory. Admin/configuration/report/export/conversion endpoints are excluded. The shared gateway/business security layer enforces scope before administrative privilege, and `/me` rechecks active status and revocation. Tokens are returned only to those internal services, never embedded into job persistence. The exact whitelist is `security/DelegationPolicy.java`.
