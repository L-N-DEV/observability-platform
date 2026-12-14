# Production diagnostics

1. Confirm alerts and recent deployments; find the start time in the metrics timeline.
2. For latency/errors, break down duration and count by route, method, status; use trace IDs from
   structured logs to inspect spans.
3. For high CPU, compare host/process CPU and collect several thread dumps. Repeated hot stacks
   indicate suspects; use a profiler to confirm.
4. For blocked threads/deadlocks, inspect thread states and lock owners. JVM deadlock reports are
   strong evidence; occasional blocked threads can be ordinary contention.
5. For memory pressure, compare heap used/max, post-GC baseline and pause rates. Rising post-GC
   occupancy suggests retention. Secure heap dumps before collection.
6. For DB pool exhaustion, compare active/idle/pending Hikari meters, acquisition latency, DB
   sessions and query durations. Find long transactions before growing the pool.
7. For dependency outages, compare readiness component status with dependency logs and telemetry.
   Verify DNS, credentials, TLS, network and timeout configuration. Do not restart a live process
   solely because a dependency is down.

Thread dumps, environment/configuration endpoints, heap dumps and logs are sensitive operational
data and must remain access-controlled.
