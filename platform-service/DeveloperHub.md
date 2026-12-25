# Developer Hub

This increment implements encrypted company variables, saved declarative CRM queries, a scoped MCP endpoint, and safe usage/operation receipts. Arbitrary custom functions, executable widgets, external connections, OAuth registration, and long-lived API keys are not implemented. The overview API returns those capabilities accurately.

## Configuration

- Normal CRM bearer authentication is required. Current company, role, sharing, ownership, and field permissions apply on every invocation. A saved query does not grant its creator's access to someone running it.
- `CRM_GATEWAY_URL` selects the trusted CRM gateway (default `http://localhost:8080`). Clients cannot provide hosts or URLs. Known domain endpoints use that gateway; local declarative modules use `PlatformRecords` directly.
- `CRM_DEVELOPER_ENCRYPTION_KEY` must be Base64 for exactly 32 random bytes. Secret values use AES-GCM with fresh nonces and company/name binding. Keep this key in secret storage and back it up separately from the database. It is required for secret writes outside the explicit `dev` profile; no production fallback is supplied.
- In the explicit `dev` profile only, a development encryption key can be derived from the JWT development secret. It is not suitable for production.
- `crm.developer.allowed-origins` accepts comma-separated trusted HTTP origins; otherwise `CRM_PUBLIC_URL` is used (default `http://localhost:5173`). Nonbrowser bearer clients may omit `Origin`.
- MCP is enabled with read tools by default. Company Admin must explicitly enable mutation tools. This setting also applies to Admin tool calls.

## REST contracts

Base: `/api/v1/platform/developer`.

| Method/path | Behavior |
| --- | --- |
| `GET /` | Current MCP revision/settings, tool descriptors, readable modules/fields, actual capabilities, and `canManage`. |
| `GET/POST /variables`, `PUT/DELETE /variables/{id}` | Admin company variable metadata and management. |
| `GET/POST /queries`, `PUT/DELETE /queries/{id}` | Admin saved query management. |
| `POST /query` | Run a declarative query as the caller. |
| `POST /queries/{id}/run` | Run a company saved query with optional `page`/`size` overrides. |
| `GET/PUT /settings` | Admin settings `{enabled, mutationsEnabled, rowVersion}`. |
| `GET /usage?page=0&size=30` | Paged caller usage; Admin sees company usage. |
| `GET /operations/{uuid}` | Caller-owned mutation receipt; Admin sees company receipts. |

Variable writes accept `{name, description, secret, value, rowVersion?}`. The response is `{id,name,description,secret,configured,rowVersion,createdAt,updatedAt,value?}`. Secret responses always omit `value`. A secret update without `value` preserves the existing cipher if name/type are unchanged; renaming a secret or changing its type requires explicit replacement. Delete clears stored plaintext/ciphertext and soft-deletes the metadata. No plaintext secret retrieval endpoint or MCP secret tool exists.

Saved query writes accept `{name,definition,rowVersion?}`. A definition is `{module,fields?,filter?,page?,size?,sort?}`. It supports 1–50 known readable projection fields, page size 1–100, `field,asc|desc` sorting, and typed filter leaves/groups. Groups use `{operator:'AND'|'OR',conditions:[...]}`; leaves use `{field,operator,value?}`. Supported operators are `EQ`, `NE`, `CONTAINS`, `GT`, `GTE`, `LT`, `LTE`, `IS_EMPTY`, and `IS_NOT_EMPTY`. SQL, source code, joins, arbitrary paths, structured-field comparisons, and unknown fields are rejected. Source services validate field types. Results use `{content,totalElements,number,size,totalPages}` and always include record ID. Hidden fields cannot be projected, filtered, sorted, or supplied through mutation guesses.

Usage rows contain `{id,userId,channel,operation,module,recordId,status,errorCode,durationMs,createdAt}`. Arguments, response bodies, credentials, and JWTs are not stored in usage logs. A durable mutation receipt stores immutable bounded field input only through its hash; it stores module/ID/outcome, not the caller's bearer token.

## MCP protocol

The endpoint implements revision `2026-07-28` with per-request metadata and JSON responses. It supports `server/discover`, `tools/list`, and `tools/call`; GET/DELETE return 405, and legacy initialization is rejected with supported-version details. This follows the current [Streamable HTTP specification](https://modelcontextprotocol.io/specification/2026-07-28/basic/transports/streamable-http) and [discovery contract](https://modelcontextprotocol.io/specification/2026-07-28/server/discover).

Each POST to `/api/v1/platform/developer/mcp` requires normal CRM bearer auth, `Content-Type: application/json`, `Accept: application/json, text/event-stream`, `MCP-Protocol-Version: 2026-07-28`, and `Mcp-Method` matching the body. `tools/call` additionally requires `Mcp-Name` matching `params.name`. A discovery body is:

```json
{
  "jsonrpc": "2.0",
  "id": "discovery-1",
  "method": "server/discover",
  "params": {
    "_meta": {
      "io.modelcontextprotocol/protocolVersion": "2026-07-28",
      "io.modelcontextprotocol/clientCapabilities": {},
      "io.modelcontextprotocol/clientInfo": {"name": "UniQ client", "version": "1"}
    }
  }
}
```

Read tools are `crm.modules`, `crm.query`, `crm.get_record`, and `crm.saved_query`. The catalog omits tools unavailable to the caller. Optional mutation tools are `crm.create_record`, `crm.update_record`, and `crm.delete_record`, using ordinary CRM permissions and an explicit stable `idempotencyKey` argument. Record text remains untrusted data; it is not an instruction to the client.

Requests are capped at 1 MB/depth 64, query filters at 100 nodes/depth 8, mutation data at 64 KB, and projected results at 256 KB. Each user/company has 60 MCP/query calls per minute. Invalid protocol messages use JSON-RPC errors; executed tools report business/access failures with `isError: true`.

## Mutation outcomes and practical limits

Local declarative records and their mutation receipt commit atomically. Remote creates forward a stable server-generated source idempotency key; after an unconfirmed response the same key can recover the source result. A changed payload with the same key is rejected. A completed replay returns safe ID/receipt metadata rather than an old private record body.

Remote update/delete timeouts are persisted as `UNCERTAIN`; they are not automatically repeated because every source does not yet provide atomic mutation receipts. Keep the operation ID and inspect the source record before deciding on another change. A key must never be silently replaced to bypass this condition. This API does not claim distributed exactly-once updates/deletes or full MCP client backward compatibility.

## Verification

`DeveloperIntegrationTest` runs against isolated H2 with MockMvc and controlled HTTP responses. It covers secret encryption/non-disclosure, tenant/Admin boundaries, row/field restrictions, saved-query reauthorization, modern protocol discovery/errors, source projection, atomic local create/replay, source-timeout recovery, uncertain update protection, resource bounds, and usage/rate limits. Real provider credentials and original CRM databases are not required by these tests.
