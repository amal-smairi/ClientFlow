# Workqueue reference and click-path audit

Audit date: 24 November 2026. Scope: the Workqueue page, its dialogs and query helpers, plus the narrow Blueprint list filters needed by this page. The shared state baseline is [CLICK_PATH_STATE.md](CLICK_PATH_STATE.md).

## Reference evidence

The coordinator inspected the authenticated Zoho Workqueue in read-only navigation at `https://crm.zoho.in/crm/org60097607196/tab/Home/begin`. Observed controls were the **My Open Activity / Today & Overdue** selector, Tasks/Meetings/Calls with counts, **My Jobs / Blueprint**, **My Workqueue** entries for Leads/Contacts/Deals/Campaigns, **Customize queue**, **Suggested queue**, **Add queue**, refresh, filters, view settings, row selection, related-record links and pagination. This agent used those supplied observations and did not operate the external Zoho account.

The observation establishes the visible navigation and controls. Advanced Zoho queue assignment, shared queue administration, ranking rules and inline Blueprint transition behavior were not verified. No Zoho write or message send forms part of this audit.

## Comparison and implementation

| Observed reference control | Previous local behavior | Implemented local behavior |
|---|---|---|
| My open activities and period | Activity tabs; closed activities were included; today/week boundaries were inconsistent. | Positive, metadata-defined open statuses plus current owner, with all nine observed date choices plus rolling seven days and All open. Company-calendar intervals use inclusive starts and exclusive ends, including month/year and daylight-saving boundaries. |
| Tasks, Meetings, Calls counts | No counts. | Independent server queries with `size=1`, the same owner/open/date constraints and full `totalElements`. Loading and per-source failures are visible; failure never becomes zero. |
| My Jobs / Blueprint | Links to other automation pages. | Current-user, nonterminal Blueprint list and count, source links, real instance detail and history, and navigation to the Blueprint runtime. |
| My Workqueue modules | Activity-only page. | Personal Leads, Contacts, Deals and Campaigns queues. Campaign ownership uses its creator field. Inaccessible modules are omitted. |
| Add queue | Missing. | Validated personal saved-view POST, named `Workqueue · <name>`, with source module, typed filter and display configuration. |
| Customize queue | Missing. | Private saved-view PUT preserves current filter/search/sort/columns/density/page size. Queue manager provides explicit edit and removal confirmation. |
| Suggested queue | Missing. | The observed eight-entry catalog is shown. Supported Deals closing next week, My Tasks, My Scheduled Calls and My Meetings presets persist real queues; four history/classification-dependent entries are labelled Pending with reasons. Saving requires explicit confirmation. |
| Filter | Missing. | Typed all/any groups, scalar field comparisons, nested groups, empty conditions and company-timezone date input. The current-owner constraint remains mandatory. |
| View Settings | Missing. | Available columns, compact rows, wrapping and page size. Applying presentation changes retains loaded rows; Customize queue persists these settings. |
| Refresh | Could overwrite a newer tab result. | Preserves URL-owned queue/type/period and cancels stale data requests. Counts and saved queues refresh independently. |
| Row selection | Missing. | Page selection, clear selection, selected-record links with clipboard/manual-copy fallback, and permitted activity bulk completion. |
| Record / related links | Main record link only. | Canonical main-record links and permitted Contact/Lead/Account reference links. Hidden fields do not supply record labels. |
| Pagination | Local page state, lost on navigation. | Server pagination, full count, direct-link page restoration and safe correction when a completed/deleted record removes the final page. |
| Complete activity | Visible without row or field authorization; wrote the whole row. | Current module and status-field permissions, server `/access` checks, another fresh check at action time, and a minimal status/version payload. Partial bulk failures remain visible after refresh. |

The page uses the existing CRM surfaces, controls, badges, table density and responsive grid. It does not import Zoho branding or assets.

## Exact period controls and suggested catalog

