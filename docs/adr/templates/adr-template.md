---
id: ADR-NNNN
title: <Decision, stated as what we do>
status: proposed         # proposed | accepted | rejected | superseded
services: [<service>]
plan: ../plans/NNNN-<slug>.md   # or — if no implementation work
created: YYYY-MM-DD
updated: YYYY-MM-DD
supersedes: —
superseded-by: —
---

# ADR-NNNN: <Decision, stated as what we do>

## Context

The problem, the current state of the system, and the constraints the solution must satisfy.

## Decision

What we do, in one or two sentences, then the rules that come with it.

### Diagram

<!-- Mermaid, rendered by GitHub/GitLab/IntelliJ. Draft it at https://mermaid.live
     Pick the type by the question it answers:
       sequenceDiagram  → who talks to whom, in which order
       flowchart        → which components exist and how they connect
       erDiagram        → which data lives where
       stateDiagram-v2  → lifecycle / status transitions
     Keep it on one screen: bigger usually means two decisions. -->

```mermaid
sequenceDiagram
    participant A as service-a
    participant B as service-b
    A->>B: message
```

## Options considered

| Option | Verdict | Reason |
|---|---|---|
| | | |

## Consequences

**Positive**
- ...

**Negative / accepted trade-offs**
- ...

## Possible later evolution

- ...
