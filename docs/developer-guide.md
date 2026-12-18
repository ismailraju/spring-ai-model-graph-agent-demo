# Developer Guide — Spring AI ModelGraphAgent-style Demo

This guide explains how the demo project is structured, how to run it, and how to extend it.

## 1. Purpose

This project is a **conceptual example** inspired by the Spring team's experimental **Spring AI Agent / ModelGraphAgent** announcement (Dec 15 engineering roundup).

It demonstrates the announced pattern:

- an AI agent modeled as a **typed graph of nodes and edges** (not a free-running LLM loop),
- a **model node** for request understanding/classification,
- **conditional routing**,
- **tool nodes** (Java functions/services),
- **human-in-the-loop approval** (interrupt + resume),
- **checkpointing** after nodes and **resume after crash**,
- **observability** hooks,
- **offline testing** without calling a real LLM.

The graph runtime in `com.example.agent.graph` is a small local implementation to make the pattern runnable. It is **not** the official Spring API.

## 2. Tech stack

- Java 21
- Spring Boot 3.4.x
- Maven
- Spring AI (optional dependency, used only by the `llm` profile classifier)
- Jackson (checkpoint serialization)
- JUnit 5

## 3. Project structure

```text
spring-ai/
├── pom.xml
├── README.md
├── LICENSE
├── .gitignore
├── .gitattributes
├── docs/
│   ├── developer-guide.md              # this document
│   ├── flow-diagram.md                 # graph/flow diagrams
│   └── model-graph-agent-concept.md    # concept notes
├── data/checkpoints/                   # runtime checkpoint files (local, gitignored)
└── src/
    ├── main/
    │   ├── java/com/example/agent/
    │   │   ├── AgentApplication.java
    │   │   ├── config/
    │   │   │   └── OpenApiConfig.java
    │   │   ├── graph/                  # minimal typed graph runtime
    │   │   │   ├── Graph.java
    │   │   │   ├── GraphBuilder.java
    │   │   │   ├── Node.java
    │   │   │   ├── NodeResult.java
    │   │   │   ├── Edge.java
    │   │   │   ├── GraphContext.java
    │   │   │   ├── GraphExecutor.java
    │   │   │   ├── GraphExecution.java
    │   │   │   ├── ExecutionStatus.java
    │   │   │   ├── HumanDecision.java
    │   │   │   ├── Checkpoint.java
    │   │   │   ├── CheckpointStore.java
    │   │   │   ├── FileCheckpointStore.java
    │   │   │   ├── GraphObserver.java
    │   │   │   └── LoggingGraphObserver.java
    │   │   └── payments/
    │   │       ├── domain/             # Order, PaymentStatus, RefundResult
    │   │       ├── service/            # OrderService, PaymentService (tool-like services)
    │   │       └── agent/              # payment-support agent
    │   │           ├── PaymentAgentConfiguration.java
    │   │           ├── AgentController.java
    │   │           ├── AgentExceptionHandler.java
    │   │           ├── RefundAgentState.java
    │   │           ├── RequestIntent.java
    │   │           ├── RequestClassifier.java
    │   │           ├── RuleBasedRequestClassifier.java
    │   │           ├── ClassificationResult.java
    │   │           └── nodes/
    │   │               ├── ClassifyRequestNode.java
    │   │               ├── RetrieveOrderNode.java
    │   │               ├── VerifyPaymentNode.java
    │   │               ├── HumanApprovalNode.java
    │   │               ├── ExecuteRefundNode.java
    │   │               └── RespondNode.java
    │   └── resources/
    │       └── application.yml
    └── test/java/com/example/agent/payments/agent/
        └── PaymentSupportAgentTest.java
```

## 4. Core concepts

### 4.1 Typed state

`RefundAgentState` is the single typed object that flows through the graph. Every node reads from and writes to it.

Why this matters:
- compile-time visibility into what the agent carries,
- easy serialization/checkpointing,
- easy assertions in tests.

Rule of thumb: keep state explicit and business-meaningful (intent, orderId, order, approval, result, response).

### 4.2 Nodes

A node implements:

```java
NodeResult<S> apply(S state, GraphContext context) throws Exception;
```

It returns one of:
- `NodeResult.continueTo(state, "next-node")` — go to a specific node.
- `NodeResult.continueWithEdge(state)` — let the graph edge/router decide.
- `NodeResult.end(state)` — finish execution.
- `NodeResult.interrupt(state, prompt, context)` — pause for human input.

### 4.3 Edges / routing

Edges are configured in `PaymentAgentConfiguration`:

- unconditional edge: `.edge("verify-payment", "human-approval")`
- conditional route: `.route("classify-request", state -> switch (state.getIntent()) { ... })`
- terminal edge: `.end("respond")`

The executor prefers an explicit next node returned by a node; if none is provided it resolves the configured edge.

### 4.4 Human-in-the-loop interrupt/resume

`HumanApprovalNode` demonstrates the pattern:

1. First invocation (no decision in context): returns `NodeResult.interrupt(...)` with a prompt and context.
2. Executor saves a checkpoint with status `WAITING_FOR_APPROVAL` and `nextNodeId = human-approval`.
3. A human decides via API.
4. Executor reloads checkpoint and invokes the **same node** again, passing `HumanDecision`.
5. Node continues to `execute-refund` or `respond`.

