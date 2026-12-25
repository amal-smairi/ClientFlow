# Module workspace click-path audit

Audited on 24 November 2026. This is the bounded audit of the shared module list,
detail, create/edit, related-information, import entry, and saved-view controls in
`frontend/src/pages/dashboard/ModuleWorkspace.jsx`. It does not establish parity
for every CRM module or every Zoho operation.

## Evidence and reference limits

- Read `CLICK_PATH_STATE.md` before tracing handlers and React effects. Applied the
  `ecc:click-path-audit` skill. Changes remain inside the shared workspace and new
  filter/sort helpers, components, and tests.
- Source and component tests are direct evidence for the local behavior below.
  Tests use mocked API boundaries; they do not substitute for live gateway,
  authorization, database, or browser acceptance.
- The parent audit observed Zoho Leads filters, sort, view settings, Actions, and
  Lead/Contact/Quote create forms. Private captures are under
  `.runtime/zoho-click-audit/`. This task did not independently operate Zoho.
- Observed Zoho create actions are Save, Save and New, and Cancel. Observed list
  controls include field/direction sort with Apply/Cancel, column management,
  records per page, and wrapping. These informed the changes below.
- A later parent observation found an unsaved-changes confirmation when leaving
  Vendor create. The bounded create/edit guard below implements that behavior for
  ordinary CRM links and native refresh/close.
- Pixel dimensions, all module-specific dialogs, and all advanced Zoho workflows
  remain unverified in this bounded source audit.

## State ownership after the changes

| State | Owner and transition |
| --- | --- |
| Module, record, create/edit mode | Router path. Record state also carries the loaded module/user/record identity; actions require a matching successful load. |
| Search, typed filter, sort, columns and order, page size, wrapping, density | URL query. Each setting change preserves the others. Membership/order changes reset page zero; pagination preserves the named view. |
| Saved view | Server-owned configuration plus view ID. A `?view=<id>` link resolves once into a full URL snapshot; refresh and Back/Forward use that snapshot. Editing settings changes the selection to Custom view. |
| Search input draft | Local until the debounce commits. Other list-setting actions first commit a pending search and reset pagination. Navigation cancels obsolete URL-search effects. |
| Create/edit draft | Initialized per user/module/record/mode. Equivalent metadata reloads merge defaults without overwriting input. New routes and successful Save and New reset defaults. |
| Unsaved form changes | A separate initialized baseline is compared with the current nested draft. Keep editing retains input; confirmed Discard navigates to the captured destination. Successful saves clear the baseline before navigation. |
| Advanced-filter and sort drafts | Local editor state. Apply validates and commits; Cancel leaves the applied query unchanged. |
| Selection | Current fetched page. Loading a different page/filter/record clears selection. List deletion uses selected IDs, never a previous detail record. |
| Loading/error | Active request guards reject late load results. Failed record loads clear old record data/actions. Invalid query settings block record-list requests and offer Reset list settings. |

Full view snapshots persist `search`, `filter`, `sort`, `columns`, `size`,
`compact`, and `wrap`; the page remains URL state. Save/delete uses the existing
persisted `/api/v1/platform/views/{module}` API. No local-only saved-view success
is presented.

## Findings and corrections

### CLICK-PATH-001 — Critical: bulk delete could target a previous detail record

1. Open record A; the loader sets local `record=A`.
2. Return to the list; the old handler retained `record=A`.
3. Select record B and click Delete selected.
4. The delete handler chose `record ? [record.id] : selected`, deleting A.

Corrected deletion to branch on the current route, require a matching loaded
record for detail deletion, and use only checked IDs on list routes. A regression
test opens A, returns, checks B, and verifies only B's DELETE request.

### CLICK-PATH-002 — High: saved-view settings were overwritten or lost

Applying a view wrote local filter/columns/display state; URL and metadata effects
subsequently restored other defaults. The selector was uncontrolled, size was not
saved, and refresh could not reconstruct the selected configuration. Column order
was ignored by rendering fields in metadata order.

Moved all applied list settings into validated URL snapshots. Saved views restore
their complete configuration, render columns in stored order, and retain state
through refresh and browser history. A view that cannot be loaded causes an
explicit error and no unfiltered fallback request. Deleting a saved view retains
the current table as a custom view. Saved-view network failures remain visible.

### CLICK-PATH-003 — High: metadata refresh erased unsaved form edits

