# Food Ordering System

This project is the back end of a food ordering system. It has four **microservices** in **Kotlin** and **Spring Boot**.
A customer orders food. The system takes the payment and asks the restaurant to approve the order. If a step fails, the
system cancels the order and refunds the payment.

The services do not call each other. They exchange messages through **Kafka**. The **saga** and **outbox** patterns keep
their data consistent. Two methods can send the messages:

| Method | How it works | Status |
|---|---|---|
| [**Pull**](#pull-method-scheduled-job) | A scheduled job reads the outbox every second. | In use on `master` |
| [**Push**](#push-method-debezium-cdc) | Debezium detects each new message in the database log. | On the branch `feature/outbox-cdc-debezium` |

## Pull method: scheduled job

[![Pull method: a scheduled job in each service reads the outbox and sends the messages to Kafka](docs/diagrams/outbox-pull-simple.svg)](docs/diagrams/outbox-pull-simple.svg)

Each service has a scheduled job (the relay). The job reads the outbox every second and sends the new messages to Kafka.
**This method is in use on `master`.**

1. The service saves its data and the message in one transaction. The message has the status `STARTED`.
2. The relay reads a maximum of 50 messages and locks them (`FOR UPDATE SKIP LOCKED`). The relays of other replicas skip
   the locked messages.
3. The relay sends the messages to Kafka and waits for the acknowledgements.
4. If Kafka acknowledges a message, its status becomes `COMPLETED`. If not, the relay tries again on the next run. After
   10 attempts, the status becomes `FAILED`.

- **Advantage:** the system needs no other component.
- **Disadvantages:** each message can wait for 1 second. The relays query the database all the time.

## Push method: Debezium (CDC)

[![Push method: Debezium detects each new outbox message and sends it to Kafka](docs/diagrams/outbox-push-simple.svg)](docs/diagrams/outbox-push-simple.svg)

Debezium reads the write-ahead log (WAL) of PostgreSQL. This technique is change data capture (CDC). Debezium detects each
new message and sends it to Kafka. The services have no relay.
**This method is on the branch `feature/outbox-cdc-debezium`. It is not on `master`.**

1. The service saves its data and the message in one transaction.
2. PostgreSQL writes the transaction to the WAL and pushes the new message to Debezium.
3. Debezium selects the correct topic and sends the message to Kafka.
4. If Debezium stops, it continues later from its last saved position.

- **Advantages:** a message leaves after approximately 50 ms. There is no polling and no relay code.
- **Disadvantages:** the team must operate one more component (Kafka Connect). If Debezium stops, the WAL uses more disk
  space.

## Contents

- [What the system does](#what-the-system-does)
- [Architecture](#architecture)
- [Patterns](#patterns)
- [Requirements](#requirements)
- [Run the whole system on local Kubernetes (kind)](#run-the-whole-system-on-local-kubernetes-kind)
- [Run the services from the IDE (docker compose)](#run-the-services-from-the-ide-docker-compose)
- [Configuration](#configuration)
- [Build and test](#build-and-test)
- [Database migrations](#database-migrations)
- [Project layout](#project-layout)
- [Documentation and decisions](#documentation-and-decisions)
- [Known limits and open work](#known-limits-and-open-work)
- [Rules for contributors](#rules-for-contributors)

## What the system does

| Service | Port (IDE) | Responsibility | API |
|---|---|---|---|
| **customer-service** | 8184 | Owns the customers. Publishes each change on the `customer` topic. | `POST /customers`, `PUT /customers/{id}`, `DELETE /customers/{id}` |
| **order-service** | 8181 | Takes the orders and runs the order saga. Keeps a copy of the customers. | `POST /orders`, `GET /orders/{trackingId}` |
| **payment-service** | 8182 | Takes the price from the customer's credit, or gives it back (refund). | Kafka only |
| **restaurant-service** | 8183 | Approves or rejects an order: the restaurant must be active and the products available. | Kafka only |

An order goes through these statuses:

```mermaid
stateDiagram-v2
    [*] --> PENDING: POST /orders
    PENDING --> PAID: payment completed
    PENDING --> CANCELLED: payment failed
    PAID --> APPROVED: restaurant approved
    PAID --> CANCELLING: restaurant rejected, refund requested
    CANCELLING --> CANCELLED: payment refunded
    APPROVED --> [*]
    CANCELLED --> [*]
```

Other functions:

- **Order notes (AI).** An order can have free-text notes ("no onions, very spicy, ring twice"). order-service sends
  them to an LLM (Groq, through Spring AI) and keeps the result as `OrderPreferences`: ingredients to remove or add,
  spice level, special and delivery instructions. If the call fails, the order is created without preferences.
- **Customer copy.** order-service keeps its own `customers` table, filled from the `customer` topic
  ([ADR-0001](docs/adr/0001-sync-customer-data.md)). It never calls customer-service.
- **Tracking.** `GET /orders/{trackingId}` gives the status and the failure messages of an order.

## Architecture

```mermaid
flowchart LR
    client([client]) -->|HTTP| GW[Envoy Gateway<br/>on Kubernetes]
    GW --> CS[customer-service]
    GW --> OS[order-service]

    subgraph PG[PostgreSQL: one instance, one schema per service]
        CDB[(customer)]
        ODB[(order)]
        PDB[(payment)]
        RDB[(restaurant)]
    end

    CS --> CDB
    OS --> ODB
    PS[payment-service] --> PDB
    RS[restaurant-service] --> RDB
    OS -. reads the view<br/>order_restaurant_m_view .-> RDB

    PG -->|WAL, outbox_event inserts| DBZ[Debezium<br/>Kafka Connect]
    DBZ --> K[(Kafka)]
    K --> OS
    K --> PS
    K --> RS
    SR[Schema Registry] --- K
    OS -->|order notes| LLM[Groq LLM]
```

- **One schema per service** in one PostgreSQL instance. A service writes only to its own schema. The only exception is
  temporary: order-service reads the restaurants through the view `restaurant.order_restaurant_m_view`, until the
  databases are split.
- **Kafka topics:** `payment-request`, `payment-response`, `restaurant-approval-request`,
  `restaurant-approval-response`, `customer`. The messages are Avro, with their schemas in the Schema Registry.
- **Debezium** reads the write-ahead log (WAL) of PostgreSQL through one replication slot. It sends each row inserted
  in an `outbox_event` table to Kafka. No service sends to Kafka itself
  ([ADR-0004](docs/adr/0004-outbox-cdc-debezium.md), [docs/outbox-cdc.md](docs/outbox-cdc.md)).
- **Deployment:** Kubernetes, the same images and manifests locally (kind) and in production (GKE, in progress)
  ([ADR-0003](docs/adr/0003-kubernetes-deployment.md)). The operators are Envoy Gateway (HTTP), CloudNativePG
  (PostgreSQL) and Strimzi (Kafka and Kafka Connect).

### Inside a service: hexagonal architecture

Each service has the same modules. A dependency always points inwards, to the domain.

```
<service>-domain        entities, value objects, domain services, domain events. No Spring, no database.
<service>-application   use cases, saga steps, output ports (interfaces: *Repository, *Publisher, ...).
adapters/
  <service>-adapter-rest         REST controllers           (input adapter)
  <service>-adapter-messaging    Kafka listeners (input), *CdcPublisher → outbox_event (output)
  <service>-adapter-persistence  JPA entities and *RepositoryImpl (output)
  order-adapter-ai               the LLM client (order-service only)
<service>-bootstrap     Spring Boot application, configuration, Flyway migrations, integration tests.
<service>-bom           the versions of the service's modules (bill of materials).
```

### Technology

| Area | Technology |
|---|---|
| Language and runtime | Kotlin 2.4, JDK 25 (Gradle downloads it: toolchain + foojay) |
| Framework | Spring Boot 4.2, Spring Data JPA, Spring Kafka, Spring AI 2.1 |
| Build | Gradle 9.6 (wrapper), Kotlin DSL, convention plugins in `build-logic`, configuration cache |
| Database | PostgreSQL 18, Flyway |
| Messaging | Kafka (Confluent 8.4.1 images locally, Strimzi on Kubernetes), Avro 1.12, Confluent Schema Registry |
| Change data capture | Debezium 3.7.1 (PostgreSQL connector, Outbox Event Router) on Kafka Connect |
| Images | Cloud Native Buildpacks (`bootBuildImage`), no Dockerfile |
| Tests | JUnit 6, AssertJ, Mockito-Kotlin, Testcontainers |

## Patterns

| Pattern | Where | Why |
|---|---|---|
| **Hexagonal architecture** (ports and adapters) | Every service | The domain and the use cases do not depend on Spring, the database or Kafka. You can test them alone. |
| **Domain-driven design** | `*-domain` modules | Aggregates (`Order`, `Payment`, `Restaurant`) keep their own rules. Domain events (`OrderCreatedEvent`, ...) describe what happened. |
| **Orchestrated saga** | order-service (`PaymentSagaStep`, `RestaurantApprovalSagaStep`) | One order needs work in three services, with no distributed transaction. order-service drives each step and starts the compensation (refund, cancel). See [docs/saga.md](docs/saga.md). |
| **Transactional outbox** | `outbox_event` in each schema, `OutboxEventWriter` | The data and its event are written in the same transaction: either both exist, or neither does. |
| **Change data capture** | Debezium + Outbox Event Router | Sends the outbox rows from the WAL, in commit order, with no polling. The table stays empty (insert + delete). |
| **Idempotent consumer** | Saga rows with a status check, a unique index and a `version` | Debezium and Kafka can deliver a message two times. A repeated message never changes a saga two times. |
| **Optimistic locking** | `version` columns | Two copies of one message at the same time: one wins, the other fails and is skipped. |
| **Data replication** | `customer` topic → `"order".customers` | order-service validates the customer without a synchronous call ([ADR-0001](docs/adr/0001-sync-customer-data.md)). |
| **Result type** | customer-service use cases | Expected failures (unknown customer) return `Err` and give `404`. Exceptions are only for technical failures. |
| **Schema per service** | PostgreSQL schemas | Each service owns its data. The split into separate databases comes later. |

## Requirements

| Tool | Version | For |
|---|---|---|
| Docker | recent, with about 8 GB of RAM free for kind | Images, Testcontainers, kind, docker compose |
| kind, kubectl | recent | The local Kubernetes cluster |
| curl, openssl, jq | any | `up.sh`, `create-secrets.sh`, `e2e-saga.sh` |
| JDK | none to install: Gradle gets JDK 25 | Build |
| `GROQ_API_KEY` | optional | Order notes interpretation. Without it, orders are created without preferences. |

Ports that must be free: `80` and `443` (kind), or `5432`, `5050`, `8081`, `8083`, `9000`, the Kafka ports
(`19092`, `29092`, `39092`) and `8181`–`8184` (docker compose and the IDE).

## Run the whole system on local Kubernetes (kind)

This setup is the nearest to production: the same images and manifests as GKE. Stop the docker-compose stacks first,
to free memory.

```
cp deploy/local/.env.example deploy/local/.env   # optional: set GROQ_API_KEY
deploy/local/up.sh                               # about 10 minutes the first time
deploy/local/e2e-saga.sh                         # checks the whole system
deploy/local/down.sh                             # deletes the cluster and its data
```

`up.sh` does these steps:

1. It creates the kind cluster (`deploy/local/kind-config.yaml`).
2. It installs Envoy Gateway, CloudNativePG and Strimzi.
3. It creates the secrets (`create-secrets.sh`: random database passwords).
4. It starts PostgreSQL, Kafka, the Schema Registry and Kafka Connect with Debezium.
5. It builds the four images (`bootBuildImage`) and loads them into the cluster.
6. It applies `deploy/overlays/local` (the services of `deploy/base`, with the demo rows).
7. It starts the Debezium connector.

You can run it again after a code change: it rebuilds the images and restarts the services. Use `SKIP_BUILD=1` to
keep the images that you already built.

customer-service and order-service answer on `http://localhost` (`/customers`, `/orders`). payment-service and
restaurant-service stay inside the cluster.

**A full saga**, for the demo customer `user_1` (500 of credit) at `restaurant_1`:

```
curl -s -X POST localhost/orders -H 'Content-Type: application/json' -d '{
  "customerId": "d215b5f8-0249-4dc5-89a3-51fd148cfb41", "restaurantId": "d215b5f8-0249-4dc5-89a3-51fd148cfb45",
  "price": 100.00,
  "items": [{"productId": "d215b5f8-0249-4dc5-89a3-51fd148cfb48", "quantity": 2, "price": 50.00, "subTotal": 100.00}],
  "address": {"street": "street_1", "city": "Paris", "postalCode": "75001"},
  "orderNotes": "no onions, extra spicy"}'
curl -s localhost/orders/<orderTrackingId>    # PENDING, then PAID, then APPROVED within a few seconds
```

**The end-to-end check** `deploy/local/e2e-saga.sh` (`ide` for the docker-compose setup) runs the three saga scenarios of [docs/saga.md](docs/saga.md)
(approved, payment failed, rejected and refunded) and the customer sync. It also checks the connector and the empty
`outbox_event` tables. Each run takes 100 of `user_1`'s credit, so you can run it five times per database.

**Look inside the cluster:**

```
kubectl get pods -n food-ordering
kubectl logs -n food-ordering deploy/order-service -f          # JSON logs (k8s profile)
kubectl exec -it -n food-ordering food-ordering-db-1 -- psql -d food_ordering   # as the postgres superuser
kubectl exec -it -n food-ordering kafka-dual-role-0 -- bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
kubectl get kafkaconnect,kafkaconnector -n food-ordering       # READY must be True for both
kubectl logs -n food-ordering connect-connect-0 -f             # Debezium's logs
```

A service starts only when the Schema Registry accepts the schemas of its events.

## Run the services from the IDE (docker compose)

Use this setup to debug a service. The system works end to end, as on kind: three docker-compose stacks give
PostgreSQL (with logical decoding), Kafka with the Schema Registry, and Kafka Connect with Debezium.

1. Start the three stacks: `infrastructure/start_services.sh` (stop them with `infrastructure/stop_services.sh`).

   | Stack | Content | URL |
   |---|---|---|
   | `postgresql` | PostgreSQL 18 (`wal_level=logical`), pgAdmin | `localhost:5432`, pgAdmin `http://localhost:5050` |
   | `kafka` | 3 Kafka brokers, Schema Registry, Kafka UI, topic creation | Kafka UI `http://localhost:9000` |
   | `cdc` | Kafka Connect with Debezium 3.7.1 | `http://localhost:8083/connectors` |

2. Build: `./gradlew build`
3. Start the services. Start restaurant-service before order-service: its migrations create the view that
   order-service reads, and order-service stops at startup without it.
   ```
   ./gradlew :restaurant-service:restaurant-bootstrap:bootRun   # http://localhost:8183
   ./gradlew :order-service:order-bootstrap:bootRun             # http://localhost:8181
   ./gradlew :payment-service:payment-bootstrap:bootRun         # http://localhost:8182
   ./gradlew :customer-service:customer-bootstrap:bootRun       # http://localhost:8184
   ```
4. Start Debezium: `infrastructure/start_cdc.sh`. Do this step after the services have started one time, because
   their migrations create the `outbox_event` tables. The script creates the `debezium` role and its grants, the
   publication and the connector (from `deploy/local/kafka/connector-outbox.yaml`). Then it waits until Debezium reads
   the WAL. You can run it again at any time. The connector stays in Kafka Connect when you restart the stacks.
5. Check the whole system: `deploy/local/e2e-saga.sh ide`.

`bootRun` uses the `dev` profile. It connects the services to the docker-compose database and Kafka, and adds the demo
customers, restaurants, products and credit (`db/seed-data`). In the IDE, set the active profile to `dev` in the run
configuration. Without it (or the variables below), a service stops at startup.

> **Database from before Flyway:** Flyway refuses a schema that has tables but no `flyway_schema_history`. Drop the
> four schemas one time, then start the services:
> `DROP SCHEMA IF EXISTS customer, "order", payment, restaurant CASCADE;`

Each service answers `/actuator/health/liveness`, `/actuator/health/readiness` and `/actuator/info`. No other Actuator
endpoint is open. On SIGTERM, a service stops taking requests and gives each shutdown phase up to 20 seconds.

## Configuration

`application.yml` has no address and no password. On a developer's computer they come from the `dev` profile. In
Kubernetes they come from environment variables (Spring's relaxed binding), and the Deployments set
`SPRING_PROFILES_ACTIVE=k8s`: JSON logs (Elastic Common Schema), INFO logging, no SQL logging, a Hikari pool of 5.

| Variable | Services | Example (`dev` profile value) |
|---|---|---|
| `DATABASE_HOST` | all | `localhost` |
| `DATABASE_PORT` | all, optional | `5432` (the default) |
| `DATABASE_NAME` | all | `postgres` |
| `SPRING_DATASOURCE_USERNAME` | all | `postgres` |
| `SPRING_DATASOURCE_PASSWORD` | all (secret) | `admin` |
| `KAFKA_CONFIG_BOOTSTRAP_SERVERS` | all | `localhost:19092, localhost:29092, localhost:39092` |
| `KAFKA_CONFIG_SCHEMA_REGISTRY_URL` | all | `http://localhost:8081` |
| `GROQ_API_KEY` | order-service (secret) | none: set it in the environment, also for `bootRun` |
| `SPRING_FLYWAY_LOCATIONS` | all, optional | `classpath:db/migration,classpath:db/seed-data` to add the demo rows |

The schema and the connection settings (`currentSchema`, `stringtype=unspecified`, ...) stay in each service's
datasource URL. Only the address changes between environments. A missing variable stops the service at startup.
Secrets are never in the repository (`deploy/local/.env` is ignored by git).

## Build and test

```
./gradlew build                     # compile and run all the tests (Docker must run for the integration tests)
./gradlew testAggregateTestReport   # one HTML report for all modules: build/reports/tests/test/aggregated-results/
./gradlew moduleGraph               # the module dependency graph (Mermaid and Graphviz) in build/reports/module-graph/
./gradlew bootBuildImage            # the four OCI images, com.ilyasse.foodordering/<service>.service:1.0.0-SNAPSHOT
```

Test types:

- **Unit tests** in the domain and application modules: no Spring, no Docker.
- **Integration tests** in the bootstrap modules (`*IT`). They start their own PostgreSQL with Testcontainers. When
  Docker does not run, they are skipped. They do not need the docker-compose stacks.
- **CDC tests** (`*CdcOutboxIT`, `CustomerCdcDeliveryIT`). They also start Kafka, the Schema Registry and Kafka Connect
  with Debezium, with the connector of `deploy/local/kafka/connector-outbox.yaml`. The first run downloads about 3 GB of
  images. They can time out on a computer with little free memory: stop kind before you run them.
- **Concurrency tests** (`*ConcurrencyIT`, `OrderSagaConcurrencyTest`): the same message two times, also at the same
  time, changes the saga only one time.
- **Restart tests** (`*RestartIT`, tag `restart`): the service starts two times on the same database and keeps its data.
- **Health tests** (`*HealthEndpointsIT`): the Kubernetes probes and `/actuator/info` answer, the other Actuator
  endpoints are closed.
- **End-to-end check:** `deploy/local/e2e-saga.sh` on kind, `deploy/local/e2e-saga.sh ide` on docker compose.

`bootBuildImage` builds the image again under the same tag. After all the image builds, the root task
`pruneReplacedImages` removes the old untagged images, so they do not collect on your disk.

## Database migrations

- Flyway creates and changes the schemas when a service starts (`db/migration` in each bootstrap module). The data
  stays across restarts.
- To change a schema, add a new file: `V5__short_description.sql`. Never edit a `V` file that already ran: Flyway
  checks its checksum and stops the service.
- Keep each migration compatible with the code of the previous release: add a nullable column or a column with a
  default, and drop or rename in a later release. During a rolling update, the old pods run on the new schema.
- Demo rows go in `db/seed-data/R__seed_data.sql` (`ON CONFLICT (id) DO NOTHING`). Flyway runs it again only when the
  file changes. Rows that production needs too go in a `V` migration.
- A new service adds a `*RestartIT` subclass of `RestartKeepsDataIT` (`common:common-test`) and a
  `*HealthEndpointsIT` subclass of `HealthEndpointsIT` in its bootstrap module.

## Project layout

```
build-logic/        convention plugins (kotlin-module, module-versioning, boot-image) and the version catalog
common/             shared code: common-domain (value objects, Result), common-application, common-test (test helpers)
infrastructure/     a second Gradle build: kafka (config, consumer, Avro model), outbox (OutboxEventWriter), saga
  docker-compose/   for the IDE: postgresql (+ pgAdmin), kafka (+ Schema Registry, Kafka UI), cdc (Kafka Connect + Debezium)
  start_services.sh, stop_services.sh, start_cdc.sh
customer-service/   order-service/   payment-service/   restaurant-service/   (the layout above)
deploy/
  base/             Kustomize manifests of the four services
  overlays/local/   the kind overlay (demo rows)
  local/            up.sh, down.sh, e2e-saga.sh, kind, PostgreSQL, Kafka, Kafka Connect, Envoy Gateway
docs/               design documents, ADRs and plans
.report/            local HTML reports (ignored by git)
```

Each service declares its module versions in `<service>/gradle.properties`.

## Documentation and decisions

| Document | Content |
|---|---|
| [docs/saga.md](docs/saga.md) | The order saga: the events, the topics, the four scenarios and the failure cases |
| [docs/outbox-cdc.md](docs/outbox-cdc.md) | How Debezium sends the outbox events, the pros and cons, how to operate it |
| [docs/order-service-flows.md](docs/order-service-flows.md) | The flows inside order-service, its glossary and naming rules |
| [docs/diagrams/](docs/diagrams/) | The outbox diagrams, pull and push. To change one, open its `.excalidraw` file in [Excalidraw](https://excalidraw.com) and export the SVG again. |
| [docs/adr/](docs/adr/README.md) | Architecture decision records, with their status |
| [docs/plans/](docs/plans/) | The work plan of each ADR |

| ADR | Decision | Status |
|---|---|---|
| [0001](docs/adr/0001-sync-customer-data.md) | Copy the customer data from customer-service to order-service through Kafka | accepted |
| [0002](docs/adr/0002-order-status-history.md) | Keep each order status change in a history table | proposed |
| [0003](docs/adr/0003-kubernetes-deployment.md) | Run on Kubernetes: kind locally, GKE in production, one set of manifests | accepted |
| [0004](docs/adr/0004-outbox-cdc-debezium.md) | Send the outbox events with Debezium instead of polling relays | accepted |
| [0005](docs/adr/0005-observability.md) | Observability on GKE: Managed Prometheus, Cloud Logging, email alerts | proposed |

## Known limits and open work

- **A new customer cannot pay.** A customer created with `POST /customers` has no credit entry in payment-service.
  payment-service then fails the request instead of answering `FAILED`, and the order stays `PENDING`
  (PLAN-0004, notes).
- **No timeout for a stuck order.** An order that gets no answer stays `PENDING`, `PAID` or `CANCELLING`.
- **A failed refund is not handled** (scenario 4 of [docs/saga.md](docs/saga.md)).
- **Shared database.** order-service reads restaurant-service's view until the databases are split. Then each
  database gets its own Debezium connector and slot.
- **Production:** the GKE deployment (PLAN-0003), the failover of the replication slot and the WAL size limit
  (PLAN-0003), and the alerts and the runbook for Debezium (PLAN-0005) are still to do.

## Rules for contributors

- **Decisions:** write an ADR for each architecture decision, and a plan with the same number for its work
  (templates in `docs/adr/templates` and `docs/plans/templates`). Tick the tasks in the plan, never in the ADR.
- **Change by a clean cut:** replace the old behaviour in one change. Do not keep the old and the new code behind a flag.
- **Events:** never send to Kafka from a service. Call an output port (`*Publisher.publish`) in the transaction that
  changes the data. Its adapter writes to `outbox_event`.
- **Consumers:** make each consumer idempotent. A message can arrive two times.
- **Commits:** `type(scope): summary`, in the style of [Conventional Commits](https://www.conventionalcommits.org/).
  The type is `feat`, `fix`, `refactor`, `test` or `docs`. The scope is the ADR (and its phase) or the area, for example
  `feat(adr-0004/phase-3): …`, `fix(build): …`, `docs(adr-0005): …`.
