---
id: PLAN-0003
title: Run the services on local Kubernetes (kind), then deploy them to GKE
implements: ../adr/0003-kubernetes-deployment.md
status: in-progress
created: 2026-12-01
updated: 2026-12-09
---

# PLAN-0003: Run the services on local Kubernetes, then on GKE

Implements [ADR-0003](../adr/0003-kubernetes-deployment.md).

Order: phase 0, phase 1, phases 2 and 3, phase 4.

## Tasks

### Phase 0: make the services safe to restart (all services)

#### 1. Flyway instead of `spring.sql.init`

Goal: a service started twice in a row keeps the rows created between the two starts.

Dependencies
- [x] `libs.versions.toml`: `springBootStarterFlyway` (`org.springframework.boot:spring-boot-starter-flyway`) and
      `flywayDatabasePostgresql` (`org.flywaydb:flyway-database-postgresql`), both versioned by the Spring Boot BOM.
- [x] Add both to the four `*-bootstrap` modules.

Versioned migrations (`src/main/resources/db/migration/V1__init.sql`)
- [x] Move each schema script: `init-schema.sql` (customer, payment, restaurant), `init-order-schema.sql` (order).
- [x] Remove every `DROP SCHEMA / TABLE / TYPE / MATERIALIZED VIEW / FUNCTION / TRIGGER` line.
- [x] Remove `CREATE SCHEMA` (Flyway creates the schema) and `CREATE EXTENSION "uuid-ossp"` (not used; needs
      privileges a per-service database user will not have).
- [x] Qualify the enum types with their schema (`"order".order_status`, `payment.outbox_status`, ...).
- [x] restaurant-service's `V1` keeps the `order_restaurant_m_view` materialized view, its refresh function and trigger.

Flyway and Hibernate configuration (each `application.yml`)
- [x] `spring.flyway.default-schema` and `spring.flyway.schemas` set to the service's schema, so each service has its own
      `flyway_schema_history` in the shared database.
- [x] `spring.flyway.locations: classpath:db/migration`.
- [x] `spring.jpa.hibernate.ddl-auto: validate`.
- [x] Remove the `spring.sql.init` block.

Seed data (opt-in)
- [x] Move `init-data.sql` / `init-customer-data.sql` to `db/seed-data/R__seed_data.sql`, every insert with
      `ON CONFLICT (id) DO NOTHING`.
- [x] `application-dev.yml` per service: `spring.flyway.locations: classpath:db/migration,classpath:db/seed-data`.
- [x] `bootRun` activates the `dev` profile (`args("--spring.profiles.active=dev")` in each bootstrap
      `build.gradle.kts`). The local overlay does not activate `dev`: it sets `SPRING_FLYWAY_LOCATIONS` (task 7); the
      GCP overlay never adds the seed data.