The additional live observation confirmed **Today & Overdue, Today, Tomorrow, Overdue, This Week, Next Week, This Month, Next Month, and On a Specific Date**. All are implemented; rolling seven days and All open remain useful local extras. Existing `period=today` links retain Today & Overdue semantics; Today-only uses `todayOnly`. A specific date is stored as `date=YYYY-MM-DD`. Invalid or missing specific dates produce an error rather than broadening the query.

Calendar weeks explicitly run **Monday–Sunday** in the local UI. Zoho's organization-specific week-start setting was not verified. Each bounded period is `date >= start AND date < end`; Today & Overdue and Overdue have only an exclusive upper bound. Task dates remain company-calendar date values, while meeting/call boundaries convert each local midnight separately to UTC. Tests cover Sunday/Monday at a year boundary, leap day, December/January, January/February, 23-hour days and month spans crossing a daylight-saving transition.

| Observed suggested queue | Local status and actual criteria |
|---|---|
| Leads missed last week | Pending: requires queryable missed-activity history per lead. |
| Contacts without followup for >week | Pending: requires a queryable latest follow-up date per contact. |
| Untouched Deals week | Pending: deal touch history is unavailable to this queue API; updated time is not substituted. |
| Deals closing next week | Supported: current owner, visible `expectedCloseDate` within next Monday–Monday and known open deal stages. The saved queue name shows its actual fixed dates, preserving the interval after that week passes. |
| Hot Deals next week | Pending: no verified, queryable Hot classification exists; probability is not substituted. |
| My Tasks | Supported: current owner, configured open statuses and the selected activity period. |
| My Scheduled Calls | Supported: current owner, `NOT_STARTED`, present `startTime`, and selected activity period. Overdue scheduled calls can therefore remain waiting. |
| My Meetings | Supported: current owner, configured open statuses and selected activity period. |

The three activity suggestions use the existing private saved-view API and appear as personal activity queues when saved. A user can rename/edit/remove them. Missing source permissions or required visible fields make a suggestion pending rather than offering a broken action. Pending catalog entries have explanatory text and no inert Add button.

## State owners and transitions

The URL owns `queue`, `type`, `period`, `date`, `page`, `filter`, `search`, `sort`, `columns`, `size`, `compact` and `wrap`. Examples:

* `?queue=activity&type=tasks&period=today`
* `?queue=40&type=leads&period=today`
* `?queue=activity&type=meetings&period=specific&date=2028-02-29`
* `?queue=blueprint&type=tasks`

The main request owns its rows, count, loading state and record access results. Each response must match the current request generation and the current user/company/query identity. Identity changes immediately exclude previous rows from rendering. Cleanup aborts GET requests and invalidates late completions. A saved queue must load successfully before its source query begins; a missing private queue never falls back to a broader source list.

Sidebar activity counts own separate per-module loading/result/error states. Blueprint count owns its independent state. A failed source does not clear successful counts from other sources. Saved queues are scoped to the current user/company and fetched through the permission-filtered module list.

Filter, Settings and Queue Editor own unsaved dialog drafts. Cancel closes the dialog without persisting. Applying filters changes URL membership and resets the page. Display-only changes update the presentation without clearing data that has no replacement request. Queue persistence succeeds before the selection changes to the saved queue.

Completion owns `busy`, action feedback and the captured source/query identity. A later navigation cannot receive the prior queue's error or success message. The source write remains a real request, and refreshed counts reflect its eventual outcome. Action errors are separate from fetch errors, so a refresh cannot erase failed completion feedback.

## Repaired click paths

