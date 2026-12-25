# Case implementation

Canonical `/api/v1/tickets` is the backend for the `cases` module; legacy `/api/tickets` is retained. v1 GET returns the shared paged envelope with search, sort, typed filter. Records have company scope, owner/admin writes, optimistic versions, soft deletion, recycle/restore and explicit audit timelines. Contact/assignee references must resolve to the current organization. Related-service failures stop the mutation; they do not become missing relationships.

- GET/POST `/{id}/responses`: POST `{message}`. The server assigns actor and AGENT type. Browser-supplied actor IDs are ignored. Responses on closed cases require reopening.
- Resolution sets `resolvedAt` and `resolutionTime` in minutes; closing preserves resolution time, reopening clears it. A case must be resolved before closing and closed cases reopen through OPEN.
- Exposed SLA fields: `slaDeadline`, `firstResponseDeadline`, `firstResponseTime`, `resolvedAt`, `resolutionTime`, `slaStatus`. Fixed elapsed-hour defaults are LOW 72/24h, MEDIUM 24/8h, HIGH 8/2h, URGENT 4/1h (resolution/first response). Priority updates recalculate unfulfilled deadlines from creation time. Business calendars and configurable SLA escalations remain roadmap work.
- GET `/{id}/timeline`, GET `/recycle-bin`, POST `/{id}/restore`. Case audit/outbox module key is `cases`.

Flyway preserves legacy IDs/content, adds version/deadline fields, and scopes legacy response rows from their parent case. It never invents a company for an unscoped case. Existing MySQL databases require backup before migration; tests run on isolated H2. Journey tests cover response, resolution, closure, reopening, ownership, organization isolation, deletion/restoration, invalid transitions/filters and related-record boundaries.

Stakeholder portals, inbound email ingestion, configurable assignment/SLA escalation and advanced support analytics remain roadmap work. Solutions use the platform module API.
