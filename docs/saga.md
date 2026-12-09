# Order saga

An order goes through two services before it is final: **payment-service** takes the price from the customer's
credit, then **restaurant-service** approves the order. order-service drives the saga: it reacts to each answer,
changes the order's status and sends the next request.

This page is the business view. For the classes, the words we use and how a message moves through the code, see
[order-service-flows.md](order-service-flows.md).

- [How the saga is built](#how-the-saga-is-built)
- [Order statuses](#order-statuses)
- [Scenario 1: order approved](#scenario-1-order-approved-happy-path)
- [Scenario 2: payment failed](#scenario-2-payment-failed)
- [Scenario 3: restaurant rejected, customer refunded](#scenario-3-restaurant-rejected-customer-refunded)
- [Scenario 4: refund failed (not handled yet)](#scenario-4-refund-failed-not-handled-yet)
- [Technical failures (not handled yet)](#technical-failures-not-handled-yet)

## How the saga is built

Each step is a `SagaStep` in `order-application/.../saga/`:

| Step | `process` (happy path) | `compensate` (failure) |
|---|---|---|
| `PaymentSagaStep` | payment completed: `PENDING → PAID`, sends the approval request | payment failed or refunded: `→ CANCELLED` |
| `RestaurantApprovalSagaStep` | restaurant approved: `PAID → APPROVED` | restaurant rejected: `PAID → CANCELLING`, sends the refund request |

Each saga step saves the order, the saga state **and** its requests in one transaction, so a request exists only if
the order change was committed. A request is an event of the `outbox_event` table, which Debezium sends to Kafka after
the commit ([docs/outbox-cdc.md](outbox-cdc.md)). payment-service and restaurant-service send their answers the same
way.

The saga state is one row per step: `payment_saga` and `restaurant_approval_saga` (`PaymentSagaStore`,
`RestaurantApprovalSagaStore`). The unique index is on `type, saga_id`, and a `version` column rejects an update made
from a stale copy. Its saga status moves with the saga:

| Step | `payment_saga` row | `restaurant_approval_saga` row | Events written |
|---|---|---|---|
| Order created | new, `STARTED` | | payment request (`PENDING`) |
| Payment completed | `PROCESSING` | new, `PROCESSING` | approval request (`PAID`) |
| Payment failed | `FAILED` | | |
| Restaurant approved | `SUCCEEDED` | `SUCCEEDED` | |
| Restaurant rejected | `COMPENSATING` | `COMPENSATING` | refund request (`CANCELLED`) |
| Payment refunded | `COMPENSATED` | `COMPENSATED` | |
| Refund failed (scenario 4) | `FAILED` | `FAILED` | |

A saga step first looks up its row in the status it expects. If there is none, the response was already handled
and the step does nothing, which makes the steps idempotent.

The events below are each service's domain events. On Kafka they travel as Avro models whose **status** field tells
the receiver which case it is:

| Topic | Avro model | Status field | Values |
|---|---|---|---|
| `payment-request` | `PaymentRequestAvroModel` | `paymentOrderStatus` | `PENDING` (pay), `CANCELLED` (refund) |
| `payment-response` | `PaymentResponseAvroModel` | `paymentStatus` | `COMPLETED`, `FAILED`, `CANCELLED` (refunded) |
| `restaurant-approval-request` | `RestaurantApprovalRequestAvroModel` | `restaurantOrderStatus` | `PAID` |
| `restaurant-approval-response` | `RestaurantApprovalResponseAvroModel` | `orderApprovalStatus` | `APPROVED`, `REJECTED` |

## Order statuses

```mermaid
stateDiagram-v2
    [*] --> PENDING: order created
    PENDING --> PAID: payment completed
    PENDING --> CANCELLED: payment failed
    PAID --> APPROVED: restaurant approved
    PAID --> CANCELLING: restaurant rejected, refund requested
    CANCELLING --> CANCELLED: payment refunded
    APPROVED --> [*]
    CANCELLED --> [*]
```

| Scenario | Order statuses | Messages |
|---|---|---|
| 1. Approved | `PENDING → PAID → APPROVED` | 4 |
| 2. Payment failed | `PENDING → CANCELLED` | 2 |
| 3. Rejected and refunded | `PENDING → PAID → CANCELLING → CANCELLED` | 6 |

---

## Scenario 1: order approved (happy path)

The customer has enough credit and the restaurant accepts the order.

```mermaid
sequenceDiagram
    autonumber
    actor C as Customer
    participant O as order-service
    participant P as payment-service
    participant R as restaurant-service

    C->>O: POST /orders
    Note over O: Order PENDING
    O->>P: OrderCreatedEvent<br/>payment-request · PENDING
    Note over P: price taken from credit<br/>Payment COMPLETED
    P-->>O: PaymentCompletedEvent<br/>payment-response · COMPLETED
    Note over O: PaymentSagaStep.process<br/>Order PAID
    O->>R: OrderPaidEvent<br/>restaurant-approval-request · PAID
    Note over R: restaurant active,<br/>products available<br/>OrderApproval APPROVED
    R-->>O: OrderApprovedEvent<br/>restaurant-approval-response · APPROVED
    Note over O: RestaurantApprovalSagaStep.process<br/>Order APPROVED ✔ (end)
```

1. **Customer → order-service:** the customer places the order. order-service validates it and saves it as
   **`PENDING`**.
2. **`OrderCreatedEvent`:** order-service asks payment-service to take the price (`payment-request`, status
   `PENDING`). payment-service takes the price from the customer's credit, saves the payment as `COMPLETED` and writes
   the answer to its `outbox_event`.
3. **`PaymentCompletedEvent`:** Debezium sends the answer (`payment-response`, status
   `COMPLETED`). `PaymentSagaStep.process` marks the order **`PAID`**.
4. **`OrderPaidEvent`:** the approval request is saved to `outbox_event` with the order, and Debezium sends it to restaurant-service
   (`restaurant-approval-request`). restaurant-service checks that the restaurant is active and every product is
   available, saves the approval and writes the answer to its `outbox_event`.
5. **`OrderApprovedEvent`:** Debezium sends the answer
   (`restaurant-approval-response`, status `APPROVED`). `RestaurantApprovalSagaStep.process` marks the order **`APPROVED`**.
   It's the last step, so nothing more is sent.

---

## Scenario 2: payment failed

The customer doesn't have enough credit (or the payment is invalid). Nothing was taken, so there is nothing to undo.

```mermaid
sequenceDiagram
    autonumber
    actor C as Customer
    participant O as order-service
    participant P as payment-service
    participant R as restaurant-service

    C->>O: POST /orders
    Note over O: Order PENDING
    O->>P: OrderCreatedEvent<br/>payment-request · PENDING
    Note over P: not enough credit<br/>credit left unchanged<br/>Payment FAILED
    P-->>O: PaymentFailedEvent<br/>payment-response · FAILED
    Note over O: PaymentSagaStep.compensate<br/>Order CANCELLED ✘ (end)
    Note over R: never contacted
```

1. **Customer → order-service:** the order is saved as **`PENDING`**, the same as in scenario 1.
2. **`OrderCreatedEvent`:** order-service asks payment-service to take the price. payment-service finds the credit
   too low: it saves the payment as `FAILED` for the record, leaves the credit unchanged and writes the answer, with
   its failure messages, to its `outbox_event`.
3. **`PaymentFailedEvent`:** the answer arrives on `payment-response` with the status `FAILED`, and
   `PaymentSagaStep.paymentFailed` runs. `PaymentSagaStep.compensate` marks the order **`CANCELLED`** and
   stores the failure messages. No money was taken, so the saga ends.
   restaurant-service never hears about this order.

---

## Scenario 3: restaurant rejected, customer refunded

The payment succeeds, but the restaurant can't take the order (restaurant inactive, product unavailable, ...).
The payment already happened, so the saga must **compensate**: give the money back before cancelling the order.

```mermaid
sequenceDiagram
    autonumber
    actor C as Customer
    participant O as order-service
    participant P as payment-service
    participant R as restaurant-service

    C->>O: POST /orders
    Note over O: Order PENDING
    O->>P: OrderCreatedEvent<br/>payment-request · PENDING
    Note over P: price taken from credit<br/>Payment COMPLETED
    P-->>O: PaymentCompletedEvent<br/>payment-response · COMPLETED
    Note over O: PaymentSagaStep.process<br/>Order PAID
    O->>R: OrderPaidEvent<br/>restaurant-approval-request · PAID
    Note over R: restaurant inactive or<br/>product unavailable<br/>OrderApproval REJECTED
    R-->>O: OrderRejectedEvent<br/>restaurant-approval-response · REJECTED
    rect rgba(220, 120, 0, 0.12)
    Note over O,P: compensation
    Note over O: RestaurantApprovalSagaStep.compensate<br/>Order CANCELLING
    O->>P: OrderCancellingEvent<br/>payment-request · CANCELLED
    Note over P: price given back as credit<br/>Payment CANCELLED
    P-->>O: PaymentRefundedEvent<br/>payment-response · CANCELLED
    Note over O: PaymentSagaStep.compensate<br/>Order CANCELLED ✘ (end)
    end
```

Steps 1 to 4 are the same as in scenario 1: the order ends up **`PAID`** and is sent to restaurant-service.

5. **`OrderRejectedEvent`:** restaurant-service finds a problem, saves the approval as `REJECTED` and answers with
   its failure messages (`restaurant-approval-response`, status `REJECTED`). `RestaurantApprovalSagaStep.compensate` marks the
   order **`CANCELLING`**. It isn't cancelled yet, because the customer has already paid.
6. **`OrderCancellingEvent`:** the refund request is saved to `outbox_event` with the order, as a new event, and
   Debezium sends it to payment-service.
   It uses the **same topic** as the payment, `payment-request`, with the status `CANCELLED`. payment-service finds
   the payment by order id, adds the price back to the customer's credit (a `CREDIT` history entry), saves the
   payment as `CANCELLED` and writes the answer to its `outbox_event`.
7. **`PaymentRefundedEvent`:** the answer arrives on `payment-response` with the status `CANCELLED`, and
   `PaymentSagaStep.paymentRefunded` runs. `PaymentSagaStep.compensate` marks the order **`CANCELLED`**. The
   saga ends, and the customer has their money back.

`PaymentSagaStep.compensate` ends both scenario 2 and scenario 3. That's why `Order.cancel()` accepts both
`PENDING` (payment failed) and `CANCELLING` (refund done).

---

## Scenario 4: refund failed (not handled yet)

This is the same as scenario 3, except that the refund itself fails at step 6 (the payment has an invalid price,
for example).

```mermaid
sequenceDiagram
    autonumber
    participant O as order-service
    participant P as payment-service

    Note over O: Order CANCELLING<br/>(after a rejection, scenario 3 step 5)
    O->>P: OrderCancellingEvent<br/>payment-request · CANCELLED
    Note over P: refund invalid<br/>credit left unchanged<br/>Payment FAILED
    P-->>O: PaymentFailedEvent<br/>payment-response · FAILED
    Note over O: PaymentSagaStep.compensate<br/>Order CANCELLED ⚠ customer not refunded
```

1. **`OrderCancellingEvent`:** order-service asks for the refund, the same as in scenario 3.
2. **`PaymentFailedEvent`:** payment-service can't refund, so it answers `FAILED`. order-service handles it like a
   failed payment (`paymentFailed`) and marks the order **`CANCELLED`**, **but the customer never got their money
   back**.

If payment-service can't find the payment, the credit entry or the credit history, it throws instead and sends no
answer. The order then stays **`CANCELLING`** forever.

---

## Technical failures (not handled yet)

- **The same message arrives twice:** handled. Each step looks up its saga row in the saga status it expects and
  ignores the answer if the row has already moved on. Two copies at the same time: the loser fails on the unique index
  or the version, and the Kafka listener skips it.
- **Kafka is down after the commit:** handled. The events are in PostgreSQL's WAL, and Debezium sends them once Kafka
  is back, from the position its replication slot keeps.
- **No answer ever comes:** there is no timeout for orders that stay `PENDING`, `PAID` or `CANCELLING`.
