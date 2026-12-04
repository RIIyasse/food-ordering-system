---
id: ADR-0003
title: Run the services on Kubernetes, locally on kind and in production on GKE, from one set of Kustomize manifests
status: accepted
services: [customer-service, order-service, payment-service, restaurant-service]
plan: ../plans/0003-kubernetes-deployment.md
created: 2026-12-01
updated: 2026-12-04
supersedes: —
superseded-by: —
---

# ADR-0003: Run the services on Kubernetes, locally on kind and in production on GKE, from one set of Kustomize manifests

## Context

The four services run from the IDE (`bootRun`) against PostgreSQL and Kafka started with docker compose
(`infrastructure/docker-compose`). Each bootstrap module can already build an OCI image with Cloud Native Buildpacks
(`bootBuildImage`), but nothing runs those images. The goal is to run the whole system on a local Kubernetes cluster,
then deploy it to Google Cloud.

The services are not ready for that yet:

- **Every start wipes the data.** Each `init-schema.sql` begins with `DROP SCHEMA ... CASCADE` and
  `spring.sql.init.mode` is `always`: a pod restart, a rescheduling or a second replica deletes the service's data.
- **No health endpoints.** No service has Spring Boot Actuator, so Kubernetes cannot tell a started pod from a ready one.
- **The outbox relays assume one instance.** Every pod runs its relays every second on the same `STARTED` rows: with
  two replicas, each message is sent twice and the status updates hit optimistic locking failures.
- **Configuration points at `localhost`** (database, Kafka brokers, schema registry).
- **order-service reads restaurant-service's schema** (`restaurant.order_restaurant_m_view`), so both must share one
  PostgreSQL instance until the databases are split.