| ID / severity | Handler trace and previous failure | Final transition |
|---|---|---|
| WQ-001 / High | Activity selection → owner/date request → completed/cancelled rows appeared in an open queue. | Mandatory owner AND configured open statuses AND period AND user filter. A protocol response containing closed activities is reported as an error. |
| WQ-002 / High | Complete → spread entire row → PUT without current row/field checks. | Module/field gate → visible row access → fresh access check → minimal status/version PUT → per-record outcome → refresh. |
| WQ-003 / High | Select Tasks → select Calls → older Tasks promise completed last. | Abort old GET and require matching generation plus user/company/query identity before any state write. |
| WQ-004 / High | Module/permission removal → loader returned early → previous rows could remain. | New identity cannot render old rows; unavailable source produces a permission/error state. |
| WQ-005 / High | Missing/unavailable counts could be shown as empty or zero. | Strict paged response validation and explicit per-source unavailable state. |
| WQ-006 / Medium | Refresh or navigation discarded local queue selection. | URL owns selection and display controls; Refresh changes only the refresh trigger. |
| WQ-007 / Medium | Completion failure → load cleared the same error state → failure disappeared. | Separate action and fetch errors preserve completion feedback through automatic reload. |
| WQ-008 / Medium | Apply view settings → rows cleared → unchanged data-query dependencies did not fetch replacements. | Display settings retain the result; data identity changes alone exclude and replace rows. |
| WQ-009 / Medium | Customize loaded stored defaults after a user applied a new filter or density. | Editing the selected queue snapshots current effective controls before PUT. |
| WQ-010 / High | A malformed saved view or unowned source response could broaden/mislabel the list. | Saved-view shape validation, immutable owner constraints and a defensive owner check on returned rows. |

## API changes and authorization

The coordinator added owner/company/module-scoped `PUT /api/v1/platform/views/{module}/{id}` using the existing saved-view validator, and read-only `createdBy` campaign metadata. The frontend uses `CRM_API` directly; no new API client export is needed.

The only workflow behavior change is optional `mine` and `active` flags on `GET /api/v1/workflows/instances`. Defaults remain false for existing callers. `mine=true` requires `createdBy=current user`, including for an administrator. `active=true` excludes `COMPLETED`, `APPROVED`, `REJECTED`, and `CANCELLED`. These predicates run before pagination and its full count. Existing company, participant and source-module authorization remains applied. Ordering includes ID as a deterministic tie-breaker.

Private queue persistence always adds its source owner constraint. A saved filter that chooses another owner cannot override it. Hidden status/date/owner fields stop an open queue rather than removing its security or date constraints.

## Validation and remaining gaps

Targeted frontend verification passes **32 tests**: 16 UI click paths and 16 filter/calendar/timezone/permission helpers. It covers URL restoration, queue create/edit/delete, custom filter preservation, display-only settings, stale request cancellation, independent count failure, fresh completion access, narrow payloads, post-refresh error persistence, real Blueprint detail reads, missing private queues, and daylight-saving/year boundaries. Scoped ESLint passes with zero warnings. No broad frontend or Maven suite was launched by this agent for this audit.

The coordinator's integrated `-pl platform-service,marketing-service,workflow-service -am verify` gate passed **221 backend tests**, with zero SpotBugs findings across all four analyzed modules. This includes both `ProcessWorkqueueTest` scenarios for administrator personal counts/pagination, nonterminal filters, participant exclusion, tenant isolation and module permissions. After installing the verified JARs and backing up platform before V18, isolated API smoke checks passed Home persistence/conflicts/restore, campaign creator filtering with saved-view PUT, and personal active Blueprint lists. No production mutation was performed for this audit.

Remaining limits: Blueprint transitions continue in the existing runtime rather than running inline from this list; My Jobs means instances started by the current user, not every Zoho assignment model. Suggested queues use explicit editable presets. Category hide/show and reordering, shared queue governance, cross-module prioritization and unobserved Zoho Workqueue actions remain roadmap gaps. The existing canonical activity update path does not compare a supplied stale `rowVersion` before applying a write; the coordinator was notified. No browser geometry or full Zoho feature-parity claim is made by the targeted jsdom tests. The coordinator owns merged browser comparison and isolated runtime verification.
