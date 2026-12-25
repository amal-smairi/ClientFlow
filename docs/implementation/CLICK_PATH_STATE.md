# CRM click-path state map

Audit started 24 November 2026 in response to the requested live Zoho comparison.
This map records inspected state owners before page-by-page work. It is not a completion claim.

## Shared state

- `WorkspaceProvider.loadWorkspace()` sets loading/error, then independently replaces module metadata and organization from gateway responses. A partial failure retains the previous successful state and exposes an error. It does not clear route, form, selection, or search state.
- `refreshMetadata()` replaces metadata and therefore recalculates permission-filtered module fields. Consumers must avoid losing unsaved drafts or saved table columns on an unrelated refresh.
- `setOrganization()` replaces the organization. It changes timezone/currency/setup consumers; it does not write user session state.
- `saveAuth()` writes the token and user to sessionStorage and dispatches `auth-changed`; WorkspaceProvider reloads only the user. `logout()` clears both and dispatches the same event. No credentials belong in shared audit evidence.
- Router URL owns record ID, create/edit mode, search, page, sorting and status parameters. Updating one query parameter must preserve the others and reset pagination when membership changes.

## Page state

- Home: summary/tasks/deals/errors/loading owned by load; setup toggles persist company setupSteps then replace shared organization. No cancellation/generation guard in the current loader: overlapping refreshes can write an older result last. Current tasks are not filtered to current owner.
- Workqueue: active activity/period/page select the request; changing active/period resets page. Loader has no cancellation/generation guard. A completed write invokes load. Current list also returns completed/cancelled items; period `today` includes overdue records intentionally. Permission to complete must match server record access, and unavailable modules must not retain previous rows.
- Topbar: debounced search has an active flag; clearing query clears results. Notifications polling owns rows/count; mark-read persists before local changes. Search, quick-create and profile state are local.
- ModuleWorkspace: URL-driven list/detail/edit; data effects have active guards. `fields`/module changes reset columns, selection and notice. Table view application updates columns/compact/wrap/filter; filter is currently local status-only and can be reset by route effects. Save/delete/import/conversion trigger refresh and navigation. Search debounce writes page=0. Audit saved views against this sequence and preserve explicit selected configuration.
- Sidebar: query and collapsed groups local; navigation closes the mobile drawer. Navigation itself does not mutate business records.

## Audit rules

Observe reference menus/dialogs/forms without committing writes or sending messages in Zoho. Exercise local writes only against the isolated preview fixtures. Record observed, documentation-based, and unverified behavior separately. An entry route, label, generic CRUD form or configuration record alone does not establish feature parity.
