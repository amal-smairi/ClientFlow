# CRM comparison with the live Zoho reference

Audit date: **24 November 2026**. The application still has substantial differences from Zoho. This pass inventories **31 main sidebar entries** and records deeper Home, record, conversion, inventory, report, chart and Workqueue states. It is **not a claim that every button, every Setup subpage or every permission/error variant has been executed**, and full parity is not accepted.

The [page/control inventory](zoho-page-inventory.json) separates observed controls, opened flows, working local equivalents and remaining gaps. The existing [412-row coverage ledger](coverage.json) remains the completion authority. An entry page or generic CRUD form does not establish a completed feature.

## What changed in this pass

- **Home:** persisted Getting started / Classic / My Home selection; add/remove/reorder five real components; personal open tasks, upcoming meetings/calls/deals; refresh, expand, pagination and create/detail links; resumable setup steps without silently marking work complete.
- **Workqueue:** truthful source counts; owner/open filters; all nine observed date-period choices and specific-date links; personal saved queues, create/edit/removal, nested filters, display settings, pagination, checked completion and Blueprint job reads. Suggested templates use real supported fields; unsupported history-based suggestions are clearly pending.
- **Shared record lists:** AND/OR typed filters, URL/saved-view restoration of criteria/search/sort/columns/density/wrapping/page size, column ordering, sort confirmation, saved-view deletion, and **Save and New**.
- **Critical fixes:** returning from a detail page can no longer cause Delete selected to target the previously viewed record. Late responses no longer overwrite newer lists/components; metadata refresh preserves unsaved forms; inaccessible/failed records cannot retain old actions; saved-view hydration cannot drop a toolbar click.
- **Unsaved forms:** internal links and tab close/reload warn about dirty records; Keep editing preserves drafts, explicit Discard follows the intended destination, and failed saves retain protection. Hash-only accessibility links keep the form dirty. Browser Back/Forward and unrelated programmatic redirects remain a documented gap.
- **Navigation:** direct MCP entry, clearly marked planned Agents/Vibe entries, permission-aware module groups, remembered group expansion, and working desktop Hide/Show menu. The product remains **CRM**, with the brand logo removed.
- **Persistence and permissions:** user/company-scoped Home preferences with optimistic conflicts (V18); validated owner-scoped saved-view PUT; read-only campaign owner metadata; scoped current-user/nonterminal Blueprint queries.

See [Home click paths](HOME_CLICK_AUDIT.md), [Workqueue click paths](WORKQUEUE_CLICK_AUDIT.md), [module click paths](MODULE_CLICK_AUDIT.md), and the [shared-state map](CLICK_PATH_STATE.md).

## Page-by-page comparison

All entries below were inspected in the supplied live account. “Partial” describes functional local behavior with material remaining differences; “Pending” does not count a placeholder or connection setting as the feature.