- **A `FAILED` outbox row is never retried** (see PLAN-0001's notes): broker restarts, routine in a cluster, would lose
  messages.

Constraints:

- Local and production must run the **same images and the same manifests**, differing only where the platform does.
- Local must run on a laptop, with no cloud account.
- Production should need as little hand-run infrastructure as possible.
- Secrets (database passwords, `GROQ_API_KEY`) never live in the repository.

## Decision

Package the services as Kubernetes workloads described with **Kustomize**: a `deploy/base` shared by an
`overlays/local` (a **kind** cluster, with PostgreSQL and Kafka run by operators inside it) and an `overlays/gcp`
(**GKE Autopilot**, with **Cloud SQL** and managed services). Traffic enters through the **Gateway API** on both:
Envoy Gateway on kind, GKE's Gateway controller on GCP. Before either, make the services safe to restart and to
replicate.

### Diagram

```mermaid
flowchart LR
    subgraph images[Built once]
        BI[bootBuildImage<br/>4 service images]
    end

    subgraph local[overlays/local: kind]
        LI[Envoy Gateway] --> LCS[customer-service]
        LI --> LOS[order-service]
        LPS[payment-service]
        LRS[restaurant-service]
        LPG[(CloudNativePG<br/>1 cluster, 4 schemas)]
        LK[[Strimzi Kafka<br/>+ Schema Registry]]
    end

    subgraph gcp[overlays/gcp: GKE Autopilot]
        GW[Gateway API<br/>managed TLS] --> GCS[customer-service]
        GW --> GOS[order-service]
        GPS[payment-service]
        GRS[restaurant-service]
        SQL[(Cloud SQL PostgreSQL<br/>via Auth Proxy)]
        GK[[Kafka: Managed Service<br/>or Strimzi]]
        SM[Secret Manager]
    end

    BI -- kind load --> local
    BI -- Artifact Registry --> gcp
```

Rules that come with this decision:

1. **Data survives restarts**: Flyway versioned migrations replace `spring.sql.init`; Hibernate runs with
   `ddl-auto: validate`. Sample data is a migration only the local overlay enables.
2. **Health is visible**: Actuator liveness and readiness probes, and graceful shutdown, on every service.
3. **Configuration from the environment**: a `k8s` Spring profile plus environment variables (Spring's relaxed
   binding) set by the overlays. No address of the platform is hard-coded in `application.yml`.
4. **Several replicas are safe**: the outbox relays claim their rows (`SELECT ... FOR UPDATE SKIP LOCKED`) and
   order-service ignores customer events older than the version it holds. The manifests start with one replica.
5. **One PostgreSQL instance, one schema and one database user per service**, while order-service still reads the
   restaurant view.
6. **Only customer-service and order-service are exposed** outside the cluster; payment-service and
   restaurant-service have no REST API and stay internal.
7. **Secrets come from the platform**: Kubernetes Secrets created by a script locally, Secret Manager on GCP
   (deferred: see the amendment).
8. **Infrastructure as code**: the GCP project, network, GKE, Cloud SQL, Artifact Registry and IAM are Terraform
   (deferred: see the amendment).

### Amendment (2026-12-04): GKE in its cheapest form first

The first GCP deployment is not production: it shows the system running on GKE, at the lowest cost. Until it must be
production-ready, `overlays/gcp` runs:

- **One GKE Autopilot cluster on Spot pods.** The GKE free tier pays the fee of one Autopilot cluster; Spot pods cost
  60 to 91% less, and Kubernetes restarts them when Google takes them back.
- **PostgreSQL with CloudNativePG and Kafka with Strimzi (one KRaft node) inside the cluster**, from the same manifests
  as kind, instead of Cloud SQL and a managed Kafka. Managed Service for Apache Kafka would cost more than the rest
  together, even when idle.
- **`gcloud` scripts (`deploy/gcp`) instead of Terraform**, and Kubernetes Secrets from `create-secrets.sh` instead of
  Secret Manager.

The rest of this decision does not change: the GKE target, the Kustomize overlays, the Gateway API, Artifact Registry.
Cloud SQL, Secret Manager, Terraform and a managed Kafka stay the target for production (PLAN-0003, task 12). The
cluster is deleted after each session; running all the time, it costs about $30 to $70 a month.

## Options considered

| Topic | Option | Verdict | Reason |
|---|---|---|---|
| Local cluster | **kind** | **Chosen** | Runs in Docker, starts in seconds, easy to throw away; `kind load docker-image` needs no registry. |
| | minikube / k3d | Rejected | Equivalent; kind is the most common choice for CI too. |
| Manifests | **Kustomize** base + overlays | **Chosen** | The four services have the same shape; overlays keep local and GCP apart with plain YAML, built into kubectl. |
| | Helm chart | Rejected (for now) | Templating is more than this needs; worth it only if the chart is published or heavily parameterized. |
| Local PostgreSQL | **CloudNativePG** operator | **Chosen** | Declarative cluster, users and backups; same manifest style as the rest. |
| | Bitnami chart | Rejected | Works, but less declarative for users and schemas. |
| Local entry point | **Envoy Gateway** (Gateway API) | **Chosen** | Same `HTTPRoute`s as GKE's Gateway controller; maintained. |
| | ingress-nginx (`Ingress`) | Rejected | Retired by the Kubernetes project in March 2026: no more fixes, security ones included. |
| Local Kafka | **Strimzi** (KRaft) + Confluent Schema Registry | **Chosen** | Topics become `KafkaTopic` resources instead of the compose `init-kafka` script. |
| GCP compute | **GKE Autopilot** | **Chosen** | No nodes to manage, pay per pod. |
| | GKE Standard | Rejected | Node pools to size and upgrade, for no need of this project. |
| | Cloud Run | Rejected | The services are long-running Kafka consumers with scheduled relays, not request-driven. |
| GCP PostgreSQL | **Cloud SQL** + Auth Proxy, Workload Identity | **Chosen** (production; deferred by the amendment) | Managed backups, patches and failover; no database keys in pods. |
| | CloudNativePG on GKE | Rejected (production); **chosen until then** | Same as local, but the database is the part most worth not operating. Cheapest while the deployment is not production. |
| GCP Kafka | Managed Service for Apache Kafka | **To decide** (production) | Least to operate; check that its schema registry works with the Confluent Avro serializers, otherwise keep Confluent Schema Registry in the cluster. |
| | Strimzi on GKE | **Chosen until production**; to decide after | Identical to local; brokers, storage and upgrades are ours to operate. Far cheaper than the managed service. |
| | Confluent Cloud | Rejected (for now) | Fits the Confluent serializers best, but adds a second vendor and billing. |

## Consequences

**Positive**
- The whole system starts on a laptop with one script, the same way it runs in production.
- Pods can restart, move and be upgraded without losing data.
- Production infrastructure is reproducible (Terraform) and mostly managed (GKE Autopilot, Cloud SQL).
- Kafka topics and database users are declared, not created by hand.

**Negative / accepted trade-offs**
- Two operators (CloudNativePG, Strimzi) to learn for the local cluster.
- The local cluster is heavy: 3 Kafka brokers, the schema registry, PostgreSQL and 4 JVM services need several GB of
  RAM. The local overlay may run a single broker.
- No autoscaling yet: the replica count is set by hand in the manifests.
- One shared PostgreSQL instance keeps the coupling between order-service and the restaurant schema.
- Cloud SQL, GKE and managed Kafka have a running cost even when idle.

## Possible later evolution

- Split the databases (one Cloud SQL database per service) once order-service stops reading the restaurant view.
- Horizontal Pod Autoscaling once the relays claim their rows.
- Staged rollouts with Cloud Deploy (dev → staging → prod).
- A Helm chart if the deployment needs to be shared outside this repository.
