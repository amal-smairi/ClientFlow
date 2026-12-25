# CRM frontend

React 18, Vite 5, Tailwind CSS 3, and React Router 6. Install the locked dependencies with `npm ci`.

```sh
npm run dev
npm run lint
npm test
npm run build
```

Vite proxies same-origin `/api` traffic to `http://localhost:8080`. Set `CRM_GATEWAY_URL` when using an isolated gateway, for example `CRM_GATEWAY_URL=http://127.0.0.1:18080 npm run dev`. Production hosting must serve `index.html` for client routes and route `/api` to the gateway. API clients, authentication recovery, session-expiry handling, and legacy helper exports live in `src/services/api.js`.

The supplied design tokens are in `src/design/tokens.json`. `applyTokens.js` maps token values into CSS variables, and the Tailwind 3 configuration consumes those values. The shell uses a 240px desktop sidebar, 48px top bar, responsive mobile drawer, and shared controls in `components/ui/Primitives.jsx`. Signifier/Sohne fall back to Georgia and system sans-serif when the licensed fonts are unavailable.

`/demo` is an isolated, read-only fixture workspace. Real CRM routes live under `/dashboard`. Module lists, forms, records, line items, saved views, imports, notes, attachments, timelines, tags, sharing, and legacy redirects share `ModuleWorkspace.jsx`. Server metadata supplies canonical API paths, fields, permission names, and actual capabilities. The frontend additionally respects hidden/read-only fields, server record-access responses, and inventory document lifecycle restrictions; authorization is enforced by the services.

Onboarding persists company settings and an explicit sample-data choice. Imports and sample-data operations display durable server job receipts. Email, integrations, workflows, processes, campaigns, reports, Developer Hub, schema publishing, and Intelligence use their real `/api/v1` services and surface validation or availability failures. Webforms provide a field/consent editor, explicit frozen publication, and `/forms/:token` submissions with opaque receipt tracking. Segments resolve current permitted source records. Administrator report schedules create downloadable CSV jobs with actual receipts and retained history; they do not send email. Sandbox receipts are distinct from successful live delivery. Secret developer values are never loaded into the editor; an omitted replacement preserves the server value.

Advanced features retain explicit limits. Core metadata overlays do not add runtime fields; layout/view definitions remain configuration only. Journeys, autonomous agents, generated experiences, vision/transcription, isolated custom functions, and embedded widgets remain planned where the services report them unavailable. Built-in Intelligence methods are deterministic assistance; insufficient data and disconnected providers do not produce invented predictions or text.

Vitest/Testing Library checks meaningful interactions including conversion retries, durable import jobs, source failures, schema version conflicts, secret preservation, access-policy presentation, mobile navigation, public forms, unsubscribe, process transitions, and sandbox AI status. Browser evidence from disposable fixtures is kept in the repository’s `docs/implementation/evidence` directory. These checks do not establish complete Zoho parity or exhaustive accessibility coverage.
