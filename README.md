# Food Ordering System

## Run application
### Run the infrastructure
1. Run the Postgresql database
```
docker compose -f infrastructure/docker-compose/postgresql/docker-compose.yml up -d
ui-url:  http://localhost:5050 (pass:admin)
```
2. Run the kafka cluster
```
docker compose -f infrastructure/docker-compose/kafka/docker-compose.yml up -d
ui-url:  http://localhost:9000
```
### Run the application
The database schemas are created by Flyway at each service's start (`db/migration` in each bootstrap module) and are
kept across restarts. `bootRun` turns on the `dev` profile, which also adds demo customers, restaurants, products and
credit (`db/seed-data`), and points the services at the docker-compose database and Kafka. In the IDE, set the
active profile to `dev` in the run configuration: without it (or the environment variables below), a service stops at
startup.

> **Existing local database (before Flyway):** Flyway refuses a schema that has tables but no `flyway_schema_history`.
> Drop the four schemas once, then start the services:
> `DROP SCHEMA IF EXISTS customer, "order", payment, restaurant CASCADE;`

3. Build the project
```
./gradlew build
```
4. Run the customer application
```
./gradlew :customer-service:customer-bootstrap:bootRun
url: http://localhost:8184
```
It creates, updates and deletes customers (`POST /customers`, `PUT /customers/{id}`, `DELETE /customers/{id}`) and
publishes each change to the `customer` topic through an outbox table (`customer.customer_outbox`), sent every second by
a scheduler. order-service consumes the topic to keep its own `customers` table up to date (see
[ADR-0001](docs/adr/0001-sync-customer-data.md)).
Its use cases return a `Result` (`Ok` or `Err`) for the expected failures: an unknown customer answers `404 Not Found`.
Technical failures (the database down, ...) are still exceptions, for the controller advice.
5. Run the restaurant application (before the order application: its migrations create the `restaurant` schema and
   the `order_restaurant_m_view` view the order service reads; without the view, order-service stops at startup)
```
./gradlew :restaurant-service:restaurant-bootstrap:bootRun
url: http://localhost:8183
```
It consumes the `restaurant-approval-request` topic and publishes the answers to `restaurant-approval-response`
through an outbox table (`restaurant.order_outbox`), sent every second by a scheduler.
6. Run the order application
```
./gradlew :order-service:order-bootstrap:bootRun
url: http://localhost:8181
```
7. Run the payment application
```
./gradlew :payment-service:payment-bootstrap:bootRun
url: http://localhost:8182
```
It consumes the `payment-request` topic and publishes the answers to `payment-response` through an outbox table
(`payment.order_outbox`), sent every second by a scheduler.

Every service answers `/actuator/health/liveness`, `/actuator/health/readiness` (the Kubernetes probes) and
`/actuator/info` on its port; no other Actuator endpoint is exposed. On SIGTERM it stops taking requests and gives
each shutdown phase up to 20 seconds to finish.

