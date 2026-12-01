# order-service flows

This is the **code map** of order-service: the words we use, where each kind of class lives, and how a request
moves through the classes. Read it with [saga.md](saga.md), which is the **business** view: the order statuses,
the scenarios and the outbox rows.

- [Ubiquitous language](#ubiquitous-language)
- [The saga at a glance](#the-saga-at-a-glance)
- [Legs: where the code starts and ends](#legs-where-the-code-starts-and-ends)
- [Leg A: create an order](#leg-a-create-an-order)
- [Leg B: an outbox relay sends a request](#leg-b-an-outbox-relay-sends-a-request)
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
| **Outbox** | A table of requests waiting to be sent, one per participant: the **payment outbox** and the **restaurant approval outbox**. | |
| **Outbox message** | One row of an outbox: a request payload plus an outbox status and a saga status. | |
| **Outbox status** | Was the message **sent** to Kafka? `STARTED → COMPLETED` or `FAILED`. | saga status |
| **Saga status** | Where the **saga** is: `STARTED → PROCESSING → SUCCEEDED`, or `→ COMPENSATING → COMPENSATED`, or `FAILED`. | outbox status |
| **Relay** | The job that reads the unsent outbox messages and publishes them. | "scheduler", which names the trigger, not the job |
| **Cleaner** | The job that deletes the outbox messages of finished sagas, every midnight. | |

The participant is always written in full, `Payment…` or `RestaurantApproval…`, like the topics
(`payment-request`, `restaurant-approval-request`) and the tables (`payment_outbox`, `restaurant_approval_outbox`).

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

One order is **not** one call stack. It is several short **legs**, and the outbox tables are the only link between
them. Each leg:

- **starts** on one of three triggers: `@RestController`, `@KafkaListener` or `@Scheduled`;
- **ends** on one of two things: a **database commit** or a **Kafka send**.

To list every leg of the service:

```bash
grep -rn "@RestController\|@KafkaListener\|@Scheduled" order-service --include=*.kt
```

The legs of one order:

| # | Trigger | Entry class | What happens | Ends with |
|---|---|---|---|---|
| A | `POST /orders` | `OrderController` | order `PENDING` + payment request (pay) added to the payment outbox | commit |
| B | `@Scheduled` | `PaymentOutboxRelay` | the payment request is sent | Kafka send |
| | | | *payment-service works* | |
| C | `@KafkaListener` | `PaymentResponseKafkaListener` | order `PAID` + restaurant approval request added to its outbox | commit |
| B | `@Scheduled` | `RestaurantApprovalOutboxRelay` | the restaurant approval request is sent | Kafka send |
| | | | *restaurant-service works* | |
| C | `@KafkaListener` | `RestaurantApprovalResponseKafkaListener` | order `APPROVED`, or `CANCELLING` + refund request in the payment outbox | commit |
| B | `@Scheduled` | `PaymentOutboxRelay` | the refund request is sent | Kafka send |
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
        participant Out as PaymentOutbox
    end
    box domain
        participant Dom as OrderDomainService
    end
    box output adapters
        participant AI as AIOrderNoteInterpreter
        participant Repo as OrderRepositoryImpl
    end

    Ctrl->>Svc: createOrder(CreateOrderCommand)
    Svc->>AI: interpret(orderNotes)
    AI-->>Svc: OrderPreferences (or null on failure)
    Note over Tx: @Transactional starts
    Svc->>Tx: persistOrderAndOutbox(command, preferences)
    Tx->>Tx: check customer and restaurant exist<br/>CreateOrderCommand.toDomain() → Order
    Tx->>Dom: validateAndInitiateOrder(Order, Restaurant)
    Dom-->>Tx: OrderCreatedEvent (Order PENDING)
    Tx->>Repo: save(Order) → OrderEntity
    Tx->>Out: addRequest(OrderCreatedEvent.toPaymentRequest())
    Note over Out: PaymentRequestPayload → JSON<br/>PaymentOutboxMessage (saga STARTED, outbox STARTED)
    Note over Tx: COMMIT: order and request saved together
    Svc-->>Ctrl: CreateOrderResponse (tracking id, PENDING)
```

The AI call is outside the transaction on purpose. It is slow and it is a nice-to-have, which is the only reason
`CreateOrderTransaction` is a separate class.

`GET /orders/{trackingId}` is a one-step leg: `OrderController → TrackOrderService → OrderRepository`, and nothing
is written.

---

## Leg B: an outbox relay sends a request

The two relays have the same shape. Here is the payment one. The restaurant approval relay is the same with
`RestaurantApproval…` names and only picks up rows in saga status `PROCESSING`.

```mermaid
sequenceDiagram
    autonumber
    box application
        participant Relay as PaymentOutboxRelay
        participant Out as PaymentOutbox
    end
    box messaging adapter
        participant Pub as PaymentRequestKafkaPublisher
    end
    participant K as Kafka

    Note over Relay: @Scheduled, every 10 s
    Relay->>Out: findByOutboxStatusAndSagaStatus(STARTED, STARTED | COMPENSATING)
    Out-->>Relay: list of PaymentOutboxMessage
    loop each message
        Relay->>Pub: publish(message, callback)
        Pub->>Pub: OutboxPayloadSerializer.deserialize → PaymentRequestPayload<br/>PaymentRequestPayload.toAvro(sagaId) → PaymentRequestAvroModel
        Pub->>K: send(payment-request, key = sagaId)
        K-->>Pub: ack or error
        Pub->>Relay: callback(message, COMPLETED | FAILED)
        Relay->>Out: save(message with new outbox status)
    end
```

The saga status selects **which** requests a relay sends:

| Relay | Saga statuses picked up | Request |
|---|---|---|
| `PaymentOutboxRelay` | `STARTED` | pay |
| `PaymentOutboxRelay` | `COMPENSATING` | refund (same row, payload replaced) |
| `RestaurantApprovalOutboxRelay` | `PROCESSING` | restaurant approval |

If anything throws before the send, the row stays `STARTED` and the next run sends it again.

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
        participant POut as PaymentOutbox
        participant ROut as RestaurantApprovalOutbox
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
    Step->>POut: findBySagaIdAndSagaStatus(sagaId, STARTED)
    alt no row: already handled
        POut-->>Step: null
        Note over Step: log and return (idempotent)
    else row found
        Step->>Repo: findById(orderId) → Order
        Step->>Dom: payOrder(Order)
        Dom-->>Step: OrderPaidEvent (Order PAID)
        Step->>Repo: save(Order)
        Step->>POut: save(row.updatedWith(order, PROCESSING))
        Step->>ROut: addRequest(OrderPaidEvent.toRestaurantApprovalRequest())
        Note over Step: COMMIT: order and both rows saved together
    end
```

Every response follows the same route: **listener → use case method → step method → domain → outboxes**.

| Response (Avro status) | Use case method | Step method | Order | Outbox effect |
|---|---|---|---|---|
| payment `COMPLETED` | `HandlePaymentResponseUseCase.paymentCompleted` | `PaymentSagaStep.process` | `PENDING → PAID` | payment row `PROCESSING`; new restaurant approval request |
| payment `FAILED` | `HandlePaymentResponseUseCase.paymentFailed` | `PaymentSagaStep.compensate` | `PENDING → CANCELLED` (or `CANCELLING → CANCELLED`) | payment row `FAILED` (approval row `FAILED` too, if any) |
| payment `CANCELLED` (refunded) | `HandlePaymentResponseUseCase.paymentRefunded` | `PaymentSagaStep.compensate` | `CANCELLING → CANCELLED` | both rows `COMPENSATED` |
| approval `APPROVED` | `HandleRestaurantApprovalResponseUseCase.orderApproved` | `RestaurantApprovalSagaStep.process` | `PAID → APPROVED` | both rows `SUCCEEDED` |
| approval `REJECTED` | `HandleRestaurantApprovalResponseUseCase.orderRejected` | `RestaurantApprovalSagaStep.compensate` | `PAID → CANCELLING` | approval row `COMPENSATING`; payment row `COMPENSATING` with the refund request, outbox `STARTED` again |

`@Transactional` is on the use case methods, not on `process` and `compensate`. Those two are called from inside the
same class, where Spring's transaction proxy does not run.

---

## Data shapes and mappers

Each data shape belongs to **one** layer. A mapper converts across exactly **one** boundary and lives on the outer
side of it.

| Shape | Examples | Lives in | Never seen in |
|---|---|---|---|
| Avro model (Kafka wire format) | `PaymentRequestAvroModel`, `PaymentResponseAvroModel`, `RestaurantApproval…AvroModel` | messaging adapter | application, domain |
| JPA entity (table format) | `OrderEntity`, `PaymentOutboxEntity`, `RestaurantApprovalOutboxEntity` | persistence adapter | application, domain |
| Command, query, response | `CreateOrderCommand`, `PaymentResponse`, `RestaurantApprovalResponse` | application (ports) | domain |
| Request payload, outbox message | `PaymentRequestPayload`, `PaymentOutboxMessage`, `RestaurantApprovalRequestPayload` | application (outbox) | domain |
| Aggregate, domain event | `Order`, `OrderPaidEvent` | domain | |

| Mapper | Boundary | Converts |
|---|---|---|
| `AvroMapper.kt` | Avro ↔ application | `PaymentRequestPayload.toAvro()`, `PaymentResponseAvroModel.toPaymentResponse()`, … |
| `*DataAccessMapper` | JPA entity ↔ application or domain | `toEntity()`, `toMessage()`, … |
| `PaymentRequestMapper.kt`, `RestaurantApprovalRequestMapper.kt` | domain event → request | `OrderCreatedEvent.toPaymentRequest()`, `OrderCancellingEvent.toRefundRequest()`, `OrderPaidEvent.toRestaurantApprovalRequest()` |
| `CreateOrderMapper.kt` | command → domain | `CreateOrderCommand.toDomain()` |
| `OutboxPayloadSerializer` | request payload ↔ JSON in the outbox | `serialize()`, `deserialize()` |
| `SagaStatusMapper.kt` | order status → saga status | `OrderStatus.toSagaStatus()` |

---

## Naming rules

| Suffix | Meaning | Layer |
|---|---|---|
| `*UseCase` | input port: something the application can do | application |
| `*Service` | implements a `*UseCase` | application |
| `*SagaStep` | one saga exchange, with `process` and `compensate`; implements the use case of its responses | application |
| `*Outbox` | adds, finds and saves the requests of one outbox | application |
| `*OutboxRelay` / `*OutboxCleaner` | sends the unsent requests / deletes the finished ones | application |
| `*Repository` / `*Publisher` | output port | application |
| `*Request…` / `*Response` / `*Payload` | data exchanged with a participant | application |
| `*Event` | a fact about the Order | domain |
| `*KafkaListener` / `*KafkaPublisher` / `*RepositoryImpl` | adapter implementing a port | adapters |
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
│   │   ├── payment/                   HandlePaymentResponseUseCase, PaymentSagaStep, dto/PaymentResponse
│   │   ├── restaurantapproval/        HandleRestaurantApprovalResponseUseCase, RestaurantApprovalSagaStep, dto/…
│   │   └── SagaStatusMapper.kt
│   ├── outbox/
│   │   ├── OutboxPayloadSerializer.kt
│   │   ├── payment/                   PaymentOutbox, PaymentOutboxMessage, PaymentRequestPayload,
│   │   │                              PaymentOutboxRelay, PaymentOutboxCleaner, PaymentRequestMapper.kt
│   │   └── restaurantapproval/        same shape, RestaurantApproval… names
│   └── port/output/                   persistence/ (…Repository), messaging/ (…Publisher), ai/
└── adapters/
    ├── order-adapter-rest/            OrderController
    ├── order-adapter-messaging/       listener/kafka/…KafkaListener (incl. CustomerKafkaListener), publisher/kafka/…KafkaPublisher, mapper/AvroMapper.kt
    ├── order-adapter-persistence/     order/, customer/, restaurant/, outbox/payment/, outbox/restaurantapproval/
    └── order-adapter-ai/              AIOrderNoteInterpreter
```

To follow one order at runtime, search the logs for its **saga id**: it is the Kafka key of every request and
response of that order.