Tests
- [x] `RestaurantApprovalRequestConcurrencyIT` sets `spring.flyway.locations` with `db/seed-data` (it uses the seed rows).
- [x] order-service: test-only `src/test/resources/db/test-stubs/R__restaurant_view_stub.sql` creating the
      `restaurant` schema and an `order_restaurant_m_view` with the same columns; `CustomerSyncIT` and
      `OrderSagaConcurrencyTest` add that location (Hibernate validates order-service's `RestaurantEntity`).
- [x] Fix what `validate` reports instead of turning it off. (It reported nothing: the materialized view and the
      enum columns pass as they are.)
- [x] Restart test per service (`CustomerRestartIT`, `OrderRestartIT`, `PaymentRestartIT`, `RestaurantRestartIT`),
      on a shared `RestartKeepsDataIT` in `common:common-test`: start the service, insert a row, stop, start again on
      the same database, the row is still there. Tagged `restart`.
- [x] `./gradlew build` passes.

Documentation
- [x] README: drop the four schemas once on an existing docker-compose database (Flyway refuses a non-empty schema
      without history table); never edit an applied `V` file, add a new one; migrations must work with the previous
      release's code (rolling updates).
- [x] PLAN-0002: the `order_status_history` table becomes a `V2__order_status_history.sql` migration, not an edit of
      `init-order-schema.sql`.

#### 2. Actuator and graceful shutdown
- [x] Add `spring-boot-starter-actuator` to each bootstrap module, and `spring-boot-starter-web` to payment-service and
      restaurant-service (no REST API, but the probes need an HTTP server).
- [x] Expose only `health` (with the `liveness` and `readiness` groups, `probes.enabled` so they also answer outside
      Kubernetes) and `info` (build info from `springBoot.buildInfo`, without the build time).
- [x] `server.shutdown: graceful` and `spring.lifecycle.timeout-per-shutdown-phase: 20s` (below the default 30s
      `terminationGracePeriodSeconds`).
- [x] `GlobalExceptionHandler` answers 404 for an unknown URL (`NoResourceFoundException`) instead of 500.
- [x] Health test per service (`*HealthEndpointsIT`, on a shared `HealthEndpointsIT` in `common:common-test`): the
      probes and `info` answer 200, `env` and `beans` answer 404.

#### 3. Configuration from the environment
- [x] A `k8s` profile per service (`application-k8s.yml`): `show-sql: false`, INFO logging, JSON logs (ECS), Hikari
      `maximum-pool-size: 5` and `minimum-idle: 2`.
- [x] `application.yml` without addresses or passwords: the `localhost` ones move to the `dev` profile; the datasource
      URL keeps the schema and its parameters, with `${database.host}`, `${database.port:5432}` and `${database.name}`
      for the address.
- [x] Document the environment variables each service reads (README, "Configuration"): `DATABASE_HOST`,
      `DATABASE_PORT`, `DATABASE_NAME`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`,
      `KAFKA_CONFIG_BOOTSTRAP_SERVERS`, `KAFKA_CONFIG_SCHEMA_REGISTRY_URL`, `GROQ_API_KEY` (order-service).
- [x] Tests set placeholder Kafka addresses (`NoKafka` in `common:common-test`).
- [x] Checked by hand: payment-service started from the environment variables alone with the `k8s` profile, logged
      JSON only, and stopped at startup without `KAFKA_CONFIG_BOOTSTRAP_SERVERS` or `DATABASE_HOST`.

#### 4. Outbox relays safe with several replicas
- [x] Make each relay claim its rows: one transaction per run claims the oldest `STARTED` rows
      (`FOR UPDATE SKIP LOCKED`, `outbox-relay.batch-size`, 50), sends them together, waits for Kafka's
      acknowledgements (`outbox-relay.send-timeout`, 5 s) and records `COMPLETED` or `FAILED` before committing. The
      publishers return a `CompletableFuture<OutboxStatus>` instead of calling back (`awaitSends` in `outbox`).
- [x] Retry the rows Kafka does not acknowledge: they stay `STARTED` with one more `attempts` (`V2__outbox_attempts.sql`
      in each service) and the next run sends them again; after `outbox-relay.max-attempts` (10) they are `FAILED` and
      no longer sent. `FAILED` now means "given up", the signal for the phase 4 alert.
- [x] Consumer guard against older customer events (`V3__customer_version.sql` in customer-service and
      order-service): customer-service's `customers.version` is JPA's optimistic lock and each event carries the
      version its change gives (Avro field `version`, default 0). order-service's upsert writes only a higher version,
      and a delete keeps the row as `deleted = true`, so a late update cannot bring the customer back. customer-service
      can now run several replicas.
- [x] Concurrency test: two relays on the same table send each row once (`TwoRelays` in `common:common-test`, one test
      per relay). Checked by breaking the query: without `SKIP LOCKED` the rows end `FAILED`, without a lock they are
      sent twice and the status update fails on the version.

### Phase 1: local Kubernetes (kind)

#### 5. Cluster and platform
- [x] `deploy/local/kind-config.yaml`: cluster `food-ordering`, the laptop's 80/443 (127.0.0.1 only) mapped to the
      node's 30080/30443.
- [x] Envoy Gateway v1.10.0 (`install.yaml`, server-side apply) and `deploy/local/envoy-gateway`: an `EnvoyProxy`
      putting the proxy behind a NodePort Service on 30080, the `envoy` `GatewayClass`, and the `food-ordering`
      `Gateway` (HTTP on 80) in the `food-ordering` namespace. `curl localhost` answers 404 (no route yet).
- [x] CloudNativePG v1.30.2 (`cnpg-1.30.2.yaml`, server-side apply) and `deploy/local/postgresql`: `Cluster`
      `food-ordering-db` (PostgreSQL 18, one instance, 1 Gi), database `food_ordering`, Service `food-ordering-db-rw`.
      `postInitApplicationSQL` creates the roles `<service>_service`, one schema per service owned by its role, and
      order-service's read access to the restaurant schema; `managed.roles` gives the roles their login and password.
- [x] `deploy/local/create-secrets.sh`: `db-<service>-service` Secrets (basic-auth, random password, kept when they
      exist) and `groq` (`GROQ_API_KEY` from the git-ignored `deploy/local/.env`).
- [x] Strimzi 1.3.1 (`strimzi-cluster-operator-1.3.1.yaml`, installed in `food-ordering`: it watches its own
      namespace) and `deploy/local/kafka`: `Kafka` `kafka` (Kafka 4.3.2, KRaft) with one `KafkaNodePool` node that is
      both controller and broker (512 MB heap), plain listener `kafka-kafka-bootstrap:9092`, internal topics with one
      replica.
- [x] `KafkaTopic`s with 3 partitions and 1 replica: `payment-request`, `payment-response`,
      `restaurant-approval-request`, `restaurant-approval-response`, `customer`.
- [x] Confluent Schema Registry 8.4.1 `Deployment` and `Service` (`http://schema-registry:8081`), `_schemas` with one
      replica, `enableServiceLinks: false`.

#### 6. Service manifests (`deploy/base`)
- [x] Per service: `Deployment` (1 replica, startup/liveness/readiness probes on Actuator, 250m CPU and 768 Mi
      requested, 1 Gi limit, `SPRING_PROFILES_ACTIVE=k8s`, `BPL_JVM_THREAD_COUNT=100`), the addresses from the
      overlay's `platform` ConfigMap (`envFrom`), the database user from `db-<service>-service`, `GROQ_API_KEY` from
      `groq` (order-service). A `Service` only for customer-service and order-service.
- [x] `HTTPRoute`s for customer-service (`/customers`) and order-service (`/orders`) only, attached to the
      `food-ordering` `Gateway`.
- [x] `kustomization.yaml` with the image names as `images:` entries, so overlays change only the registry and tag.

#### 7. Local overlay and script
- [x] `deploy/overlays/local`: the `platform` ConfigMap with the in-cluster addresses (`food-ordering-db-rw`,
      `kafka-kafka-bootstrap:9092`, `http://schema-registry:8081`) and the seed data (`SPRING_FLYWAY_LOCATIONS` with
      `db/seed-data`, not the `dev` profile); secrets from `create-secrets.sh` (random passwords, `.env` for Groq).
- [x] `deploy/local/up.sh`: create the cluster, install the operators, wait for them, create the secrets, start the
      platform and wait for it, `bootBuildImage` the four services (`SKIP_BUILD=1` to skip), `kind load docker-image`,
      `kubectl apply -k deploy/overlays/local`, restart the Deployments that already existed, wait for the rollouts.
      Checked from an empty machine state (no cluster) and again on the running cluster (113 s with `SKIP_BUILD=1`).
- [x] `deploy/local/down.sh`: delete the cluster.
- [x] README ("Run on local Kubernetes (kind)"): how to run it, and the saga check against `http://localhost`:
      an order for the demo customer goes PENDING → PAID → APPROVED; a customer created through customer-service is
      accepted by order-service; orders survive a restart of the services.

### Phase 2: Google Cloud platform (`gcloud` scripts, `deploy/gcp`, no Terraform yet)

Cheapest setup for now (see notes, 2026-12-04): one GKE Autopilot cluster on Spot pods, with PostgreSQL
(CloudNativePG) and Kafka (Strimzi) inside it, as on kind. Managed services and Terraform come later (task 12).

#### 8. Project and platform
- [x] Decide the Kafka option: Strimzi on GKE, one KRaft node, as locally (notes, 2026-12-04).
- [ ] `deploy/gcp/up.sh` with `gcloud`: enable the `container` and `artifactregistry` APIs, create the GKE Autopilot
      cluster `food-ordering` (one per billing account: the free tier pays its cluster fee) with the Gateway API on,
      `get-credentials`. Safe to run again, like `deploy/local/up.sh`.
- [ ] Artifact Registry Docker repository `food-ordering`, in the cluster's region;
      `gcloud auth configure-docker <region>-docker.pkg.dev`.
- [ ] Operators as in `deploy/local/up.sh`: CloudNativePG, Strimzi in `food-ordering`. No Envoy Gateway: GKE's Gateway
      controller takes its place.
- [ ] Secrets with `deploy/local/create-secrets.sh` (it uses the current context), not Secret Manager.
- [ ] Platform: `deploy/local/postgresql` and `deploy/local/kafka` through a `deploy/gcp` kustomization that patches
      them (Spot pods, resource requests). Move them to a shared folder if the patches get large.
- [ ] Kafka Connect and the outbox connector as on kind (ADR-0004), applied after the publication like `up.sh` does;
      measure the added cost.
- [ ] WAL size: lower `max_wal_size` or enlarge the PostgreSQL volume, so the WAL kept by the slot cannot fill the
      disk (PLAN-0004, notes on task 1: today `max_wal_size` is 1 GB, as large as the volume).
- [ ] Failover slots (`slot.failover: true` in the connector, CloudNativePG replica slot sync) before the database
      has more than one instance; until then a failover loses the slot.
- [ ] `deploy/gcp/down.sh`: delete the cluster, then check that no disk or load balancer is left
      (`gcloud compute disks list`, `gcloud compute forwarding-rules list`): they are billed on their own.

### Phase 3: deploy to GKE

#### 9. GCP overlay
- [ ] `deploy/overlays/gcp`: Artifact Registry images (`images:`), the same in-cluster addresses as the local
      `platform` ConfigMap, seed data off (`db/seed-data` not in `spring.flyway.locations`).
- [ ] Spot pods for every workload (`nodeSelector: cloud.google.com/gke-spot: "true"`) and small requests: Autopilot
      bills what the pods request.
- [ ] Gateway API `Gateway` with a GKE `GatewayClass` (external HTTP) and the base's `HTTPRoute`s. HTTPS with a
      Google-managed certificate once there is a domain. The load balancer costs about $18 a month: for short tests,
      `kubectl port-forward` is enough.
- [ ] Build and push: `bootBuildImage --publishImage` with the Artifact Registry image name, tagged with the commit SHA.
- [ ] Deploy, then run the customer → order check against the public URL (or the port-forward).

### Phase 4: CI/CD and operations

#### 10. Pipeline
- [ ] On every push: `./gradlew build` (tests on Testcontainers).
- [ ] On `main`: `bootBuildImage --publishImage` to Artifact Registry, tagged with the commit SHA.
- [ ] Deploy with `kubectl apply -k deploy/overlays/gcp`.

#### 11. Observability
- [ ] Metrics, logs and alerts: see [ADR-0005](../adr/0005-observability.md) and
      [PLAN-0005](0005-observability.md). The alert on outbox rows `STARTED` or `FAILED` is gone with the relays
      (ADR-0004).

#### 12. Later: managed and reproducible (when the cost is worth it)
- [ ] Terraform (`deploy/terraform`, state in a GCS bucket) for the project, network, cluster, registry and IAM.
- [ ] Cloud SQL for PostgreSQL (private IP) with the Auth Proxy and Workload Identity, instead of CloudNativePG. It
      needs the same schema and grant SQL as `deploy/local/postgresql`.
- [ ] Secret Manager for the database passwords and `GROQ_API_KEY`.
- [ ] Managed Service for Apache Kafka, if its schema registry works with the Confluent Avro serializers.
- [ ] Regular pods instead of Spot, more replicas, Cloud Deploy for staged rollouts.

## Notes

Decisions or findings made while implementing go here.

- 2026-12-02, Flyway over Liquibase: the schema is already PostgreSQL SQL (enum types, materialized view, trigger,
  `plpgsql` function), so the scripts become `V1` with few changes; its PostgreSQL advisory lock is freed when a pod
  dies, where Liquibase's lock row can stay. Rollbacks are new forward migrations.
- 2026-12-02, no `baseline-on-migrate`: it would mark `V1` applied without checking the existing schema matches it.
- 2026-12-02, seed data is a repeatable migration (`R__`), not `V1_1`: adding `db/seed-data` to a database already
  past `V2` would fail Flyway's validation with a versioned file.
- 2026-12-02, profile `dev` and folder `db/seed-data`: `dev` is the profile for the developer's machine (bootRun, IDE)
  and will take the `localhost` addresses out of `application.yml` in task 3. The kind cluster never activates it,
  otherwise those addresses would override the in-cluster ones; it adds the seed data with `SPRING_FLYWAY_LOCATIONS`.
  Tests set `spring.flyway.locations` themselves instead of activating `dev`.
- 2026-12-02, restart test: it starts the whole service twice (not only Flyway), so it catches any config that wipes
  data at startup (`spring.sql.init` with a DROP, `ddl-auto: create`, a DELETE in the seed data); checked by setting
  `ddl-auto: create`, which makes it fail. It runs in every build (four extra starts, a few seconds). If the build gets
  slow, phase 4 can move the `restart` tag to its own CI job with a path filter (`application*.yml`, `db/**`, `*.sql`,
  `build.gradle.kts`, `libs.versions.toml`), still run on every push to `main`.
- 2026-12-02, start order: with `validate`, order-service does not start before restaurant-service has created
  `order_restaurant_m_view`; in Kubernetes it restarts until then. Goes away when the view does.
- 2026-12-02, connections: set `spring.datasource.hikari.maximum-pool-size` (~5) and `minimum-idle` in the `k8s`
  profile (task 3); services × replicas × pool size must stay under PostgreSQL's `max_connections`. A pooler
  (CloudNativePG `Pooler` / PgBouncer) only if that total gets close; Flyway would then bypass it (`spring.flyway.url`)
  because its advisory lock needs a session.
- 2026-12-03, datasource address as three variables (`DATABASE_HOST`, `DATABASE_PORT`, `DATABASE_NAME`) rather than a
  whole `SPRING_DATASOURCE_URL`: the URL's `currentSchema` and `stringtype=unspecified` are the service's, not the
  platform's, and an overlay that forgot them would break the enum columns. Fits CloudNativePG's per-user secrets
  (`host`, `port`, `dbname`) and the Cloud SQL Auth Proxy (`localhost`). Spring Boot leaves an unresolved placeholder
  as is: a missing `DATABASE_HOST` stops the service with `UnknownHostException: ${database.host}`.
- 2026-12-03, relays claim their rows in the service (`FOR UPDATE SKIP LOCKED`) rather than: rows owned by the
  instance that wrote them (a replaced pod leaves its rows unsent, and taking them over needs the same locks); or one
  separate relay application per service (Kubernetes does not guarantee a single instance, so it still needs a lock,
  plus four more deployables reading the services' tables). Change data capture (Debezium's outbox router) would
  remove the polling: a later ADR if the outbox becomes central.
- 2026-12-03, the relay waits for the acknowledgements inside its transaction instead of updating the row in Kafka's
  callback: with the callback, a row stayed `STARTED` until Kafka answered and the next run (one second later) sent it
  again, even with one instance. The cost: a run holds one connection and its rows' locks until Kafka answers, at most
  `send-timeout`; a saga step updating one of those rows waits for the commit.
- 2026-12-03, a send not acknowledged within `send-timeout` is `FAILED`, and one that could not be sent at all (the
  record could not be built, the schema registry is down) stays `STARTED` for the next run, as before. The re-send of
  an already answered request (payment and restaurant services) no longer updates the row: it was sent once.
- 2026-12-03, customer versions from customer-service, not timestamps: two changes in the same millisecond, or two
  pods with different clocks, cannot be ordered by time; the optimistic lock makes each version unique. A delete
  is the version after the last update, so it wins over any update sent before it. `V3` is taken in customer-service
  and order-service: PLAN-0002's history table becomes `V4`.
- 2026-12-03, retry by staying `STARTED` rather than a separate `FAILED` retry with `next_attempt_at`: the claim query
  does not change, and the run spacing (one second, or the send timeout while Kafka is down) is enough of a delay.
  The attempt counter stops a message Kafka never accepts (too large, a topic the service may not write) from being
  sent forever, and makes stuck rows visible. A record that cannot be built or sent at all counts as a failed attempt
  too. `V2` is taken by this migration in every service: PLAN-0002's history table becomes `V3`.
- 2026-12-03, JSON logs in the Elastic Common Schema: Cloud Logging reads the JSON fields but takes the severity from
  a `severity` field, not ECS's `log.level`. Phase 4 (task 11) maps it (`logging.structured.json.rename`, or a custom
  format) so GKE shows warnings and errors with their level.
