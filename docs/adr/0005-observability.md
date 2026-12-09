---
id: ADR-0005
title: Observe the system on GKE with Google Cloud Managed Service for Prometheus, Cloud Logging and Cloud Monitoring alerts sent by email
status: proposed
services: [customer-service, order-service, payment-service, restaurant-service]
plan: ../plans/0005-observability.md
created: 2026-12-09
updated: 2026-12-09
supersedes: —
superseded-by: —
---

# ADR-0005: Observe the system on GKE with Managed Prometheus, Cloud Logging and Cloud Monitoring alerts

## Context

Nothing tells an operator that the system has stopped working. Today:

- The services expose only the Actuator health endpoints, for the Kubernetes probes. They have no metrics endpoint.
- On Kubernetes (`k8s` profile) the services write structured JSON logs to stdout. Nobody collects them: `kubectl logs`
  is the only way to read them, and they are lost with the pod.
- Since ADR-0004, the events leave the services through Debezium in Kafka Connect. When it stops, no service logs an
  error: the orders stay `PENDING`. When it stops for long, its replication slot keeps the WAL and the database disk
  can fill, which stops PostgreSQL.
- PLAN-0003, task 11 lists "metrics to Cloud Monitoring" and some alerts, but no ADR chose the tools.

Constraints:

- GKE Autopilot on Spot pods, at the lowest cost (ADR-0003, amendment of 2026-12-04). Autopilot bills what the pods
  request, so every pod added for monitoring is paid. The cluster is deleted after each session.
- The project has no real users and its data can be recreated. Alerts must protect the system's work (orders that
  stop moving, a disk that fills), not a service-level agreement.
- The same manifests run on kind and GKE (ADR-0003). The application code must not depend on Google Cloud.
- Kafka and PostgreSQL run in the cluster (Strimzi, CloudNativePG), which can both expose Prometheus metrics.

## Decision

On GKE, use **Google Cloud Managed Service for Prometheus** (managed collection, on by default on Autopilot) for the
metrics, **Cloud Logging** for the logs, and **Cloud Monitoring alert policies** written in PromQL, sent **by email**.
On kind, add nothing: the same endpoints exist, and `kubectl` is enough.

Rules:

1. **Prometheus format everywhere.** Every component exposes Prometheus metrics, and `PodMonitoring` resources (in
   `deploy/overlays/gcp`) tell Managed Prometheus what to scrape:
   - the services: `/actuator/prometheus` (Micrometer Prometheus registry), on the same port as the health endpoints;
   - Kafka Connect and the brokers: Strimzi's JMX Prometheus exporter, and the Kafka Exporter for consumer lag;
   - PostgreSQL: CloudNativePG's metrics port (9187), with a custom query for the replication slots if the default
     ones do not cover them.
   No service code knows about Google Cloud: only the overlay does.
2. **Logs are collected, not shipped.** GKE sends every container's stdout to Cloud Logging. The services keep their
   JSON logs, and the Kafka listeners put the saga id in the log context (MDC), so every line written while a message
   is handled carries it and one order can be followed across services. Today the saga id is only in some messages.
3. **Few alerts, each one actionable.** An alert exists only if it has a runbook entry that says what to do. The
   starting set:

   | Alert | Condition (to tune on GKE) | Why |
   |---|---|---|
   | Debezium stopped | connector or task not `RUNNING` for 2 min | no event leaves the services |
   | Slot lag | replication slot lag above 256 MiB for 5 min | the WAL is kept, the disk fills |
   | Slot lost | slot `wal_status` = `lost` | events were dropped: replay needed |
   | Database disk | volume above 80 % | PostgreSQL stops when it is full |
   | Consumer lag | lag of a service's group above 100 for 5 min | a service no longer consumes |
   | HTTP errors | 5xx above 5 % of requests for 5 min | the API fails for customers |

4. **Alerts as files.** Each alert policy is a file in `deploy/gcp/monitoring/` and a script applies them with
   `gcloud monitoring policies`. The policies and the email channel belong to the Google Cloud project, not to the
   cluster, so they survive when the cluster is deleted. Terraform takes them over later (PLAN-0003, task 12).
5. **Runbook.** `docs/runbook.md` has one entry per alert: what it means, how to check it, how to fix it.

### Diagram

```mermaid
flowchart LR
    subgraph gke[GKE Autopilot cluster]
        svc[services<br/>/actuator/prometheus]
        connect[Kafka Connect<br/>JMX exporter]
        kafka[Kafka<br/>Kafka Exporter]
        pg[PostgreSQL<br/>CloudNativePG :9187]
        pm[PodMonitoring]
    end
    gmp[Managed Prometheus]
    logging[Cloud Logging]
    alerts[Cloud Monitoring<br/>alert policies, PromQL]
    mail[email]

    pm -.selects.-> svc & connect & kafka & pg
    svc & connect & kafka & pg -->|scraped| gmp
    svc -->|stdout, JSON| logging
    gmp --> alerts --> mail
```

## Options considered

| Option | Verdict | Reason |
|---|---|---|
| Managed Prometheus + Cloud Logging + Cloud Monitoring alerts | **Chosen** | No monitoring pod to pay or to operate; on by default on Autopilot. Uses the Prometheus format that Strimzi, CloudNativePG and Micrometer already speak. Alerts and history survive the cluster's deletion. |
| Prometheus, Alertmanager and Grafana in the cluster (kube-prometheus-stack) | Rejected | Several pods that Autopilot bills, storage to size, and an Alertmanager to configure for email. Its history is deleted with the cluster. Its one advantage, the same stack on kind, is not needed now. |
| Micrometer's Stackdriver registry (the services push to Cloud Monitoring) | Rejected | Ties the services' code to Google Cloud, and covers only the services: Kafka, Kafka Connect and PostgreSQL would still need Prometheus. |
| OpenTelemetry Collector, metrics, logs and traces | Rejected for now | One more component to run and configure. Traces would help follow a saga, but the saga id in the logs is enough today. |
| Nothing, `kubectl` only | Rejected on GKE; **chosen on kind** | On GKE, nobody watches the cluster, and a filled disk or a stopped connector is found only when an order is stuck. On kind, data is recreated with `down.sh` and `up.sh`. |

## Consequences

**Positive**
- An email arrives when Debezium stops, when the WAL grows, or when a service stops consuming, before the disk fills.
- No monitoring pod in the cluster: the cost is the metrics and logs ingested, not compute.
- The services stay free of Google Cloud code; the Prometheus endpoints also work on kind for a quick `curl`.
- One set of logs for all services, searchable by the `sagaId` field, kept after the pods and the cluster are gone.

**Negative / accepted trade-offs**
- Managed Prometheus bills each sample ingested. The scrape intervals (60 s) and the metrics kept must stay small,
  and the cost must be measured.
- kind has no dashboards and no alerts. A problem there is found by hand.
- The thresholds are guesses until the system has run on GKE. They are tuned then.
- Strimzi's and CloudNativePG's metrics need their exporters on, which adds a little CPU and memory to their pods.

## Possible later evolution

- Traces with OpenTelemetry, one trace per saga across the services and Kafka.
- Dashboards in Cloud Monitoring (as files, like the alerts) or Grafana on Managed Prometheus.
- Other channels than email (Slack, SMS), and alert severities, once someone is on call.
- kube-prometheus-stack on kind, if testing the alerts locally becomes worth it.
- Alerts on business signals: orders `PENDING`, `PAID` or `CANCELLING` for too long (the saga timeout of
  docs/saga.md).
