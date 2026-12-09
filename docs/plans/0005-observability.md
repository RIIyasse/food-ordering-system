---
id: PLAN-0005
title: Collect the metrics and logs on GKE and send the alerts by email
implements: ../adr/0005-observability.md
status: todo
created: 2026-12-09
updated: 2026-12-09
---

# PLAN-0005: Collect the metrics and logs on GKE and send the alerts by email

Implements [ADR-0005](../adr/0005-observability.md).

Starts once the services run on GKE (PLAN-0003, phase 3). Tasks 1 and 2 can be done and checked on kind before.

## Tasks

### 1. Metrics endpoints (checked on kind)
- [ ] Services: Micrometer Prometheus registry; expose `prometheus` next to `health` and `info`; check
      `/actuator/prometheus` has `http_server_requests_seconds_*` and the Kafka listener metrics.
- [ ] Kafka Connect: Strimzi `metricsConfig` with the JMX Prometheus exporter rules for Kafka Connect and Debezium
      (connector and task state, `MilliSecondsBehindSource`, `Connected`).
- [ ] Kafka: Kafka Exporter on in the `Kafka` resource, for `kafka_consumergroup_lag`.
- [ ] PostgreSQL: CloudNativePG metrics on port 9187; check that the replication slot lag and `wal_status` are there,
      or add a custom query (`pg_replication_slots`, `pg_wal_lsn_diff(pg_current_wal_lsn(), confirmed_flush_lsn)`).

### 2. Logs (checked on kind)
- [ ] Put the saga id in the MDC in every Kafka listener (and the order id in `OrderController`), removed after the
      message; check that it appears as a field of the JSON logs.
- [ ] Map the log level to Cloud Logging's `severity` field (PLAN-0003, notes on task 11).

### 3. Collection on GKE
- [ ] `PodMonitoring` resources in `deploy/overlays/gcp` for the services, Kafka Connect, the Kafka Exporter and
      PostgreSQL; scrape interval 60 s.
- [ ] Check the metrics in Cloud Monitoring (Metrics Explorer, PromQL) and the logs in Cloud Logging, by `sagaId`.
- [ ] Measure the ingested samples and log volume of one session, and the cost; drop metrics that no alert or
      dashboard uses.

### 4. Alerts
- [ ] Email notification channel (`gcloud beta monitoring channels create`), its address passed to the script, not
      committed.
- [ ] One PromQL alert policy per alert of ADR-0005, rule 3, in `deploy/gcp/monitoring/*.yaml`;
      `deploy/gcp/monitoring/apply.sh` creates or updates them. Safe to run again.
- [ ] Trigger each alert once on GKE (stop the connector, scale a consumer to zero, ...) and check that the email
      arrives, and the "resolved" one after.

### 5. Runbook
- [ ] `docs/runbook.md`, one entry per alert: meaning, how to check, how to fix. For Debezium: restart a failed task,
      recreate a lost slot, replay the events of a time window.
- [ ] README: link the runbook and the commands to read the logs and metrics.

## Notes

Decisions or findings made while implementing go here.

- 2026-12-09: the Debezium alerts and runbook come from PLAN-0004, task 9, which moved here. Its failover slots,
  WAL size and GKE deployment moved to PLAN-0003.