- 2026-12-03, Envoy Gateway instead of ingress-nginx: ingress-nginx was retired in March 2026. Envoy Gateway
  implements the Gateway API, which GKE's Gateway controller also does, so the `HTTPRoute`s are the same on both
  platforms and only the `GatewayClass` changes.
- 2026-12-03, kind has no load balancer: the `EnvoyProxy` makes the proxy's Service a NodePort with a fixed port (30080),
  the one `kind-config.yaml` maps to the laptop's port 80. Its patch merges by `port`, so it lists only the ports the
  `Gateway` has a listener for: 443 → 30443 comes with an HTTPS listener (a patched port without a listener makes
  the Service invalid). The mappings listen on 127.0.0.1 only, so other machines on the network cannot reach them.
- 2026-12-03, the platform creates the schemas, not Flyway: each service's user owns its schema and nothing else, and
  `ALTER DEFAULT PRIVILEGES FOR ROLE restaurant_service IN SCHEMA restaurant GRANT SELECT ON TABLES TO order_service`
  lets order-service read the view restaurant-service's Flyway creates later. A grant in a restaurant-service migration
  would name a user that does not exist on docker compose (everything runs as `postgres` there). Cloud SQL (phase 2)
  needs the same SQL. Users are `<service>_service`: `order` is a reserved word.
