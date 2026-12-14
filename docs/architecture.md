# Architecture

```mermaid
flowchart LR
  Client --> Controller --> Service --> Repository --> PostgreSQL
  Service --> Micrometer --> Prometheus --> Grafana
  Service --> Observation --> Collector[OTLP Collector]
  Actuator --> Health[Health indicators]
  Health --> PostgreSQL
  Health --> Redis
  Health --> Kafka
  Health --> ExternalAPI
```

Controllers validate transport input and return DTOs. Services implement transactional business
behavior and update business meters. Repositories own persistence. Management endpoints use a
distinct listener and role. Liveness describes process health; readiness describes whether
dependency-backed work can proceed.
