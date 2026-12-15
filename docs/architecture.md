# Architecture

```mermaid
flowchart LR
  Client -- Bearer JWT --> Controller
  IdP[OIDC provider / Keycloak] -. JWKS .-> Controller
  Client -. client credentials .-> IdP
  Controller --> Service --> Repository --> PostgreSQL
  Service --> Micrometer --> Prometheus --> Grafana
  Service --> Observation --> Collector[OTel Collector] --> Tempo
  Actuator --> Health[Health indicators]
  Health --> PostgreSQL
  Health --> Redis
  Health --> Kafka
  Health -. informational .-> ExternalAPI
  Tempo --> Grafana
```

Controllers validate transport input and return DTOs. Services implement transactional business
behavior and update business meters. Repositories own persistence. Management endpoints use a
distinct listener and role. Liveness describes process health; readiness describes whether
dependency-backed work can proceed.
