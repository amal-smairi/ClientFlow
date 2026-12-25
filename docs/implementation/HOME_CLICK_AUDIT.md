# Home click-path audit

Scope: Home page, personal Home preferences, component actions, and resumable company setup guidance. Audit date: 24 November 2026. This is a bounded audit, not a full Zoho parity claim.

## Reference evidence

- **Live, read-only observation by the root audit agent:** the current Zoho `/Home/begin` account shows a startup landing with a video/webinar area and setup steps for users, pipeline, email, imports, and integrations. Selecting the pipeline step changes its guidance pane; Create pipeline navigates to pipeline setup. Invite users navigates to user setup. The guidance remains resumable. No Zoho records, configuration, invitations, or communications were changed.
- **Documented, not observed in this account:** Classic/User Home views, customizable components, component refresh/expand, and personal activity lists. The local Classic view and My Home implement this documented pattern with the supplied styling; their labels do not establish a pixel-for-pixel comparison with a live Classic/User Zoho page.
- **Existing local destinations:** Team, Pipelines, Integrations, Imports, typed activity/deal create and record routes, documentation, and the read-only demonstration. This Home change links to those pages; it does not independently establish completeness of their workflows.

## State and side effects

| State owner | Reads and writes | Reset/side effect |
| --- | --- | --- |
| `useHomePreferences` | Current user/company scope, saved view, ordered component IDs, setup visibility/active step, version, loading/saving/error/conflict | Scope change resets to defaults and reloads. Generation and scope guards ignore stale requests. Saves use the last accepted server version. A conflict requires explicit reload. |
| `HomeLayoutEditor` | Local ordered draft initialized when the editor opens | Cancel discards the draft without a request. Reloading a conflicted baseline retains the user's draft for explicit reapplication. No component can appear twice. |
| `HomePage` | Editor visibility, global refresh generation, setup-write busy state | Global refresh reloads saved preferences unless an editor is open. It never silently discards an editor draft. Setup writes disable conflicting controls until they settle. |
| `useHomeLoad` per component | One request result, error, loading, timestamp, local refresh generation | Abort plus active/generation guards prevent old completions from overwriting new results. Failures clear component data and show an error, not a valid zero/empty result. |
| `HomeRecordComponent` | Expanded state and server page | Expand resets to page 0 and requests 20 records. Close resets to page 0 and 5 records. It does not modify shared module filters or business records. |
| `HomeSetupGuide` | Active personal step; shared organization checklist; local pending/error state | Step changes/Skip persist personal guidance only. Manual completion writes exactly one company step. A late organization reload cannot replace a successful checklist write. Navigation leaves the persisted active step resumable. |
| `Workspace.setOrganization` | Replaces shared organization after a successful server response | Timezone/currency/checklist consumers update. Home never writes a full stale organization snapshot to complete one step. |

## Touchpoint trace

| Control | Ordered behavior and final state |
| --- | --- |
| Home view | Validate chosen view → PUT user/company-scoped preferences with expected version → accept saved server result; failure restores the previous view and exposes an error. |
| Customize / Add or organize | Open isolated draft → add/remove/reorder unique supported IDs → Save PUTs one full layout and switches to My Home → close only on success. Cancel performs no request. |
| Move up/down | Swap adjacent draft IDs; edge moves are disabled. No persistence happens before Save. |
| Remove component on Home | PUT a layout excluding that ID → update only this user's arrangement. It never deletes CRM records. |
| Reload saved layout | GET current version → release conflict lock → retain open editor draft. Reapply uses the newly accepted version, avoiding silent overwrites. |
| Refresh Home | Increment component refresh generation and reload saved layout when no editor is open. Setup writes and preference writes block this control while pending. |
| Component Refresh / Retry | Refresh only that source; ignore earlier in-flight completions. Loading, errors, successful zero, and successful empty records remain distinct. |
| Overview Expand | Open accessible modal with the same permitted source metrics and explicit company/currency scope. No fabricated detail or sample chart is added. |
| Record component Expand | Request page 0, size 20 of the same owner/date/status filter → accessible modal. Next/Previous request server pages. Close resets compact page/size. |
| Record / Create / Open module | Canonical record links and create routes; Create is permission-gated. Open module is explicitly the normal module view, not a promise to preserve the personal Home filter. |
| Setup Continue / Hide | Persist BEGIN view or this user's collapsed banner preference. Company completion flags are unchanged. |
| Setup step | Persist active personal step → replace guidance pane; company checklist unchanged. |
| Invite / Pipeline / Email / Import / Integrations | Navigate to actual Team/Pipelines/Integrations/Imports pages; no invite, provider connection, import, or pipeline is automatically created. |
| Skip for now | Advance active personal step; last step returns Classic and collapses guidance. No company completion flag changes. |
| Mark complete / Reopen | PUT `/platform/organization/steps/{step}` with `{complete}` → replace organization only from successful response. Progress is clearly labeled a manual checklist. |
| Guides / Demonstration | Navigate to functioning documentation or the isolated read-only demonstration. No nonfunctional video/webinar player is presented. |

