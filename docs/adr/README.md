# Architecture Decision Records

Each ADR records one architecture decision: its context, the options considered, the choice and its consequences.
The work needed to implement it lives in a plan with the same number in [`../plans/`](../plans/).

## Index

| ADR | Decision | Status | Services | Plan |
|---|---|---|---|---|
| [ADR-0001](0001-sync-customer-data.md) | Replicate customer data from customer-service to order-service through Kafka events | accepted | customer-service, order-service | [PLAN-0001](../plans/0001-sync-customer-data.md) — in-progress |
| [ADR-0002](0002-order-status-history.md) | Record every status change of an order in an order history table owned by order-service | proposed | order-service | [PLAN-0002](../plans/0002-order-status-history.md) — todo |
| [ADR-0003](0003-kubernetes-deployment.md) | Run the services on Kubernetes, locally on kind and in production on GKE, from one set of Kustomize manifests | accepted | customer-service, order-service, payment-service, restaurant-service | [PLAN-0003](../plans/0003-kubernetes-deployment.md) — in-progress |
| [ADR-0004](0004-outbox-cdc-debezium.md) | Publish the outbox events with change data capture (Debezium) instead of polling relays | proposed | customer-service, order-service, payment-service, restaurant-service | [PLAN-0004](../plans/0004-outbox-cdc-debezium.md) — in-progress |
| [ADR-0005](0005-observability.md) | Observe the system on GKE with Google Cloud Managed Service for Prometheus, Cloud Logging and Cloud Monitoring alerts sent by email | proposed | customer-service, order-service, payment-service, restaurant-service | [PLAN-0005](../plans/0005-observability.md) — todo |

## Conventions

- **File name**: `NNNN-short-kebab-case-title.md`. Numbers are assigned in order and never reused; files are never
  moved or renamed, so references like `ADR-0001` stay valid.
- **New ADR**: copy [`templates/adr-template.md`](templates/adr-template.md), take the next number, add a row to the
  index. If it needs implementation work, create the plan from
  [`../plans/templates/plan-template.md`](../plans/templates/plan-template.md) with the **same number**.
- **ADR status**: `proposed` → `accepted`, or `rejected` / `superseded`.
- **Plan status**: `todo` → `in-progress` → `done`. Tick tasks in the plan, never in the ADR.
- **Changing a decision**: don't rewrite an accepted ADR. Write a new one with `supersedes: ADR-XXXX`, and set
  `status: superseded` + `superseded-by: ADR-YYYY` in the old one.
- **Never delete** an ADR or a plan: they are the project's history.
- **Reference them** in commits and pull requests, e.g. `feat(customer): add outbox publisher (ADR-0001)`.

## Finding an ADR

```bash
grep -l "status: accepted" docs/adr/*.md      # by status
grep -l "order-service" docs/adr/*.md         # by service
grep -l "status: in-progress" docs/plans/*.md # plans being worked on
```
