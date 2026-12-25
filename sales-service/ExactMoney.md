# Exact deal amounts

Deal amounts and stage-history snapshots use Java `BigDecimal` and `DECIMAL(28,8)` storage. Migration V15 widens existing columns in place, preserving record IDs and relationships. Existing stored values are retained; precision already lost by an earlier floating-point client cannot be recovered.

Canonical `/api/v1/deals` list, detail, create, update, restore, and stage-history responses return `value` as a decimal string. Canonical `/api/v1/forecasts` returns `openAmount`, `weightedAmount`, `wonAmount`, and `lostAmount` as decimal strings. IDs, counts, probabilities, and pagination remain JSON numbers. Clients should preserve entered monetary strings when sending forms.

For example, `"value":"9007199254740991.12345678"` survives creation, retrieval, filtering, storage, and stage changes without a JavaScript floating-point conversion. JSON decimal inputs are also accepted and parsed exactly on the server. Values outside the supported decimal bounds, negative amounts, or more than eight fractional digits are rejected before storage instead of being silently rounded.

Forecast open/won/lost totals use exact decimal addition and stay separate by currency. Weighted amounts retain the existing explicit rule: each open deal's amount × probability ÷ 100 is rounded to two decimal places with `HALF_UP`, then added.

Legacy `/api/deals` adapters keep JSON numeric amounts for compatibility, backed by the same exact storage and validation. Legacy consumers must use decimal-aware parsing; browsers should use the canonical string APIs. Internal event maps retain `BigDecimal` values.

Legacy `/api/opportunities` also retains JSON numeric `amount` responses. Its storage is widened in V16 to `DECIMAL(28,8)` and uses the same bounded decimal validation, so accepted fractional amounts survive a reload.

The isolated H2 tests cover a value beyond JavaScript's exact integer range, eight-digit fractions, create/fetch/history/filter/forecast consistency, invalid scale/exponent rejection, legacy serialization, and migration reconciliation of existing amounts.
