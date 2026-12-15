# Observability Platform

Spring Boot 3.5 / Java 25 order service with production-grade observability: secured Actuator,
dependency-aware health probes, Micrometer metrics with exemplars, Prometheus alerting, Grafana,
OpenTelemetry tracing into Tempo, PostgreSQL (Flyway), Redis and Kafka.

| Concern | What's in place |
| --- | --- |
| API | Versioned REST, bounded pagination, OpenAPI/Swagger UI (`/swagger-ui.html`, off in `prod`) |
| Errors | RFC 9457 `application/problem+json` with field errors and `traceId` |
| Security | OAuth2 resource server (JWT/OIDC: issuer, audience, signature, expiry), scope-based method security, RFC 9457 401/403, CORS, audit metrics, deny-by-default |
| Reliability | Optimistic locking (409 on conflict), graceful shutdown, virtual threads |
| Observability | RED metrics + SLO buckets, business counters, traces → Tempo, structured JSON logs |
| Quality gates | Spotless (google-java-format), JaCoCo ≥ 70 % lines, Maven Enforcer, Testcontainers |
| Delivery | Layered non-root image, GitHub Actions CI + Trivy scan, Dependabot, K8s manifests |

## Run locally

Install JDK 25, Maven 3.9+ and Docker. Copy `.env.example` to `.env`, replace each sample value,
then run `docker compose up --build`. This starts the app and its local dependencies and
observability stack. For Maven execution, export the same variables into your shell and run
`mvn spring-boot:run`. The application uses port 8080 and a separate management listener on 8081.

The API accepts OAuth2 bearer tokens. Compose starts Keycloak on http://localhost:8180 with an
`observability` realm and two client-credentials clients: `observability-client` (scopes
`orders:read orders:write`) and `observability-readonly-client` (`orders:read`). Both use
`OBSERVABILITY_CLIENT_SECRET` from `.env`.

```bash
TOKEN=$(curl -s -d grant_type=client_credentials -d client_id=observability-client \
  -d client_secret=YOUR_CLIENT_SECRET \
  http://localhost:8180/realms/observability/protocol/openid-connect/token | jq -r .access_token)
curl -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"customerReference":"demo-customer","amount":25.00}' http://localhost:8080/api/v1/orders
curl -H "Authorization: Bearer $TOKEN" 'http://localhost:8080/api/v1/orders?page=0&size=20'
```

Create returns `201 Created` with `id`, `customerReference`, `amount`, `status: "CREATED"`, and
`createdAt`. Listing returns a page envelope (`content`, `page`, `size`, `totalElements`,
`totalPages`), newest first; `size` is capped at 100. Errors are RFC 9457 problem documents:
invalid input or malformed JSON returns `400` (with per-field `errors`), unknown IDs `404`, and
invalid state transitions or concurrent updates `409`.

Use the returned order ID with `POST /api/v1/orders/{id}/process` or
`POST /api/v1/orders/{id}/payment-failure` to exercise business metrics.

`/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`, and `/actuator/info`
are reachable without credentials. Metrics and diagnostic endpoints require the monitoring role.
Never expose port 8081 to the public internet.

Prometheus: http://localhost:9090. Grafana: http://localhost:3000 (credentials from `.env`), with
Prometheus and Tempo datasources pre-provisioned; traces flow app → OTel Collector → Tempo. Kafka
uses `KAFKA_BOOTSTRAP_SERVERS`.

## Build and quality gates

```bash
mvn verify             # format check, unit + Testcontainers tests, JaCoCo coverage gate
mvn spotless:apply     # auto-format sources
```

Testcontainers tests are skipped when Docker is unavailable. CI (`.github/workflows/ci.yml`) runs
the same `verify`, builds the image and fails on fixable HIGH/CRITICAL vulnerabilities.

## Deploying

`deploy/k8s/deployment.yaml` is a reference manifest: two replicas, zero-downtime rolling updates,
startup/liveness/readiness probes on the management port, non-root read-only filesystem, and a
PodDisruptionBudget. Provide credentials through a `observability-platform-secrets` Secret from
your secret manager.

Readiness covers PostgreSQL, Redis and Kafka. The external API check is reported in `/health` but
deliberately excluded from readiness so a third-party outage cannot take every replica out of
service.

Profiles: `local`, `dev`, `test`, `prod`. Supply credentials via environment or a secret manager in
production. `.env` contains local-only credentials and must not be committed.

## Security model

| Surface | Mechanism |
| --- | --- |
| `/api/**` | OAuth2 JWT bearer tokens. Signature checked against the provider's JWKS; `iss`, `aud` (`observability-api`), `exp` and `nbf` validated. `GET` needs `orders:read`, `POST` needs `orders:write` (`@PreAuthorize`). |
| `/actuator/health/**` | Anonymous, details hidden. For orchestrator probes. |
| other `/actuator/**` | HTTP Basic, `MONITORING` role, internal port 8081 only. For the Prometheus scraper. |
| everything else | Denied. |

The app works with any OIDC provider; Keycloak is only the local default. Configure
`OAUTH2_ISSUER_URI`, `OAUTH2_JWK_SET_URI` and `OAUTH2_AUDIENCE`. Scopes are read from
`scope`/`scp`; roles from Keycloak's `realm_access.roles` or the flat `roles` claim (Entra ID,
Okta, Auth0) and exposed as `ROLE_*`. Failures return RFC 9457 problem documents with an RFC 6750
`WWW-Authenticate` challenge (`invalid_token`, `insufficient_scope`). Every authentication failure
and authorization denial is logged and counted (`security_authentication_failures_total`,
`security_authorization_denied_total`), and Prometheus alerts on spikes. Cross-origin browser
access is off unless `CORS_ALLOWED_ORIGINS` lists origins.

## Diagnostics

- Memory and GC: inspect `jvm.memory.*` and `jvm.gc.*`; compare post-GC occupancy before changing
  heap size.
- Threads/deadlocks: inspect `/actuator/threaddump` for `BLOCKED` threads, repeated stacks, and
  JVM-reported deadlocks. Collect several snapshots for CPU symptoms.
- CPU: compare process and host CPU; repeated hot stacks need profiler confirmation.
- Slow HTTP: inspect request latency histograms and correlate sampled trace IDs with spans.
- Connection pool exhaustion: review `hikaricp.connections.*`, pending/acquisition metrics and
  database active sessions/slow queries.
- Dependency failure: compare readiness state with PostgreSQL, Redis and Kafka logs. Liveness is
  independent of dependency availability.

Kafka consumer lag is sampled every 30 seconds for the configured fixed consumer group
(`KAFKA_LAG_CONSUMER_GROUP`); `kafka.consumer.lag.available` distinguishes unknown/stale data from
zero lag. See [architecture](docs/architecture.md) and
[production diagnostics](docs/production-diagnostics.md).
