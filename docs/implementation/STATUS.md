# Implementation status

Baseline: 24 November 2026. This is a substantial implemented delivery; **full Zoho feature parity remains in progress**. The [coverage ledger](coverage.json) is the completion authority. It contains 354 capability rows and 58 documented constraints. Generic CRUD, metadata-only configuration and disconnected providers do not count as complete reference capabilities.

## Verified delivery

- Authenticated gateway APIs, company/owner permissions, profiles/hierarchy, explicit sharing, field privacy, secure administration and versioned migrations.
- Supplied design theme, responsive shell, real first-business setup/sample opt-in, resumable guidance, canonical record URLs, public flows and read-only demo.
- Accounts/Contacts/Leads, recoverable conversion, Deals/pipelines/history, forecasting, typed activities/calendar, tags, notes, attachments and merged source/platform timelines.
- Campaign membership/opt-outs, scheduled sandbox messages, Cases/Solutions/SLA, published first-party forms and live permission-scoped segments.
- Products/vendors/price books, pricing/product rules, exact decimal document totals, quote/order/invoice conversion, stock fulfillment and printable HTML.
- Durable workflow/process engines, published custom x-* modules and validation, recoverable imports, source-backed reports and Admin-only scheduled CSV exports.
- Encrypted variable support, declarative queries, scoped MCP tools and transparent assistance baselines; optional text-provider requests stay sandbox validated.

## Acceptance evidence

The final full Maven reactor passed. Two subsequent MySQL JDBC date/recovery fixes passed the affected Analytics/Platform suites and static analysis. The current backend suites contain **390 passing tests**; all analyzed modules have zero SpotBugs findings. Frontend lint, **55 behavioral tests** and production build pass. See [aggregate verification](evidence/verification.json) for commands/artifacts.

The final real MySQL gateway evidence contains 606 requests:

| Evidence | Coverage |
| --- | --- |
| [Core journey](evidence/core-journey.json) | Lead→conversion→activity→won deal→quote→order→invoice; totals/stock/replay. |
| [Communication/process journey](evidence/communication-process-journey.json) | Sandbox receipts, opt-outs, individual email, Cases, reports and Blueprint. |
| [Platform journey](evidence/platform-journey.json) | Durable import/duplicates/errors, saved filters, custom schemas, tags, attachment bytes/timeline, appointments, MCP and assistance. |
| [Identity SMTP journey](evidence/identity-smtp-journey.json) | Invitation/acceptance, single-use recovery, four parallel logins and revoked old sessions; two local SMTP messages. |
| [Forms/segments/exports](evidence/forms-segments-exports-journey.json) | Public submit→real lead→live segment; frozen publication, consent/disable, matching CSV and revoked-owner blocking. |
| [Five-role matrix](evidence/role-permission-matrix.json) | 432 requests across 170 module/role combinations; current permission and administrative boundaries. |
| [MCP recovery](evidence/mcp-recovery-journey.json) | Simulated lost acknowledgement recovers one committed source create with the original key. |

[UTC MySQL clock checks](evidence/mysql-utc-clock.json) exercise actual Hikari configuration under an India-timezone JVM, both JDBC binding styles and both prepared-statement modes. [Stopped-writer backup/restore](evidence/backup-restore-final.json) reconciles every table in eleven isolated schemas. SQL backup verification does not establish file-volume recovery; see [database operations](DATABASE.md).

The [browser evidence index](evidence/frontend-evidence-index.md) identifies accepted screenshots, dimensions, UI actions and failed/sanitized attempts. Recorded desktop/mobile journeys include actual business-setup save/reload and lead creation. REA event-completeness and redaction limits remain explicit; passing UI steps are not a claim that every application control was exercised.

## Subsequent page and control audit

The [live comparison](ZOHO_COMPARISON.md) inventories 31 main Zoho navigation entries and 114 observed reference states. The [local browser journey](evidence/click-path-browser-acceptance.json) inventories 55 sidebar destinations and exercises Home layout persistence, private queue editing, activity completion, shared filters/Save and New, the detail→list deletion regression, unsaved-change protection and responsive navigation. These are bounded accepted scenarios; every reference button/state and advanced Setup page has not been executed.

This pass adds personal Home preferences (V18), all nine observed Workqueue periods, saved personal queues, typed list filters/view restoration, Save and New, desktop navigation controls and unsaved-record protection. The complete backend reactor passes 401 tests, with zero SpotBugs findings across 14 analyzed modules. All 122 frontend tests, lint, production build and 12 browser scenarios pass. The isolated preview was restarted with the verified artifacts; API smoke passed against isolated MySQL. The [supplemental verification record](evidence/click-path-verification.json) records commands and limits. Full feature parity remains in progress.

## Remaining release gates

| Release | Remaining scope |
| --- | --- |
| 0 — Reference inventory | Full interactive observation of advanced Zoho behaviors and exhaustive control/state comparison. |
| 1 — Foundation | Production configuration review, original-database deployment rehearsal and remaining field/record edge cases beyond recorded coverage. |
| 2 — Theme/shell | Remaining responsive control states, company logo management and full accessibility audit. |
| 3 — Core | Advanced views/filters/related lists, complete reference lifecycle variants, FX/consolidation and large-data gates. |
| 4 — Communication/support | Provider calendars/telephony/portals, advanced campaign/SLA/business-calendar workflows, form analytics/A-B testing and live delivery. |
| 5 — Inventory/CPQ | Advanced document templates/tax/configuration scenarios, historical product-reference lifecycle and full CPQ control coverage. |
| 6 — Automation/customization | CRM field/record effects, advanced approvals/reviews/journeys, core custom fields/layouts, subforms, Teamspaces, Canvas, wizards and kiosks. Core metadata overlays are not rendered functionality. |
| 7 — Analytics/admin | Additional scheduling/delivery modes, custom dashboard layouts, territories/team selling/splits/incentives/ABM, merge/deduplication, configuration sandboxes and coordinated file-volume recovery. |
| 8 — AI/developer | Remaining providers, calibrated predictive/quality evaluation, vision/transcription, autonomous agent/Vibe generation, widgets and isolated arbitrary custom functions. |

Custom modules do not automatically join fixed-source imports/reports/automation; each adapter needs its own permission and persistence acceptance. Current scheduled exports are Admin-only local CSV files, not scheduled email delivery. Request caps and token usage are not an exact currency billing cap.

No original CRM databases or Zoho records were changed by acceptance testing. The running preview uses separately named MySQL fixtures and a localhost SMTP sink. Real external delivery remains disabled. Native mobile apps and subscription billing are excluded by the approved scope.
