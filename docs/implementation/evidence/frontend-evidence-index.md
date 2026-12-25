# Frontend browser evidence

Latest verified captures use the restored, isolated MySQL fixture company. No Zoho records were changed.

## Release evidence

| Evidence | Observed outcome |
|---|---|
| [Desktop journey](frontend-workspace-desktop-release.json) | All 45 UI steps completed; screenshots are 1280 × 900. |
| [Mobile journey](frontend-workspace-mobile-release.json) | All 6 UI steps completed; screenshots are 390 × 844. |
| [Fixture write receipt](frontend-release-fixture.json) | Unique fixture lead name and persisted canonical detail URL. |
| [Viewport preparation](frontend-viewport-preparation-release.json) | Approved viewport-only preparation using REA’s bundled Playwright. All app interactions used REA. |
| [Theme contrast](frontend-token-contrast.json) | 12 representative normal-text pairs passed 4.5:1; minimum 5.13:1. Not a full accessibility audit. |

The desktop journey saved business setup with sample data unchecked, confirmed redirect and configuration after reload, created a unique lead through the real form, and opened its persisted detail. It also checked core lists, permissions setup, schemas, a Developer Hub query, and the Intelligence insufficient-data response. The mobile journey checked loaded Leads, the drawer, and navigation to loaded Contacts.

REA reports missing event sections on these connected-browser captures. They establish the recorded UI actions and pixels; they are not equality-eligible captures or a complete network audit.

## Key unmodified screenshots

- [Business setup fields](frontend-release-business_setup_fields_visible.png)
- [Persisted company settings](frontend-release-persisted_business_fields_visible.png)
- [Home with real metrics](frontend-release-home_metrics_ready.png)
- [Created lead detail with corrected company time](frontend-release-lead_detail_correct_company_time.png)
- [Developer query results](frontend-release-query_results_ready.png)
- [Honest analysis result](frontend-release-honest_analysis_result.png)
- [Mobile drawer](frontend-release-mobile_navigation_ready.png)
- [Mobile Contacts](frontend-release-mobile_contacts_ready.png)

## Historical captures and attempts

The files below predate the release evidence or record harness/authentication/viewport attempts. They must not be used as the final desktop/mobile completion gate. Failed and intermediate release attempts are retained under `attempts/`. Earlier captures may show 756 × 469 or native Chrome minimum dimensions rather than the requested viewport.

| File | Completed UI steps | Failed / cancelled |
|---|---|
| [frontend-connect-login-v1.json](frontend-connect-login-v1.json) | 5 / 6 | 1 failed; 0 cancelled |
| [frontend-connect-login-v2.json](frontend-connect-login-v2.json) | 6 / 6 | 0 failed; 0 cancelled |
| [frontend-login-desktop-native-v1.json](frontend-login-desktop-native-v1.json) | 5 / 6 | 1 failed; 0 cancelled |
| [frontend-login-desktop-native-v2.json](frontend-login-desktop-native-v2.json) | 6 / 6 | 0 failed; 0 cancelled |
| [frontend-login-mobile-native-v1.json](frontend-login-mobile-native-v1.json) | 6 / 6 | 0 failed; 0 cancelled |
| [frontend-onboarding-v1.json](frontend-onboarding-v1.json) | 15 / 15 | 0 failed; 0 cancelled |
| [frontend-public-desktop-v2.json](frontend-public-desktop-v2.json) | 2 / 6 | 1 failed; 3 cancelled |
| [frontend-public-desktop-v3.json](frontend-public-desktop-v3.json) | 6 / 6 | 0 failed; 0 cancelled |
| [frontend-public-mobile-v1.json](frontend-public-mobile-v1.json) | 3 / 3 | 0 failed; 0 cancelled |
| [frontend-public-styled-v1.json](frontend-public-styled-v1.json) | 2 / 2 | 0 failed; 0 cancelled |
| [frontend-workspace-desktop-final-v1.json](frontend-workspace-desktop-final-v1.json) | 18 / 18 | 0 failed; 0 cancelled |
| [frontend-workspace-desktop-final-v2.json](frontend-workspace-desktop-final-v2.json) | 1 / 18 | 1 failed; 16 cancelled |
| [frontend-workspace-desktop-v2.json](frontend-workspace-desktop-v2.json) | 17 / 18 | 1 failed; 0 cancelled |
| [frontend-workspace-mobile-final-v1.json](frontend-workspace-mobile-final-v1.json) | 6 / 6 | 0 failed; 0 cancelled |
| [frontend-workspace-mobile-final-v2.json](frontend-workspace-mobile-final-v2.json) | 1 / 6 | 1 failed; 4 cancelled |
| [frontend-workspace-mobile-native-v1.json](frontend-workspace-mobile-native-v1.json) | 6 / 6 | 0 failed; 0 cancelled |
| [frontend-workspace-mobile-v1.json](frontend-workspace-mobile-v1.json) | 3 / 6 | 1 failed; 2 cancelled |
| [attempts/frontend-login-desktop-concurrent-attempt.json](attempts/frontend-login-desktop-concurrent-attempt.json) | 5 / 6 | 1 failed; 0 cancelled |
| [attempts/frontend-workspace-desktop-release-locator-attempt.json](attempts/frontend-workspace-desktop-release-locator-attempt.json) | 1 / 39 | 1 failed; 37 cancelled |
| [attempts/frontend-workspace-desktop-unauthenticated-attempt.json](attempts/frontend-workspace-desktop-unauthenticated-attempt.json) | 1 / 39 | 1 failed; 37 cancelled |
| [attempts/frontend-workspace-mobile-release-locator-attempt.json](attempts/frontend-workspace-mobile-release-locator-attempt.json) | 1 / 6 | 1 failed; 4 cancelled |
| [attempts/frontend-workspace-mobile-viewport-attempt.json](attempts/frontend-workspace-mobile-viewport-attempt.json) | 6 / 6 | 0 failed; 0 cancelled |