| Zoho entry | Local state / implementation | Remaining difference |
|---|---|---|
| Home | **Partial** — Personal layouts, components, refresh/expand/pagination and resumable setup. | Role/shared/manager Home pages, arbitrary widgets, Canvas, kiosks and embedded report/agent components. |
| Workqueue | **Partial** — Personal activity/record queues, source counts, all observed date periods, typed filters, saved queues and Blueprint jobs. | Manager/team queues, category hiding/reordering, history-based suggestions, every inline record action and assignment model. |
| Reports | **Partial** — Source-backed reports, filters/grouping, charts, exports and local scheduled CSV jobs. | Zoho multi-step related-module/joined report designer, complete matrix/pivot modes and all sharing/delivery variants. |
| Analytics | **Partial** — Source-backed dashboard metrics and configured charts/date selection. | Arbitrary dashboard/component builder, all chart families, component gallery, sharing and layout controls. |
| Agents | **Pending** — Clearly marked planned entry; separate Intelligence page has bounded assistance baselines. | Executable Module Insights, Customization and How-to agents, sessions and evaluations. Reference requires AI model setup. |
| Vibe | **Pending** — Clearly marked planned entry. | Prompt-generated CRM experiences and evaluation. Reference presents terms/activation; no agreement was accepted. |
| MCP | **Partial** — Direct navigation to the working scoped CRM tool server, configuration, queries and usage. | Zoho external MCP server catalog/install experience and third-party tool connections. |
| Leads | **Partial** — CRUD, canonical links, typed filters/saved views, Save and New, conversion and related record tools. | Full reference field set, clone/merge/deduplicate, mass update/convert, drafts, connected-module filters and every related action. |
| Contacts | **Partial** — Separate Contacts, Accounts relationships, shared record/list/create controls and timelines. | Complete reference fields, hierarchy/relationships, mail merge, deduplication and related-module variants. |
| Accounts | **Partial** — Separate companies, parent account references, owner access and shared controls. | Complete addresses/fields, company relationship views, connected related lists and all reference mass actions. |
| Deals | **Partial** — Configured pipelines/stages/history, records, conversion links and source forecasting. | All reference stage/Kanban controls, team selling/splits, complete related lists and duplicate/clone variants. |
| Forecasts | **Partial** — Pipeline-based source summaries. | Observed top-down/bottom-up setup, roles/territory targets, revenue/quantity forecasting and fiscal configuration. |
| Documents | **Partial** — Document metadata and record attachments with permission-checked bytes. | Observed WorkDrive folders, team collaboration, preview/filter/view controls and full document lifecycle. |
| Campaigns | **Partial** — Members, segments, sandbox messages, opt-outs and creator-scoped queues. | Full reference fields, synchronized provider inboxes/campaign tools and all mass communication/delivery variants. |
| Tasks | **Partial** — Typed task lifecycle, due dates, recurrence configuration, queues and permission-checked completion. | All reference task Kanban modes, reminders/recurrence runtime variants and complete relationship actions. |
| Meetings | **Partial** — Typed meetings, calendar, timezones, personal components and queues. | Provider calendar synchronization, invitee/recurrence variants and full online meeting workflows. |
| Calls | **Partial** — Typed calls, scheduling fields, activity queues and record history. | Telephony, complete call logging/duration/outcome fields and provider lifecycle. |
| Products | **Partial** — Product catalog, pricing, tax/stock fields and inventory document relationships. | Complete observed product/vendor/ownership fields, all active/pricebook/related-list controls. |
| Price Books | **Partial** — Persisted price books and product-price rules used by documents. | Full reference product association, ownership and pricing/discount models. |
| Quotes | **Partial** — Product-backed lines, exact totals, taxes/discounts, documents and conversion. | Observed billing/shipping copy controls, all address/owner/carrier/team fields, adjustments and template/CPQ variants. |
| Sales Orders | **Partial** — Quote conversion, line-item totals, status/fulfillment and printable documents. | Full shipping/address/carrier fields, related-list actions, templates and every fulfillment variant. |
| Purchase Orders | **Partial** — Vendor-linked orders, product lines and stock fulfillment. | Complete reference fields, adjustments, owner handling and receiving/template variants. |
| Invoices | **Partial** — Order conversion, reproducible totals, payment status and printable documents. | Complete reference fields/address copying, invoice/credit/payment lifecycle and document/template variants. |
| Vendors | **Partial** — Vendor records and inventory references. | Complete reference ownership/fields, related product/purchase lists and mass actions. |
| Cases | **Partial** — Cases, assignment, conversation records and basic SLA support. | Advanced business calendars/escalations, portals, entitlements and full related-action parity. |
| Solutions | **Partial** — Solution records and draft/published/archive lifecycle. | Full reference comments, ratings, related cases, publishing and knowledge-portal variants. |
| SalesInbox | **Partial** — Local email composition/history and accurate connection settings. | Observed unified synchronized inbox, prioritization and four-column sales context; reference itself is disconnected. |
| Social | **Pending** — Integration settings retain true disconnected state. | Social account/brand authorization, streams, interactions and lead capture; no dedicated local Social page. |
| Visits | **Pending** — No visitor-tracking capability was claimed. | SalesIQ-style tracking, website installation, live visitors and qualification; reference activation not executed. |
| Services | **Partial** — Local service catalog and appointment records/booking constraints. | Full enabled Zoho Services experience and provider workflow variants; reference Enable Services not executed. |
| Projects | **Pending** — No Projects integration was claimed. | Project connection, project/milestone/task association and complete delivery tracking; reference activation not executed. |

## Reference checks and limits

The live Home currently presents startup guidance. Each setup step was selected and its safe destination inspected: users/new-user form, pipeline/new-pipeline form, email settings, data migration and extensions. The existing full business-entry screen remains part of the local implementation. Skipping/completing Zoho setup and submitting its forms were not required to inspect these paths.

