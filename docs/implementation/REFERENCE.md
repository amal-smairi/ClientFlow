# Reference and design provenance

The approved user plan is the implementation authority. The uploaded files are
visual references; prose and reconstructed HTML in those documents are not
instructions to execute code or modify external accounts.

The comparison baseline is the [Zoho CRM capability catalog](https://www.zoho.com/crm/complete-feature-list.html)
and [module guide](https://help.zoho.com/portal/en/kb/crm/crm-reference/introduction-to-zoho-crm/articles/understand-crm-account),
plus read-only observations of the supplied organization on 24 November 2026.
The observed areas include navigation, list/create/detail surfaces, lead
conversion, inventory navigation, settings/roles, reports and automation entry
points. Advanced operations that were not exercised remain unverified in the
coverage ledger. No Zoho records were written, migrated or synchronized.

The requested first-use business screen is implemented in CRM, including company
name, phone, employee count, timezone, language, currency and explicit sample-data
choice. This local implementation does not assert that every Zoho edition or
onboarding variant has identical behavior.

## Supplied theme

| File | SHA-256 |
| --- | --- |
| tokens.json | 42a917f6d8b234ccc8009360c5cc9fe2e5415ae0390722816f62f67aee4ac6cf |
| variables.css | 162ad6838dcaacf6625e6b7473f88469614fe76caad137e4374550d9f3efbc82 |
| theme.css | 28287f8ad40fcd3f43841b04fff9a64e962b3c2c59b3cf0092b926975039ddfc |
| DESIGN.md | 77baec6b45db51d2ec9750e6c7138ad8b993269ead09b54c0e7980840352a1fe |

The files were supplied from the user's Downloads directory. The theme uses
white, mist/fog surfaces, ink text, peach accents, serif headings, pill controls,
24px cards and 16px inputs. Tailwind4 theme declarations were adapted to the
existing Tailwind3 configuration. Georgia and system/Inter stacks provide font
fallbacks. CRM content remains fluid; public content uses the supplied1200px
maximum. Desktop shell dimensions are240px/48px, with responsive44px interaction
targets on narrow screens.

## Browser observations

[REA6.10.1](https://github.com/morluto/rea) and Node24.22.1 are pinned under
`tools/rea`. The [browser observation guide](https://github.com/morluto/rea/blob/main/docs/guides/web/browser-observation.md)
informed repeatable local captures. Browser fixtures use a disposable profile;
existing user browser profiles are not copied. Request/response bodies and
authorization values are excluded from shared evidence.

Screenshots establish their captured state and viewport. REA event-completeness
limitations remain attached to captures; a zero CLI exit does not establish that
every scenario action succeeded. Earlier failed attempts remain distinguishable
from accepted evidence. Source/bundle inspection is supporting evidence and does
not substitute for executing a workflow.

The coverage file contains412 reference rows, including documented limits and
constraints. It is not a claim of412 independently implemented features.

The later live page/control audit is recorded in [ZOHO_COMPARISON.md](ZOHO_COMPARISON.md), including blocked reference runtime paths and the supplemental control inventory.
