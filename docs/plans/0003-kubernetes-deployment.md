---
id: PLAN-0003
title: Run the services on local Kubernetes (kind), then deploy them to GKE
implements: ../adr/0003-kubernetes-deployment.md
status: todo
created: 2026-12-01
updated: 2026-12-01
---

# PLAN-0003: Run the services on local Kubernetes, then on GKE

Implements [ADR-0003](../adr/0003-kubernetes-deployment.md).

Order: phase 0 (tasks 1–3), phase 1, then task 4 of phase 0, phases 2 and 3, phase 4.

## Tasks

### Phase 0: make the services safe to restart (all services)

#### 1. Flyway instead of `spring.sql.init`
- [ ] Add Flyway to each bootstrap module.
- [ ] Turn each `init-schema.sql` into `V1__init.sql`, without the `DROP SCHEMA` / `DROP TYPE` lines.
- [ ] Move the sample data (`init-data.sql`, `init-customer-data.sql`) to a migration location only the local
      overlay enables (e.g. `classpath:db/sample-data`).
- [ ] `spring.jpa.hibernate.ddl-auto: validate`; remove `spring.sql.init`.
- [ ] restaurant-service's migration creates the `order_restaurant_m_view` view and grants order-service's user
      `SELECT` on it.
- [ ] Integration tests still pass on Testcontainers (they now run the migrations).

#### 2. Actuator and graceful shutdown
- [ ] Add `spring-boot-starter-actuator` to each bootstrap module.
- [ ] Expose only `health` (with the `liveness` and `readiness` groups) and `info`.
- [ ] `server.shutdown: graceful` and a `spring.lifecycle.timeout-per-shutdown-phase`.

#### 3. Configuration from the environment
- [ ] A `k8s` profile per service (`application-k8s.yml`): `show-sql: false`, INFO logging, JSON logs.
- [ ] Document the environment variables each service reads: datasource URL, user and password, Kafka bootstrap
      servers, schema registry URL, `GROQ_API_KEY` (order-service).

#### 4. Outbox relays safe with several replicas
- [ ] Make each relay claim its rows (`SELECT ... FOR UPDATE SKIP LOCKED`, or ShedLock on the scheduled method).
- [ ] Retry `FAILED` outbox rows instead of leaving them forever (see PLAN-0001's notes), with the consumer guard
      against older events.
- [ ] Concurrency test: two relays on the same table send each row once.

### Phase 1: local Kubernetes (kind)

#### 5. Cluster and platform
- [ ] `deploy/local/kind-config.yaml` (ports 80/443 mapped for the ingress).
- [ ] Install ingress-nginx, the CloudNativePG operator and the Strimzi operator (pinned versions).
- [ ] PostgreSQL `Cluster`: one instance, one database, one user and schema per service.
- [ ] Strimzi `Kafka` in KRaft mode (1 broker locally to save RAM) and `KafkaTopic`s: `payment-request`,
      `payment-response`, `restaurant-approval-request`, `restaurant-approval-response`, `customer`.
- [ ] Confluent Schema Registry `Deployment` and `Service`.

#### 6. Service manifests (`deploy/base`)
- [ ] Per service: `Deployment` (1 replica, probes, resource requests and limits, `SPRING_PROFILES_ACTIVE=k8s`),
      `Service`, `ConfigMap` for addresses, `Secret` reference for passwords.
- [ ] `Ingress` for customer-service and order-service only.
- [ ] `kustomization.yaml` with the image names as `images:` entries, so overlays change only the registry and tag.

#### 7. Local overlay and script
- [ ] `deploy/overlays/local`: in-cluster addresses, sample-data migrations on, secrets from a git-ignored `.env`.
- [ ] `deploy/local/up.sh`: create the cluster, install the operators, wait for them, `bootBuildImage` the four
      services, `kind load docker-image`, `kubectl apply -k deploy/overlays/local`, wait for readiness.
- [ ] `deploy/local/down.sh`: delete the cluster.
- [ ] README: how to run it, and the customer → order curl check against the ingress.

### Phase 2: Google Cloud foundations (Terraform, `deploy/terraform`)

#### 8. Project and platform
- [ ] Decide the Kafka option (Managed Service for Apache Kafka or Strimzi on GKE), and record it in this plan's notes.
- [ ] VPC and subnet, GKE Autopilot cluster with Workload Identity.
- [ ] Artifact Registry repository for the images.
- [ ] Cloud SQL for PostgreSQL (private IP), one database user per service.
- [ ] Kafka cluster and topics (managed service, or Strimzi as locally); schema registry.
- [ ] Secret Manager secrets: database passwords, `GROQ_API_KEY`; Google service accounts bound to the Kubernetes
      service accounts.
- [ ] Remote Terraform state in a GCS bucket.

### Phase 3: deploy to GKE

#### 9. GCP overlay
- [ ] `deploy/overlays/gcp`: Artifact Registry images, Cloud SQL Auth Proxy sidecar (or the Java connector), Kafka and
      schema registry addresses, secrets from Secret Manager, larger resource requests.
- [ ] Gateway API `Gateway` + `HTTPRoute`s with a Google-managed certificate for customer-service and order-service.
- [ ] Sample-data migrations off.
- [ ] Deploy, then run the customer → order check against the public URL.

### Phase 4: CI/CD and operations

#### 10. Pipeline
- [ ] On every push: `./gradlew build` (tests on Testcontainers).
- [ ] On `master`: `bootBuildImage --publishImage` to Artifact Registry, tagged with the commit SHA.
- [ ] Deploy with `kubectl apply -k deploy/overlays/gcp` (or Cloud Deploy for staged rollouts).

#### 11. Observability
- [ ] Micrometer metrics to Cloud Monitoring; JSON logs to Cloud Logging, searchable by saga id.
- [ ] Alerts: outbox rows `STARTED` for more than a minute or `FAILED`, consumer lag, 5xx rate.

## Notes

Decisions or findings made while implementing go here.