The main load effect reran when metadata changed and reconstructed every form
value from defaults or the server record. Equivalent workspace refreshes therefore
discarded edits. The same reset also discarded explicit columns.

Draft initialization now distinguishes route changes from metadata refreshes.
The same form retains user input, and columns remain URL state. Loading a new
record or invoking Save and New initializes a new draft.

### CLICK-PATH-004 — High: failed record navigation exposed previous actions

A failed request for record B could leave record A available to detail controls.
The header/body now require an exact loaded identity and successful load; loading
clears prior record data. The test verifies that a failed B load removes A's Edit,
Delete, and record body.

### CLICK-PATH-005 — Medium: filter controls supported only local status state

Added a metadata-driven advanced filter editor with nested AND/OR groups, typed
text/enum/boolean/numeric/date/datetime values, empty checks, per-type operators,
Apply, Cancel, and Clear. Applied criteria use the existing typed JSON API filter.
Unknown/hidden fields, structured fields, invalid operators, empty groups/values,
invalid dates, oversized trees, and out-of-range numeric values are rejected
before a list request. Decimal values retain their entered precision; unchanged
datetime criteria retain original seconds/fractions, while edited local values
convert from the displayed company timezone to UTC.

### CLICK-PATH-006 — Medium: table controls could yield an unusable view

Prevented deselecting the last column, added explicit column-order controls and
reset, removed sorting actions for structured fields, and added a field/direction
sort dialog with functional Apply/Cancel. Page size accepts validated values
1–100, including persisted sizes outside the standard dropdown options. An
out-of-range result page is clamped after the response.

### CLICK-PATH-007 — Medium: create forms lacked Save and New

Added Save and New to shared create forms. Its mode is captured from the native
submitter for that single valid submission. A successful create persists normally,
keeps the create URL, and resets defaults; normal Save opens the created record.
No sticky mode is set on click, so browser validation failure cannot change the
intent of a later Save. The test performs two creates with an invalid attempt
between them and verifies payloads and navigation.

### CLICK-PATH-008 — Medium: hydration could drop an immediate toolbar click

A view-only link could briefly expose the saved-view toolbar after reading its
configuration but before the hydrated list request completed. The subsequent
loading render could remove the button between pointer down and click. The full
suite exposed this race in the saved-view deletion path. A completed-query key
now keeps the list in its loading state through hydration and the matching list
request. A deferred-fetch regression verifies that the delete action appears
only after that request finishes and opens its confirmation reliably.

### CLICK-PATH-009 — Medium: leaving a changed form silently discarded input

Added an initialized-draft comparison to shared create/edit forms. Pristine forms
and values reverted to their original state do not warn. An ordinary same-tab
CRM link, including Cancel, All records, and navigation outside the form, opens
Keep editing / Discard changes. Keep editing preserves all input; Discard follows
the exact captured destination and query. Native refresh/close uses the browser's
`beforeunload` warning while the draft differs from its baseline. The browser
controls the native warning text.

Validation and API failures retain the baseline and warning. Save and Save and
New clear the warning after a successful response; Save and New then initializes
clean defaults. Form inputs are disabled during a pending save. Discard is also
disabled until that save finishes. Modified/new-tab clicks and downloads do not
discard the current page and are left to their normal browser behavior.

The current BrowserRouter does not provide a safe blocker for Back/Forward or
arbitrary programmatic navigation without wider router changes. Those paths,
including logout/session-expiry redirects, remain unblocked by this bounded
implementation. No history monkey-patching or global router migration was added.

## Control coverage