- 2026-12-03, the Strimzi operator runs in `food-ordering`, next to the Kafka cluster: by default it watches only its own
  namespace, and watching another one needs extra RoleBindings there. Fine for a disposable local cluster.
- 2026-12-03, the schema registry Deployment sets `enableServiceLinks: false`: Kubernetes would otherwise add
  `SCHEMA_REGISTRY_PORT=tcp://...` for its Service, which the image reads as a setting and refuses.
- 2026-12-03, payment-service and restaurant-service get no `Service`: nothing calls them over HTTP (the kubelet
  calls the probes on the pod directly). Add one if a metrics scraper needs it (phase 4).
- 2026-12-03, the `Gateway` stays in `deploy/local`, not in `deploy/base`: on GKE it differs in more than its class
  (HTTPS listener, managed certificate). The `HTTPRoute`s in the base attach to it by name, `food-ordering`.
- 2026-12-03, `up.sh` re-runs everything and restarts the services rather than checking what changed: the images keep
  the tag `1.0.0-SNAPSHOT`, so a new image does not change the Deployment and only a restart picks it up. Phase 4
  tags images with the commit SHA, which makes the restart unnecessary on GKE.
- 2026-12-04, GKE in its cheapest form, without Terraform, Cloud SQL or managed Kafka for now (this defers part of
  ADR-0003's GCP choices, task 12): Managed Service for Apache Kafka bills vCPU and RAM by the hour plus four
  endpoints, so it would cost more than the rest together even when idle; Cloud SQL `db-f1-micro` is cheap (~$10 a
  month) but shared-core without an SLA, and needs the Auth Proxy and Workload Identity. CloudNativePG and Strimzi in
  the cluster reuse the kind manifests, so the GCP overlay stays small. One Autopilot cluster is free (GKE free tier,
  $74.40 a month of credit); Spot pods cost 60 to 91% less and restart when Google takes them back, fine for a
  non-production setup. Estimate: $30 to $70 a month running all the time, almost nothing if the cluster is deleted
  after each session.