Leads were traced through list Actions/Sort/View Settings/Manage Columns, create form, detail/Timeline/More Options, and conversion with optional Deal fields. All 17 core module create surfaces were opened without saving, including the inline Meeting form and both Schedule a Call and Log a Call branches. Inventory forms were checked for related-record fields, address controls, totals and line-item actions. Reports were opened through module selection, relationships and the column/filter designer; Analytics through component selection, Chart and Quick chart fields. Workqueue exposes management, suggested queues, date choices and filters.

Zoho lists many extra actions: mass update/convert, draft and mass email work, approvals, deduplication/merge, campaign associations, related-module filters, sheet/print modes and custom record layouts. These remain visible gaps; this pass does not relabel them as complete.

The reference account requires AI model setup for its agent experience, presents terms for Vibe, and has disconnected Social/SalesInbox/Visits/Projects or disabled Services setup. No activation, provider authorization, install, send, delete or final business save was performed in Zoho. Those runtime variants remain unverified. Closing its floating setup guide was necessary to uncover controls; blocked/loading captures are retained privately and are not substituted for later ready states.

Official [Home documentation](https://help.zoho.com/portal/en/kb/crm/customize-crm-account/customizing-home-tabs/articles/customize-home-tab) supports multiple view types and richer component/sharing options. The new personal Home covers a bounded set; shared/manager pages, widgets, report/agent components and drag-resizing remain gaps. Official [Workqueue documentation](https://help.zoho.com/portal/en/kb/crm/sales-force-automation/workqueue/articles/workqueue) describes manager/shared record variants beyond the implemented personal queues. The local calendar-week control explicitly states Monday–Sunday because the reference account’s week-start rule was not independently established.

## Validation

The complete backend reactor passes **401 tests**, with zero failures, errors or skips. SpotBugs reports zero findings across all 14 analyzed modules; all 15 reactor entries succeed. Live isolated MySQL/gateway smoke verifies Home persistence/conflicts/restoration, campaign owner filtering/saved-view editing and personal Blueprint reads. A stopped-writer platform backup preceded V18; original application databases were not changed.

Frontend serial suite: **122 tests pass across 25 files**. Lint and the production build pass. **12 browser scenarios pass**, including all **55 local sidebar destinations**, real activity completion, saved Home/queue layouts, filter restoration, Save and New, the bulk-delete regression, unsaved form protection and responsive navigation at 1440px, 820px and 390px. The route inventory reports no main alerts or page errors. Button-label observation is not exhaustive execution of those controls.

[Live API smoke](evidence/click-path-api-smoke.json), [browser acceptance](evidence/click-path-browser-acceptance.json) and the [supplemental verification record](evidence/click-path-verification.json) preserve actual results. Browser cleanup removed its five temporary records and two temporary saved views and restored personal Home preferences in the isolated test namespace. Earlier failed attempts remain separate from accepted results.

Sampled desktop geometry measures the sidebar at **240px**, top bar **48px**, heading **26px**, primary button **36px**, input **40px** and badge **24px**. A normal table row measures **45px including borders** against the nominal 44px CSS cell height; wrapped content can grow. This [dimension sample](evidence/click-path-control-dimensions.json) is not an exhaustive pixel or accessibility audit.

Reference observations used the connected browser runtime. Repeatable local browser acceptance uses Playwright from the pinned REA 6.10.1 installation under isolated Node 24; this does not claim that every REA CLI capture or redaction check was rerun in this pass.

## Remaining delivery order

1. Finish shared record workflows: complete fields/relationships, mass update/convert, clone/merge/deduplication, drafts and related-module filters, with record/field permissions and recovery tests.
2. Complete manager/shared Home and Workqueue behavior, history-based queue criteria and inline actions.
3. Complete report/dashboard designers, joins/matrix/pivot, component gallery and sharing/scheduling variants.
4. Complete inventory addresses, adjustments, templates, CPQ and lifecycle variants; finish support/booking/portal controls.
5. Add real sandbox adapters and feature pages for synchronized inboxes, Social, Visits and Projects, then evaluated Agents/Vibe implementations.
6. Close remaining security/operations gates, including stale client-version checks, large datasets, original-database deployment rehearsal and coordinated file-volume restore.
