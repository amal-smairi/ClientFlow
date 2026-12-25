## Features

- Secure bootstrap, invitations/recovery, roles, profiles, hierarchy, private sharing and field permissions.
- Accounts, Contacts, Leads, resumable conversion, Deals, pipelines, stage history, forecasts and typed activities.
- Responsive themed shell, onboarding, canonical URLs, saved views, public inquiry forms and a read-only demo.
- Inventory, price/configuration rules, decimal quote/order/invoice totals, idempotent conversion, stock fulfillment and printable HTML documents.
- Campaign membership/opt-outs, scheduled sandbox email, cases/responses/SLA, reports, notifications and durable process execution.
- Platform metadata, attachments, tags, audit logs and recoverable import jobs.
- Published public forms, live source-backed segments and Admin-only scheduled CSV exports.
- Scoped developer queries/MCP, encrypted variables, transparent assistance baselines and optional sandbox text assistance.



## Services

| Service | Port | Responsibility |
| --- | --- | --- |
| discovery-server | 8761 | Optional Eureka registry |
| api-gateway | 8080 | Explicit API routing and request boundary |
| auth-service | 8081 | Identity, access settings, recovery, scoped delegation |
| customer-service | 8082 | Leads, Accounts, Contacts, activities, conversion |
| sales-service | 8083 | Deals, pipelines, stage history, forecasts |
| marketing-service | 8084 | Campaign membership and scheduled delivery |
| support-service | 8085 | Cases, responses and SLA state |
| analytics-service | 8086 | Reports and source-backed dashboards |
| workflow-service | 8087 | Workflows, processes and executions |
| integration-service | 8088 | Connections, receipts and email suppression |
| notification-service | 8089 | Recipient-scoped notifications |
| platform-service | 8090 | Organization, metadata, record tools, imports |
| inventory-service | 8091 | Inventory and CPQ |
| frontend | 5173 | React/Vite; API requests proxy through the gateway |

React 18, Vite 5, Tailwind CSS 3, Spring Boot 2.7.18 and MySQL are retained. Java source targets 8; the acceptance runtime uses JDK 17. REA runs separately under a compatible pinned Node runtime.

## Requirements and setup

- JDK 17 for the documented build and acceptance runtime (Java 8 source target).
- Maven 3, Python 3 and a Node runtime compatible with Vite 5; the browser tooling pins its own Node 24 runtime.
- MySQL 8 for persistent storage. Use a dedicated instance on port 13306 for acceptance tests.

```sh
cd crm
npm ci --prefix frontend
python3 tools/maven_gate.py -B -ntp verify
```

For a local preview, continue with **Isolated preview** below. The frontend sends all `/api` calls through its gateway proxy. The standard gateway port is 8080; the isolated runner uses 18080.

For an existing installation, configure service database URLs (`AUTH_DB_URL` and the corresponding service variables), `CRM_DB_USER`, `CRM_DB_PASSWORD`, and a shared `CRM_JWT_SECRET`. Each service's `application.yml` documents its supported variables. Keep these values in your private process environment or secret manager. Vite does not configure the Java services.

Register the first administrator through the bootstrap registration flow, then sign in at `/login` and complete company setup. There are no committed login credentials. Later users should use the administration/invitation flows. Sample data is an explicit onboarding choice.

## Verify

```sh
python3 tools/maven_gate.py -o -B -ntp verify
npm --prefix frontend run lint
npm --prefix frontend test -- --maxWorkers=1 --minWorkers=1
npm --prefix frontend run build
```

Omit Maven `-o` before dependencies have been downloaded. The wrapper serializes reactors sharing build artifacts. H2 tests cover fresh/legacy migrations, permissions, restart recovery, delivery and calculations; the MySQL gateway journey supplements them.

## Docker, Kafka and Kubernetes

The optional Docker Compose stack adds a single-node Kafka KRaft broker, a local MySQL instance with separate service schemas, the 13 Java services and the built frontend. The database and Kafka use persistent named volumes; `docker compose down` stops containers but preserves their data. Do not use `down -v` unless you explicitly intend to delete those volumes. The application containers are opt-in under the `crm` profile so the default stack starts only the two infrastructure containers on a resource-constrained PC.

Create a local `.env` without committing secrets (PowerShell):

```powershell
function New-HexSecret([int]$size) {
  $bytes = New-Object byte[] $size
  $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
  $rng.GetBytes($bytes)
  $rng.Dispose()
  [BitConverter]::ToString($bytes).Replace("-", "").ToLowerInvariant()
}
$jwtBytes = New-Object byte[] 64
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($jwtBytes)
$rng.Dispose()
$jwt = [Convert]::ToBase64String($jwtBytes).TrimEnd("=").Replace("+", "-").Replace("/", "_")
@"
MYSQL_ROOT_PASSWORD=$(New-HexSecret 32)
CRM_APP_DB_USER=crmapp
CRM_APP_DB_PASSWORD=$(New-HexSecret 32)
CRM_JWT_SECRET=$jwt
MYSQL_PUBLISHED_PORT=13316
"@ | Set-Content -Encoding ascii .env
```