### Configuration
`application.yml` holds no address and no password. They come from the `dev` profile on a developer's machine, and from
environment variables in Kubernetes (Spring's relaxed binding), where the Deployments also set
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
| `OUTBOX_RELAY_BATCH_SIZE` | all, optional | `50` (the default): rows one relay run claims |
| `OUTBOX_RELAY_SEND_TIMEOUT` | all, optional | `5s` (the default): how long a run waits for Kafka |
| `OUTBOX_RELAY_MAX_ATTEMPTS` | all, optional | `10` (the default): sends before a row is `FAILED` |
| `OUTBOX_PUBLISHER` | customer-service, payment-service, restaurant-service, optional | `relay` (the default): the polling relay sends the events; `cdc`: Debezium does; `cdc-drain`: Debezium sends the new events and the relay the rows still waiting |

The schema and the connection settings (`currentSchema`, `stringtype=unspecified`, ...) stay in each service's
datasource URL: only the address changes between environments. A missing variable stops the service at startup.

The integration tests of the bootstrap modules start their own PostgreSQL with Testcontainers: they run with
`./gradlew build` (or `test`) when Docker is running, and are skipped otherwise. The local database (step 1) and
the docker-compose Kafka are not needed.
Each bootstrap module also has a restart test (`*RestartIT`, tag `restart`): it starts the service twice on the same
database and checks that the data written before the restart is still there.
`CustomerCdcDeliveryIT` also starts Kafka, the Schema Registry and Kafka Connect with Debezium (about 3 GB of images the
first time), with the connector of `deploy/local/kafka/connector-outbox.yaml`.
And a health test (`*HealthEndpointsIT`): the running service answers the Kubernetes probes and `/actuator/info`, and
keeps the other Actuator endpoints off the web.
```
./gradlew :order-service:order-bootstrap:test :payment-service:payment-bootstrap:test :restaurant-service:restaurant-bootstrap:test :customer-service:customer-bootstrap:test
```

### Database migrations
- Change the schema with a new file in `db/migration`: `V2__short_description.sql`, `V3__...`. Never edit a `V` file
  that already ran: Flyway checks its checksum and stops the service.
- Keep each migration compatible with the code of the previous release (add a nullable column or one with a default;
  drop or rename in a later release): during a rolling update, the old pods run on the new schema.
- Demo rows go in `db/seed-data/R__seed_data.sql` (`ON CONFLICT (id) DO NOTHING`); Flyway runs it again only when the
  file changes. Rows production needs too go in a `V` migration.
- A new service adds its own restart test: a `*RestartIT` subclass of `RestartKeepsDataIT` (`common:common-test`) in its
  bootstrap module, and a `*HealthEndpointsIT` subclass of `HealthEndpointsIT`.

### Check the customer sync end to end
With the infrastructure and the four services running:
```
curl -i -X POST localhost:8184/customers -H 'Content-Type: application/json' \
  -d '{"username":"user_3","firstName":"Third","lastName":"User"}'
```
Within a couple of seconds the returned `customerId` is in `"order".customers`, and `POST localhost:8181/orders` accepts
orders for it. After `DELETE localhost:8184/customers/{customerId}`, order-service rejects them again
("Customer with id ... not found").

### Run on local Kubernetes (kind)
The whole system in a local [kind](https://kind.sigs.k8s.io/) cluster, with the same images and manifests as
production ([ADR-0003](docs/adr/0003-kubernetes-deployment.md)). Needs Docker with about 8 GB of RAM, `kind`, `kubectl`,
`curl` and `openssl`; the docker-compose infrastructure is not used (stop it if it holds port 80).
```
cp deploy/local/.env.example deploy/local/.env   # optional: GROQ_API_KEY, to interpret order notes
deploy/local/up.sh                               # about 10 minutes the first time (images, operators)
deploy/local/down.sh                             # deletes the cluster and its data
```
`up.sh` creates the cluster (`deploy/local/kind-config.yaml`), installs Envoy Gateway, CloudNativePG and Strimzi,
creates the secrets (`create-secrets.sh`: random database passwords), starts PostgreSQL, Kafka, the schema registry and
Kafka Connect (`deploy/local/*`), builds the images, loads them into the cluster, applies `deploy/overlays/local` (the
services of `deploy/base`, with the demo rows) and starts the Debezium connector. Run it again after a code change: it rebuilds the images and restarts the services
(`SKIP_BUILD=1` to reuse the images).

customer-service and order-service answer on `http://localhost` (`/customers`, `/orders`); payment-service and
restaurant-service stay inside the cluster. A whole saga, for the demo customer `user_1` (500 of credit) at
`restaurant_1`:
```
curl -s -X POST localhost/orders -H 'Content-Type: application/json' -d '{
  "customerId": "d215b5f8-0249-4dc5-89a3-51fd148cfb41", "restaurantId": "d215b5f8-0249-4dc5-89a3-51fd148cfb45",
  "price": 100.00,
  "items": [{"productId": "d215b5f8-0249-4dc5-89a3-51fd148cfb48", "quantity": 2, "price": 50.00, "subTotal": 100.00}],
  "address": {"street": "street_1", "city": "Paris", "postalCode": "75001"}}'
curl -s localhost/orders/<orderTrackingId>    # PENDING, then PAID, then APPROVED within a few seconds
```
The customer sync works the same way as above, with `localhost/customers` instead of `localhost:8184/customers`.

Look inside the cluster:
```
kubectl get pods -n food-ordering
kubectl logs -n food-ordering deploy/order-service -f          # JSON logs (k8s profile)
kubectl exec -it -n food-ordering food-ordering-db-1 -- psql -d food_ordering   # as the postgres superuser
kubectl exec -it -n food-ordering kafka-dual-role-0 -- bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
kubectl get kafkaconnect,kafkaconnector -n food-ordering       # READY must be True for both
kubectl get kafkaconnector outbox-connector -n food-ordering -o jsonpath='{.status.connectorStatus}'   # with its task
kubectl logs -n food-ordering connect-connect-0 -f             # Debezium's logs
```
Kafka Connect (pod `connect-connect-0`, 768 MiB of memory) runs the Debezium connector, which sends the rows of the
`outbox_event` tables to Kafka ([ADR-0004](docs/adr/0004-outbox-cdc-debezium.md)). customer-service writes its events there
(`OUTBOX_PUBLISHER=cdc` in `deploy/overlays/local`); the three other services still use their polling relays.

On a cluster where customer-service ran with the relay, switch in two steps, with the connector `READY`. First
`OUTBOX_PUBLISHER=cdc-drain`: Debezium sends the new events, and the relay the rows still waiting. Then `cdc`, once this
returns 0:
```
kubectl exec -n food-ordering food-ordering-db-1 -- psql -d food_ordering -tc "SELECT count(*) FROM customer.customer_outbox WHERE outbox_status = 'STARTED'"
```


This project uses [Gradle](https://gradle.org/).
To build and run the application, use the *Gradle* tool window by clicking the Gradle icon in the right-hand toolbar,
or run it directly from the terminal:

* Run `./gradlew build` to only build the application.
* Run `./gradlew check` to run all checks, including tests.
* Run `./gradlew clean` to clean all build outputs.

Note the usage of the Gradle Wrapper (`./gradlew`).
This is the suggested way to use Gradle in production projects.

[Learn more about the Gradle Wrapper](https://docs.gradle.org/current/userguide/gradle_wrapper.html).

[Learn more about Gradle tasks](https://docs.gradle.org/current/userguide/command_line_interface.html#common_tasks).

This project is a multi-module build. It currently contains the `order-service` module, made of
`order-domain`, `order-application`, the `adapters` group (`order-adapter-rest`, `order-adapter-persistence`, `order-adapter-messaging`, `order-adapter-ai`),
`order-bootstrap` and the `order-bom` bill of materials.
Module versions are declared in `order-service/gradle.properties`.
The `payment-service` module has the same layout: `payment-domain`, `payment-application`, the `adapters` group
(`payment-adapter-persistence`, `payment-adapter-messaging`), `payment-bootstrap` and `payment-bom`
(versions in `payment-service/gradle.properties`). `restaurant-service` follows it too: `restaurant-domain`,
`restaurant-application`, `adapters` (`restaurant-adapter-persistence`, `restaurant-adapter-messaging`),
`restaurant-bootstrap` and `restaurant-bom` (versions in `restaurant-service/gradle.properties`). So does
`customer-service`: `customer-domain`, `customer-application`, `adapters` (`customer-adapter-rest`,
`customer-adapter-persistence`, `customer-adapter-messaging`), `customer-bootstrap` and `customer-bom`
(versions in `customer-service/gradle.properties`).
The `infrastructure` build holds the modules shared by the services: `kafka` (config data, consumer, producer, Avro model),
`outbox` and `saga`.
The services work together through the order saga: see [docs/saga.md](docs/saga.md) for the events they
exchange and what happens when a payment fails or a restaurant rejects an order.
The outbox relays are being replaced by change data capture with Debezium, customer-service first: see
[docs/outbox-cdc.md](docs/outbox-cdc.md) for how it works and its pros and cons ([ADR-0004](docs/adr/0004-outbox-cdc-debezium.md)).
The shared build logic was extracted to convention plugins located in the `build-logic` included build (shared with `infrastructure`).

This project uses a version catalog (see `gradle/libs.versions.toml`) to declare and version dependencies
and both a build cache and a configuration cache (see `gradle.properties`).