## Final feature and timestamp proof

- [Company-time proof](frontend-company-time-proof.json): the backend fixture timestamp is 12:50:34 UTC; the final [lead-detail and timeline screenshot](frontend-release-lead_detail_correct_company_time.png) displays 6:20 pm in Asia/Kolkata. This supersedes the pre-fix timestamp in the original 45-step record-detail screenshot.
- [Webform editor and publication](frontend-webform-admin-release.json): 13 of 13 original UI steps completed, including saving the friendly field/consent editor and publishing a frozen version.
- [Anonymous public submission](frontend-public-form-release.json): 8 of 8 original UI steps completed in a fresh owned browser, with a completed receipt. The original capture had complete event coverage; the shared privacy derivative is not equality eligible.
- [Public source record and live segment](frontend-segment-source-release.json): 17 of 17 original UI steps completed. The Admin receipt opened the actual created lead, and the saved segment resolved that same record.
- [Fixture form disabled](frontend-webform-disabled-release.json): 4 of 4 original UI steps completed, revoking public submissions after the acceptance checks.
- [Anonymous receipt screenshot](frontend-release-public_receipt_complete.png) and [resolved segment screenshot](frontend-release-focus_resolved_member.png) are unmodified, token-free 1280 × 900 images.

Public form capability tokens are redacted from shared JSON, and token-bearing embedded screenshots are omitted. Raw captures and the share-link screenshot are retained privately under `.runtime/uniq_acceptance/frontend-private` with restricted permissions. Shared JSON is explicitly marked as a sanitized derivative; original hashes apply to private raw captures only. The frontend-created fixture form is disabled after acceptance. No public capability link in this evidence should be treated as live.


## Final export, tablet, and theme checks

| Capture | Original UI steps completed | Verified pixels |
|---|---:|---|
| [Scheduled CSV export](frontend-scheduled-export-release.json) | 17 / 17 | 1280 × 900 |
| [Responsive tablet](frontend-tablet-release.json) | 6 / 6 | 768 × 1024 |
| [Actual dark-theme toggle](frontend-dark-release.json) | 8 / 8 | 1280 × 900 |

The export journey created a future scheduled run, queued a real manual export, observed a completed receipt, clicked Download CSV, and paused future fixture runs. REA deliberately disables/cancels browser file downloads. The [independent download proof](frontend-browser-export-proof.json) therefore verifies the same UI-created run via its authenticated gateway endpoint: 200, 46 bytes, and SHA-256 exactly matching the displayed receipt. The [actual CSV](frontend-ui-run-export.csv) is included. No successful browser filesystem save is claimed.

The tablet check exercised a loaded Leads table, its responsive drawer, and navigation to loaded Contacts. This was a 768px browser viewport; device-specific touch hardware was not emulated. The dark check used the real account-menu theme control, verified the shared Home/shell in dark mode, and restored light. Connected-browser captures still report missing event sections, as described above.

Unmodified screenshots: [future schedule](frontend-release-persisted_schedule_row.png), [completed export receipt](frontend-release-completed_export_download_ready.png), [paused fixture schedule](frontend-release-fixture_schedule_paused.png), [tablet drawer](frontend-release-tablet_drawer_ready.png), [tablet table](frontend-release-tablet_contacts_table_ready.png), [dark Home](frontend-release-dark_shared_home_ready.png).
