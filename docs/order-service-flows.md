# order-service flows

This is the **code map** of order-service: the words we use, where each kind of class lives, and how a request
moves through the classes. Read it with [saga.md](saga.md), which is the **business** view: the order statuses,
the scenarios and the saga rows.

- [Ubiquitous language](#ubiquitous-language)
- [The saga at a glance](#the-saga-at-a-glance)
- [Legs: where the code starts and ends](#legs-where-the-code-starts-and-ends)
- [Leg A: create an order](#leg-a-create-an-order)
- [Leg B: Debezium sends a request](#leg-b-debezium-sends-a-request)
- [Leg C: a response moves the saga](#leg-c-a-response-moves-the-saga)
- [Data shapes and mappers](#data-shapes-and-mappers)
- [Naming rules](#naming-rules)
- [Where the code lives](#where-the-code-lives)

---

## Ubiquitous language

| Term | Meaning | Not to be confused with |
|---|---|---|
| **Order** | The aggregate. Its status only changes through `OrderDomainService`. | |
| **Order saga** | The whole process of one order, from creation to a final status. It has one `sagaId`, which is also the Kafka key. | a saga step |
| **Saga step** | One exchange with one participant, with `process` (happy path) and `compensate` (undo). There are two: the **payment step** and the **restaurant approval step**. | the saga |
| **Participant** | Another service in the saga: payment-service and restaurant-service. | |
| **Request** | What order-service **asks** a participant: a **payment request** (pay or refund) or a **restaurant approval request**. | domain event |
| **Response** | What a participant **answers**: a **payment response** or a **restaurant approval response**. | |
| **Domain event** | A fact about the Order: `OrderCreatedEvent`, `OrderPaidEvent`, `OrderCancellingEvent`. It stays inside order-service. A domain event **causes** a request, it is not the request. | request |
| **Saga row** | The state of one saga step: one row of `payment_saga` or `restaurant_approval_saga`, with its saga status and the order status. | the order |
| **Saga status** | Where the **saga** is: `STARTED → PROCESSING → SUCCEEDED`, or `→ COMPENSATING → COMPENSATED`, or `FAILED`. | order status |
| **Outbox event** | One row of `outbox_event`: a request as its final Avro bytes, for Debezium to send. It is inserted and deleted in the same transaction, so the table stays empty. | saga row |
| **Publisher** | The output port that publishes a request: `PaymentRequestPublisher`, `RestaurantApprovalRequestPublisher`. Called in the transaction like a repository, it goes out only if the transaction commits: its adapter (`*CdcPublisher`) writes an outbox event, and Debezium sends it. | "sender": nothing goes to Kafka during the call |

The participant is always written in full, `Payment…` or `RestaurantApproval…`, like the topics
(`payment-request`, `restaurant-approval-request`) and the tables (`payment_saga`, `restaurant_approval_saga`).

---

## The saga at a glance

Each arrow reads **received event / emitted event**: the event that changes the order's status, then the domain event
order-service emits in return. The emitted event causes the next request to a participant.

```mermaid
stateDiagram-v2
    [*] --> PENDING : POST /orders / OrderCreatedEvent

    PENDING --> PAID : PaymentCompletedEvent / OrderPaidEvent
    PENDING --> CANCELLED : PaymentFailedEvent

    PAID --> APPROVED : OrderApprovedEvent
    PAID --> CANCELLING : OrderRejectedEvent / OrderCancellingEvent

    CANCELLING --> CANCELLED : PaymentRefundedEvent
    CANCELLING --> CANCELLED : PaymentFailedEvent (⚠ not refunded)

    APPROVED --> [*]
    CANCELLED --> [*]
    
    class PENDING, PAID inProgress
    class CANCELLING compensating
    class APPROVED success
    class CANCELLED failure
```

🟦 in progress · 🟧 compensating (undoing the payment) · 🟩 final success · 🟥 final failure

Who sends each received event:

| Event | Sent by |
|---|---|
| `PaymentCompletedEvent`, `PaymentFailedEvent`, `PaymentRefundedEvent` | payment-service |
| `OrderApprovedEvent`, `OrderRejectedEvent` | restaurant-service |
| `OrderCreatedEvent`, `OrderPaidEvent`, `OrderCancellingEvent` | order-service (its domain events) |

The second `CANCELLING → CANCELLED` arrow is the refund-failed case, which is
[not handled yet](saga.md#scenario-4-refund-failed-not-handled-yet).

| Order status | Entered because | Domain event | Request it causes |
|---|---|---|---|
| `PENDING` | the customer placed the order | `OrderCreatedEvent` | payment request: **pay** |
| `PAID` | payment-service took the price | `OrderPaidEvent` | **restaurant approval** request |
| `APPROVED` | restaurant-service approved | (none) | none, the saga ends |
| `CANCELLING` | restaurant-service rejected | `OrderCancellingEvent` | payment request: **refund** |
| `CANCELLED` | the payment failed, or the refund is done | (none) | none, the saga ends |

---

## Legs: where the code starts and ends

One order is **not** one call stack. It is several short **legs**, linked by the database and Kafka. In order-service,
each leg:

- **starts** on one of two triggers: `@RestController` or `@KafkaListener`;
- **ends** with a **database commit**. The requests are events of `outbox_event`, committed with the order.

Debezium, in Kafka Connect, sends the committed events to Kafka: that is leg B, outside the service.

To list every leg of the service:

```bash
grep -rn "@RestController\|@KafkaListener" order-service --include=*.kt
```

The legs of one order:

| # | Trigger | Entry class | What happens | Ends with |
|---|---|---|---|---|
| A | `POST /orders` | `OrderController` | order `PENDING` + payment saga row `STARTED` + payment request (pay) event | commit |
| B | commit, read from the WAL | Debezium (Kafka Connect) | the payment request is sent | Kafka send |
| | | | *payment-service works* | |
| C | `@KafkaListener` | `PaymentResponseKafkaListener` | order `PAID` + restaurant approval saga row + restaurant approval request event | commit |
| B | commit, read from the WAL | Debezium (Kafka Connect) | the restaurant approval request is sent | Kafka send |
| | | | *restaurant-service works* | |
| C | `@KafkaListener` | `RestaurantApprovalResponseKafkaListener` | order `APPROVED`, or `CANCELLING` + refund request event | commit |
| B | commit, read from the WAL | Debezium (Kafka Connect) | the refund request is sent | Kafka send |
| | | | *payment-service works* | |
| C | `@KafkaListener` | `PaymentResponseKafkaListener` | order `CANCELLED` | commit |

There are only three kinds of legs, A, B and C, described below. When you open a class, first ask yourself which
leg it belongs to, and whether it runs before or after the commit.

---

## Leg A: create an order

```mermaid
sequenceDiagram
    autonumber
    box rest adapter
        participant Ctrl as OrderController
    end
    box application
        participant Svc as CreateOrderService
        participant Tx as CreateOrderTransaction
        participant Store as PaymentSagaStore
    end
    box domain
        participant Dom as OrderDomainService
    end
    box output adapters
        participant AI as AIOrderNoteInterpreter
        participant Repo as OrderRepositoryImpl
        participant Rec as PaymentRequestCdcPublisher
    end

    Ctrl->>Svc: createOrder(CreateOrderCommand)
    Svc->>AI: interpret(orderNotes)
    AI-->>Svc: OrderPreferences (or null on failure)
    Note over Tx: @Transactional starts
    Svc->>Tx: persistOrderAndStartSaga(command, preferences)
    Tx->>Tx: check customer and restaurant exist<br/>CreateOrderCommand.toDomain() → Order
    Tx->>Dom: validateAndInitiateOrder(Order, Restaurant)
    Dom-->>Tx: OrderCreatedEvent (Order PENDING)
    Tx->>Repo: save(Order) → OrderEntity
    Tx->>Store: start(sagaId, PENDING, OrderCreatedEvent.toPaymentRequest())
    Store->>Store: save PaymentSaga (saga STARTED)
    Store->>Rec: publish(sagaId, PaymentRequestPayload)
    Note over Rec: PaymentRequestPayload.toAvro(sagaId) → Avro bytes<br/>INSERT and DELETE in outbox_event
    Note over Tx: COMMIT: order, saga row and request saved together
    Svc-->>Ctrl: CreateOrderResponse (tracking id, PENDING)
```

The AI call is outside the transaction on purpose. It is slow and it is a nice-to-have, which is the only reason
`CreateOrderTransaction` is a separate class.

`GET /orders/{trackingId}` is a one-step leg: `OrderController → TrackOrderService → OrderRepository`, and nothing
is written.

---

## Leg B: Debezium sends a request

No class of order-service runs here. Debezium reads the insert into `outbox_event` from PostgreSQL's WAL after the
commit, and its Outbox Event Router turns the row into a Kafka message ([outbox-cdc.md](outbox-cdc.md)):

| Column of `outbox_event` | Kafka message |
|---|---|
| `aggregatetype` | the topic: `payment-request` or `restaurant-approval-request` |
| `aggregateid` | the key: the saga id |
| `payload` | the value, already in the Confluent Avro format |
| `type` | the `eventType` header: `PENDING`, `CANCELLED` (refund) or `PAID` |

A rolled-back transaction leaves no event. If Kafka or Kafka Connect is down, the events wait in the WAL, kept by the
replication slot, and are sent once they are back.

---

## Leg C: a response moves the saga

Both listeners have the same shape. Here is the payment-completed case:

```mermaid
sequenceDiagram
    autonumber
    participant K as Kafka
    box messaging adapter
        participant L as PaymentResponseKafkaListener
    end
    box application
        participant Step as PaymentSagaStep
        participant PStore as PaymentSagaStore
        participant RStore as RestaurantApprovalSagaStore
    end
    box domain
        participant Dom as OrderDomainService
    end
    box persistence adapter
        participant Repo as OrderRepositoryImpl
    end

    K->>L: PaymentResponseAvroModel (status COMPLETED)
    L->>L: toPaymentResponse() → PaymentResponse
    L->>Step: paymentCompleted(PaymentResponse)
    Note over Step: @Transactional starts, then process()
    Step->>PStore: find(sagaId, STARTED)
    alt no row in STARTED: already handled
        PStore-->>Step: null
        Note over Step: log and return (idempotent)
    else row found
        Step->>Repo: findById(orderId) → Order
        Step->>Dom: payOrder(Order)
        Dom-->>Step: OrderPaidEvent (Order PAID)
        Step->>Repo: save(Order)
        Step->>PStore: move(paymentSaga, order, PROCESSING)
        Step->>RStore: start(sagaId, PAID, PROCESSING, OrderPaidEvent.toRestaurantApprovalRequest())
        Note over RStore: new RestaurantApprovalSaga row<br/>approval request event in outbox_event
        Note over Step: COMMIT: order, both saga rows and the request saved together
    end
```

Every response follows the same route: **listener → use case method → step method → domain → saga stores**.

| Response (Avro status) | Use case method | Step method | Order | Saga rows and events |
|---|---|---|---|---|
| payment `COMPLETED` | `HandlePaymentResponseUseCase.paymentCompleted` | `PaymentSagaStep.process` | `PENDING → PAID` | payment row `PROCESSING`; new restaurant approval request |
| payment `FAILED` | `HandlePaymentResponseUseCase.paymentFailed` | `PaymentSagaStep.compensate` | `PENDING → CANCELLED` (or `CANCELLING → CANCELLED`) | payment row `FAILED` (approval row `FAILED` too, if any) |
| payment `CANCELLED` (refunded) | `HandlePaymentResponseUseCase.paymentRefunded` | `PaymentSagaStep.compensate` | `CANCELLING → CANCELLED` | both rows `COMPENSATED` |
| approval `APPROVED` | `HandleRestaurantApprovalResponseUseCase.orderApproved` | `RestaurantApprovalSagaStep.process` | `PAID → APPROVED` | both rows `SUCCEEDED` |
| approval `REJECTED` | `HandleRestaurantApprovalResponseUseCase.orderRejected` | `RestaurantApprovalSagaStep.compensate` | `PAID → CANCELLING` | both rows `COMPENSATING`; new refund request event |

`@Transactional` is on the use case methods, not on `process` and `compensate`. Those two are called from inside the
same class, where Spring's transaction proxy does not run.

---

## Data shapes and mappers

Each data shape belongs to **one** layer. A mapper converts across exactly **one** boundary and lives on the outer
side of it.

| Shape | Examples | Lives in | Never seen in |
|---|---|---|---|
| Avro model (Kafka wire format) | `PaymentRequestAvroModel`, `PaymentResponseAvroModel`, `RestaurantApproval…AvroModel` | messaging adapter | application, domain |
| JPA entity (table format) | `OrderEntity`, `PaymentSagaEntity`, `RestaurantApprovalSagaEntity` | persistence adapter | application, domain |
| Command, query, response | `CreateOrderCommand`, `PaymentResponse`, `RestaurantApprovalResponse` | application (ports) | domain |
| Request payload, saga row | `PaymentRequestPayload`, `RestaurantApprovalRequestPayload`, `PaymentSaga`, `RestaurantApprovalSaga` | application (outbox, saga) | domain |
| Aggregate, domain event | `Order`, `OrderPaidEvent` | domain | |

| Mapper | Boundary | Converts |
|---|---|---|
| `AvroMapper.kt` | Avro ↔ application | `PaymentRequestPayload.toAvro()`, `PaymentResponseAvroModel.toPaymentResponse()`, … |
| `*DataAccessMapper` | JPA entity ↔ application or domain | `toEntity()`, `toPaymentSaga()`, … |
| `PaymentRequestMapper.kt`, `RestaurantApprovalRequestMapper.kt` | domain event → request | `OrderCreatedEvent.toPaymentRequest()`, `OrderCancellingEvent.toRefundRequest()`, `OrderPaidEvent.toRestaurantApprovalRequest()` |
| `CreateOrderMapper.kt` | command → domain | `CreateOrderCommand.toDomain()` |
| `SagaStatusMapper.kt` | order status → saga status | `OrderStatus.toSagaStatus()` |

---

## Naming rules

| Suffix | Meaning | Layer |
|---|---|---|
| `*UseCase` | input port: something the application can do | application |
| `*Service` | implements a `*UseCase` | application |
| `*SagaStep` | one saga exchange, with `process` and `compensate`; implements the use case of its responses | application |
| `*SagaStore` | keeps the row of one saga step and writes its requests | application |
| `*Repository` / `*Publisher` | output port | application |
| `*Request…` / `*Response` / `*Payload` | data exchanged with a participant | application |
| `*Event` | a fact about the Order | domain |
| `*KafkaListener` / `*CdcPublisher` / `*RepositoryImpl` | adapter implementing a port | adapters |
| `*AvroModel` / `*Entity` | wire or table format | adapters only |
| `*Mapper` | converts across exactly one boundary | outer side of that boundary |
| ~~`Helper`~~, ~~`Handler`~~ | not used: these words name no responsibility | |

Before adding a class, check that it **owns a decision**. A class that only forwards a call to another class is an
extra hop to read, so leave it out.

---

## Where the code lives

```
order-service/
├── order-domain/                      Order, OrderDomainService, domain events
├── order-application/.../application/
│   ├── usecase/
│   │   ├── createorder/               CreateOrderUseCase, CreateOrderService, CreateOrderTransaction
│   │   ├── trackorder/                TrackOrderUseCase, TrackOrderService
│   │   └── synccustomer/              HandleCustomerEventUseCase, HandleCustomerEventService (ADR-0001)
│   ├── saga/
│   │   ├── payment/                   HandlePaymentResponseUseCase, PaymentSagaStep, PaymentSagaStore,
│   │   │                              PaymentSaga, dto/PaymentResponse
│   │   ├── restaurantapproval/        same shape, RestaurantApproval… names
│   │   └── SagaStatusMapper.kt
│   ├── outbox/
│   │   ├── payment/                   PaymentRequestPayload, PaymentRequestMapper.kt
│   │   └── restaurantapproval/        RestaurantApprovalRequestPayload, RestaurantApprovalRequestMapper.kt
│   └── port/output/                   persistence/ (…Repository), messaging/ (…Publisher), ai/
└── adapters/
    ├── order-adapter-rest/            OrderController
    ├── order-adapter-messaging/       listener/kafka/…KafkaListener (incl. CustomerKafkaListener), publisher/cdc/…CdcPublisher,
    │                                  config/OrderOutboxEventConfig (the schemas), mapper/AvroMapper.kt
    ├── order-adapter-persistence/     order/, customer/, restaurant/, saga/payment/, saga/restaurantapproval/
    └── order-adapter-ai/              AIOrderNoteInterpreter
```

To follow one order at runtime, search the logs for its **saga id**: it is the Kafka key of every request and
response of that order.