| Control/path | Traced behavior and verification |
| --- | --- |
| Refresh records | Reloads current canonical query; errors remain explicit. Source traced. |
| Create, record link, Edit, All records, Cancel | Canonical route and list query context retained. Navigation/draft tests cover representative Leads routes. |
| Save / Save and New | API persistence, error feedback, disabled submission state; two-create regression covers submitter behavior. |
| Search / status shortcut / advanced filters | Server query with pagination reset. Tests cover search, typed nested filters, invalid criteria, and URL restoration. |
| Saved-view selection / save / delete | Real persisted APIs, controlled current selection, full snapshot, custom-state fallback after deletion. Tests cover view-only links, save payloads, unavailable views, delete, refresh, Back/Forward. |
| Sort header / sort dialog | Scalar fields only; direction toggles or explicit Apply/Cancel. Tests cover applying and cancelling the dialog and history restoration. |
| View settings | Nonempty columns, stored ordering, reset columns, compact rows, wrap text. Tests cover configuration persistence and equivalent metadata refresh. |
| Page-size / Previous / Next | Canonical paged request, valid range, page clamping. Source traced; page-size restoration tested. |
| Select row / select page / clear / Delete selected | Current-page selection, confirmation, explicit result counts. Wrong-record deletion regression passes. |
| Export page | Downloads current loaded page and visible columns through existing CSV helper. Accurately labelled page export; no all-record claim. Source traced. |
| Import | Opens existing durable server import UI; no new per-row browser writes. Queue/status/cancel/retry behavior belongs to the existing import implementation and its separate tests. |
| Detail Delete / access-gated Edit and Convert | Require matching record and checked server capabilities. Missing/failed records do not expose old actions. Failed-navigation regression passes; actual backend ACL journeys are separate evidence. |
| Lead Convert / Resume saved conversion | Existing idempotent conversion/recovery APIs; operation state refreshes after completion. Source traced, no new conversion backend in this task. |
| Document Convert / Download | Existing conversion and authenticated print routes, error feedback and in-flight disable. Source traced; full document journey remains separate acceptance. |
| Timeline / Notes / Attachments | Tabs load canonical related endpoints, keyboard tab navigation, persisted note/upload and authenticated download. Source traced; new component tests here do not exercise file transfer or note authorization. |
| Tags / record sharing / AI summary / campaign, case, webform and segment panels | Existing dedicated components remain mounted through the shared record page. Their complete workflows are outside this file's test scope. |

## Verification

Targeted command:

```sh
cd frontend
npm test -- src/pages/dashboard/ModuleWorkspace.test.jsx src/pages/dashboard/ModuleWorkspace.views.test.jsx src/lib/moduleViewState.test.js src/hooks/useUnsavedRecordGuard.test.jsx
npx --no-install eslint src/pages/dashboard/ModuleWorkspace.jsx src/components/ModuleAdvancedFilters.jsx src/components/ModuleSortMenu.jsx src/lib/moduleViewState.js src/lib/moduleViewState.test.js src/pages/dashboard/ModuleWorkspace.views.test.jsx src/hooks/useUnsavedRecordGuard.js src/hooks/useUnsavedRecordGuard.test.jsx src/components/UnsavedRecordDialog.jsx
```

The first completed batch passed 21 targeted tests and targeted ESLint. The
unsaved-record follow-up adds create/edit confirmation, save/failure/revert, and
native-beforeunload tests. The component batch passed **27 tests** across
four files; targeted ESLint passed with no findings. Results are recorded in
`.runtime/module-unsaved-tests.log` and `.runtime/module-unsaved-lint.log`.
The integrated follow-up adds a hash-only accessibility-link regression test;
the complete frontend suite passes **122 tests**. See the
[integrated verification](evidence/click-path-verification.json) for the full
backend gate, runtime restart and isolated browser acceptance. No Zoho record
was saved or modified.

## Remaining reference gaps

- The new filters cover fields in the current module. Zoho's separate System
  Defined and Related Modules filter families are not implemented by this panel.
- Zoho Actions observed by the parent include Mass Update, Mass Convert, Manage
  Tags, Drafts, Mass Email, Approve Leads, Deduplicate, Add to Campaigns, Create
  Client Script, Sheet View, and Print. This change does not add these actions.
  Existing bulk deletion and page export retain their actual narrower labels.
- Column width dragging/reset, Zoho-specific column-management layout, saved-view
  rename/update/sharing/default selection, and full dataset export are not provided
  by this list UI. Save creates a new view. The integrated backend now provides
  an owner-scoped saved-view PUT used by Workqueue customization; the shared
  module list does not yet expose that update action.
- Filter/sort choices come from the current readable module metadata. Custom
  pipeline-stage choices and relationship lookups require complete reference
  metadata; this panel does not invent options or related-record filters.
- Page-by-page browser verification across all modules and desktop/mobile sizes,
  uploaded-theme screenshot comparison, keyboard/screen-reader testing, and
  module-specific workflow parity remain part of the wider audit.
- Browser navigation while an already-started mutation is pending is not fully
  cancellation-aware. Existing requests remain committed at the server; the
  resulting response may still trigger refresh/navigation. No cancellation or
  rollback claim is made.