This makes approval a first-class graph state, not an ad-hoc `if` in a controller.

### 4.5 Checkpointing

`GraphExecutor` persists a checkpoint after every node through `CheckpointStore`.

Default implementation: `FileCheckpointStore` (JSON file per execution).

Checkpoint contains:
- execution id / graph name
- status
- next node id
- typed state
- pending prompt/context (for approval)
- last node id
- timestamp

Because the checkpoint is written before returning the interrupt to the caller, the process can crash and be resumed later.

### 4.6 Observability

`GraphObserver` receives callbacks:
- `beforeNode`
- `afterNode`
- `onRoute`
- `onInterrupt`
- `onComplete`
- `onError`

`LoggingGraphObserver` logs these events. Replace/compose with Micrometer or OpenTelemetry in a real system.

### 4.7 Offline testing

`RequestClassifier` is an interface. Tests use `RuleBasedRequestClassifier` (no network, no LLM). You can add another implementation (for example an LLM-backed classifier) and select it with a Spring profile.

This is the key design choice that makes agent logic testable in CI.

## 5. Running locally

### Prerequisites

- Java 21+
- Maven 3.9+

### Run tests

```bash
mvn test
```

### Run the application

```bash
mvn spring-boot:run
```

Default profile uses the rule-based classifier (no API key needed).

### Use a real LLM classifier (optional)

The demo ships with a rule-based classifier. To use a real model, add an LLM-backed `RequestClassifier` implementation (for example with Spring AI `ChatClient`) and wire it as a Spring bean/profile.

## 6. REST API

Base path: `/api/agent/runs`

### Start a run

```bash
curl -X POST http://localhost:8080/api/agent/runs \
  -H "Content-Type: application/json" \
  -d '{"requestId":"req-1","userMessage":"I want a refund for order ORD-1001, I was charged twice."}'
```

### Resume after approval

```bash
curl -X POST http://localhost:8080/api/agent/runs/{executionId}/approval \
  -H "Content-Type: application/json" \
  -d '{"approved":true, "reviewer":"alice", "note":"Verified duplicate charge"}'
```

### Get run state

```bash
curl http://localhost:8080/api/agent/runs/{executionId}
```

## 7. Demo data

`OrderService` contains in-memory orders:

| Order ID | Customer | Amount | Payment status | Expected refund behavior |
|---|---|---:|---|---|
| ORD-1001 | C-42 | 49.99 USD | PAID | Eligible, pauses for approval |
| ORD-1002 | C-77 | 19.00 USD | REFUNDED | Not eligible, completes immediately |
| ORD-1003 | C-15 | 120.00 USD | PENDING | Not eligible, completes immediately |

## 8. How to extend

### Add a new node

1. Create a `Node<RefundAgentState>` class in `payments/agent/nodes`.
2. Give it a stable `ID`.
3. Register it in `PaymentAgentConfiguration#paymentSupportGraph`.
4. Add edges/routes to connect it.
5. Add/adjust tests.

Example use cases:
- fraud-check node before approval,
- notification node after refund,
- sub-agent node that delegates to another graph.

### Add a new intent

1. Add enum value to `RequestIntent`.
2. Update classifier(s).
3. Update routing in `PaymentAgentConfiguration`.
4. Add node(s) for the new flow.
5. Add tests.

### Add a real tool integration

Replace `OrderService` / `PaymentService` stub logic with real clients (DB, REST, messaging). Keep the node interface the same; the graph does not care where data comes from.

### Swap checkpoint storage

Implement `CheckpointStore<RefundAgentState>` for Postgres/Redis/S3. The executor only depends on the interface.

### Add stronger observability

Implement `GraphObserver<RefundAgentState>` to emit:
- Micrometer timers per node,
- OpenTelemetry spans,
- structured audit events for approvals/refunds.

## 9. Design notes / tradeoffs

- **Sequential executor:** the demo runs one node at a time. The announcement mentions parallel branches/sub-agents; those can be added by introducing join nodes and concurrent node execution.
- **Same-node resume for interrupts:** simple and reliable for human approval. Alternative designs use a dedicated "resume token" or separate approval node.
- **File checkpoints:** great for local demos; use a transactional store in production.
- **Mutable state object:** convenient for Jackson and demos. For stricter immutability, use records + copy-on-write updates.
- **No real auth on approval endpoint:** add authentication/authorization before exposing approval APIs.

## 10. Mapping to the announcement

| Announcement concept | Demo implementation |
|---|---|
| ModelGraphAgent / typed graph | `Graph<RefundAgentState>`, `GraphBuilder`, `Node` |
| Model node | `RequestClassifier` + `ClassifyRequestNode` |
| Conditional routing | `route(ClassifyRequestNode.ID, ...)` |
| Tool node / Java function | `OrderService`, `PaymentService` called by nodes |
| Human-in-the-loop approval | `HumanApprovalNode` + `/approval` endpoint |
| Checkpointing after graph nodes | `GraphExecutor` + `FileCheckpointStore` |
| Resume after crash | reload checkpoint by executionId, resume with decision |
| Tracing and observability | `GraphObserver`, `LoggingGraphObserver` |
| Offline testing without actual LLM | `RuleBasedRequestClassifier` + JUnit tests |