Build the Java JARs first, then build the images:

```powershell
mvn -B -ntp -Pcontainer-images -DskipTests package
docker compose --env-file .env --profile crm build
```

The `container-images` Maven profile writes separate `*-container.jar` artifacts, so packaging does not replace the normal JARs that may be used by a running local demo.

Run the full Compose stack with:

```powershell
docker compose --env-file .env --profile crm up -d
docker compose --env-file .env --profile crm ps
```

Open `http://127.0.0.1:5173`. The gateway is available at `http://127.0.0.1:8080`; MySQL is published on localhost port 13316 by default (not 13306, which is used by the isolated acceptance setup), and Kafka's optional host listener is at `localhost:29092`. To start only infrastructure, omit `--profile crm`. To stop the stack while retaining its databases and Kafka log, run `docker compose --env-file .env --profile crm down`.

`k8s/local/infrastructure.yaml` is a **single-node local-development** MySQL/Kafka manifest, not a production data tier. Create the `crm` namespace by applying it, then create its required credentials and install the application chart. For production, use managed MySQL/Kafka, private TLS/authenticated Kafka, an external secret provider and database credentials restricted to the service schemas:

```powershell
kubectl apply -f k8s/local/infrastructure.yaml
$settings = @{}
Get-Content .env | ForEach-Object {
  if ($_ -match "^(?<key>[^#=]+)=(?<value>.*)$") { $settings[$Matches.key] = $Matches.value }
}
$rootPassword = $settings["MYSQL_ROOT_PASSWORD"]
$appPassword = $settings["CRM_APP_DB_PASSWORD"]
$jwtSecret = $settings["CRM_JWT_SECRET"]
kubectl -n crm create secret generic crm-secrets `
  --from-literal=mysql-root-password="$rootPassword" `
  --from-literal=mysql-app-user=crmapp `
  --from-literal=mysql-app-password="$appPassword" `
  --from-literal=jwt-secret="$jwtSecret" `
  --dry-run=client -o yaml | kubectl apply -f -
helm upgrade --install crm ./charts/crm --namespace crm --wait --timeout 10m
kubectl -n crm port-forward service/frontend 5173:8080
```

The chart defaults to one replica and modest requests/limits. Its shared database credential is for local development; production can override each service's `databaseUserSecretKey` and `databasePasswordSecretKey` with separate least-privilege credentials and set `global.mysql.jdbcQuery` for the managed database's TLS policy. Kafka defaults to plaintext only for the local broker; production should set `global.kafka.securityProtocol` (for example `SASL_SSL`), provide a SASL JAAS secret when required, and provision `crm.domain-events` plus its `.DLT` topic. Workflow and Notification consume in independent consumer groups, while synchronous service calls continue to use the existing HTTP/Feign paths. Docker Desktop Kubernetes shares the local image store; kind/minikube may need an image load.

## Existing databases

Stop application writers and verify a backup before starting the new services against existing data. Flyway migrations and schema validation replace automatic Hibernate updates. Preserve existing database names and credentials. The Customer migration keeps Contact IDs and exposes ambiguous Account matches at `GET /api/v1/accounts/migration-report`.

`CRM_JWT_SECRET` requires at least 64 UTF-8 bytes. Production has no default signing secret. Use the explicit `dev` profile only for local development. Database credentials must be configured for each service. Recovery SMTP and provider live delivery are disabled until explicitly configured; connection status reflects reality.

See [database operations](docs/implementation/DATABASE.md). Do not point the acceptance runner at the normal database port.

## Isolated preview

Use a separate MySQL instance on port 13306, then:

```sh
python3 tools/maven_gate.py -B -ntp package -DskipTests
python3 tools/teststack.py start --mysql /path/to/mysql
CRM_GATEWAY_URL=http://127.0.0.1:18080 npm --prefix frontend run dev
```

The runner creates only `uniq_acceptance_*` schemas, binds to localhost, uses immutable copies of JARs and keeps secrets/logs in ignored `.runtime/`. It never drops schemas or enables external delivery. Register the isolated administrator in the UI and finish company setup. Sample records require an explicit choice.

```sh
python3 tools/teststack.py status
python3 tools/teststack.py stop
```

The acceptance scripts exercise the private fixture company. Its credentials are not committed. Evidence contains request outcomes and record IDs, never passwords or capability tokens:

```sh
python3 tools/acceptance_journey.py --fixture /private/path/browser-fixture.json
python3 tools/acceptance_communications.py --fixture /private/path/browser-fixture.json
python3 tools/acceptance_platform.py --fixture /private/path/browser-fixture.json
python3 tools/acceptance_permissions.py --fixture /private/path/browser-fixture.json
python3 tools/acceptance_marketing_exports.py --fixture /private/path/browser-fixture.json
```

Invitation/recovery transport testing uses `tools/smtp_fixture.py` on localhost:11025 and the explicit `CRM_TEST_MAIL_ENABLED=true` test-stack setting. Run `tools/acceptance_identity.py` against that private fixture. The sink stores messages privately and never relays them. Live provider flags remain disabled; report exports and attachments stay under the selected test namespace.