## Data and access behavior

- `GET/PUT /api/v1/platform/home-preferences` stores one row per trusted company/user. A new user receives version 0 defaults; first save creates version 1. Updates compare the expected version atomically. Stale updates return 409. Unauthenticated callers, service actors, supplied user IDs, and foreign company scope are rejected.
- The V18 migration creates a new table only. Existing organization configuration and CRM records are not migrated or rewritten.
- Tasks, meetings, and calls use their typed canonical APIs with `assignedTo=currentUser`, unfinished status conditions, and ascending due/scheduled dates. Meetings/calls also require a future scheduled time. No missing-identity/metadata failure falls back to an unfiltered company request.
- Upcoming deals are owned by the current user, have a company-local upcoming close date, and exclude the configured closed stages **within each pipeline**. A stage code can be open in one pipeline and closed in another. Pipeline definitions are fetched before filtering; unavailable definitions show an error. Legacy records without a pipeline exclude standard won/lost stages.
- Source APIs continue to enforce module, record, and field access. Restricted filter fields may produce an explicit permission error. Restricted dates are labeled rather than guessed. Creation follows effective write permission. Amounts retain existing exact-decimal rendering.
- Overview data retains null/unavailable values as dashes with source errors. A real zero remains zero. An all-deal metric is labeled Deals unless the response actually supplies an open-deal count. Counts describe permitted company data; personal cards describe assigned records.

## Findings corrected

1. **Async race:** overlapping Home loads could finish out of order. Component requests and preference requests now guard their generations; regression resolves a newer response before an older one and verifies the newer value remains visible.
2. **Wrong data scope:** tasks were not filtered to the signed-in owner. Every personal list now sends an explicit owner filter. Upcoming activities and deals use real time/stage conditions instead of sample data.
3. **Missing persistence:** the old Home had no personal arrangement. Dedicated versioned, scoped storage now survives reloads; stale edits require a visible recovery step.
4. **Sequential undo risk:** preference reloads could discard an editor draft. The editor owns its draft, global refresh preserves it, and conflict reload refreshes only the baseline.
5. **Stale organization write:** completing one setup step formerly sent a full organization snapshot. It now uses the single-step endpoint, and a late GET cannot undo the successful local response.
6. **Missing transitions:** component add/remove/reorder/expand/refresh and upcoming meeting/call controls now invoke real requests, modals, routes, or saves. No placeholder component is counted as implemented.
7. **Misleading empty success:** source failures and malformed payloads now show errors instead of valid zero metrics or empty lists.

## Validation

- Targeted ESLint: Home page and all new Home components/tests passed with zero warnings.
- Frontend: `npm test -- src/pages/dashboard/HomePage.test.jsx src/components/home/homeModel.test.js` — **13 tests passed**. Covers owner/status/date filters, pipeline-specific closed stages, error versus zero, layout save/reload/order, editor cancel, out-of-order refresh, expanded pagination/record links, setup skip/navigation, stale setup reload, and conflict recovery.
- Backend: `python3 tools/maven_gate.py -pl platform-service -am -Dtest=HomePreferencesTest -Dsurefire.failIfNoSpecifiedTests=false test` — **5 tests passed**. Covers default/reload behavior for ordinary users, user/company isolation, spoof/invalid payload rejection, optimistic concurrency, and authentication. Log: `.runtime/home-preferences-tests.log`.
- Live local browser verification of this follow-up awaits the root agent's combined backend package/restart containing V18. The prior completed implementation's browser evidence is not reused as proof for these new Home controls.

## Remaining Home gaps and limits

- Native video tutorials and webinar signup are not implemented; the Home page offers CRM guides and demonstration links. Their presence in the observed Zoho startup page remains a reference gap.
- This release provides one personal ordered layout and one fixed Classic layout. Named multiple Home pages, sharing/administration of Home pages, arbitrary report/chart widgets, drag-and-drop resizing, external widgets, and Canvas-style Home authoring remain unimplemented.
- Only the five real available component types are offered. Upcoming deals require a close date; undated deals remain accessible in the Deals module.
- The typed backend filter limit is 100 nodes. Very large pipeline configurations show an explicit Home query-limit error and a working Deals route; they do not display a misleading empty list.
- Checklist completion is manual guidance, not proof that users were invited or integrations are connected. Provider readiness and delivery remain the responsibility of the linked screens.
- Classic/My Home behavior is documentation-based until the root agent can observe those views in the live reference account. End-to-end parity with every Zoho Home variant is not claimed.
