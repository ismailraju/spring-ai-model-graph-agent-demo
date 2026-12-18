# Spring AI Model Graph Agent Demo

A small Java/Spring Boot demo that models an AI-style agent as a **typed graph of nodes and edges** instead of a free-running LLM loop.

The project demonstrates the core ideas behind the experimental Spring AI "ModelGraphAgent" concept: explicit control flow, typed state, tool nodes, human-in-the-loop approval, checkpointing, and resumable execution.

> **Note:** This is a conceptual demo, not the official Spring AI Agent / `ModelGraphAgent` API. The graph runtime in this repository is a small, self-contained implementation so the pattern can be run and tested today.

## What this demo shows

The example implements a **payment-support agent** with the following flow:

1. **Classify request** - determines intent (refund, order status, or unsupported).
2. **Route by intent** - conditional edges pick the next step.
3. **Retrieve order** - loads order data via a tool/service node.
4. **Verify payment** - checks refund eligibility.
5. **Human approval** - pauses execution before issuing a refund.
6. **Execute refund** - performs the refund after approval.
7. **Respond** - returns a deterministic final response.

### Capabilities demonstrated

- **Typed agent graph** (`Graph<RefundAgentState>`) with an explicit state object
- **Conditional routing** based on state
- **Human-in-the-loop approval** via interrupt + resume
- **Checkpointing after nodes** (pluggable `CheckpointStore`, file-based store included)
- **Resume after restart** by reloading a checkpoint and providing a human decision
- **Observability hooks** via `GraphObserver`
- **Offline tests with no LLM** using a deterministic classifier

## Project layout

```text
src/main/java/com/example/agent/
  graph/                 # Minimal typed graph runtime (nodes, edges, executor, checkpoints)
  payments/domain/       # Domain model (Order, PaymentStatus, RefundResult)
  payments/service/      # Tool-like services (order/payment/refund)
  payments/agent/        # Payment-support graph, nodes, state, controller
src/test/java/           # Offline tests (no LLM required)
docs/                    # Developer guide and concept/flow diagrams
```

## Getting started

### Prerequisites

- Java 21+
- Maven 3.9+

### Run tests

```bash
mvn test
```

The tests use `RuleBasedRequestClassifier`, so they do not call any external model.

### Run the application

```bash
mvn spring-boot:run
```

The app starts on `http://localhost:8080`.

Swagger UI is available at `http://localhost:8080/swagger-ui.html`.

## API usage

### 1. Start a refund request

The graph pauses when it reaches the human-approval node.

```bash
curl -X POST http://localhost:8080/api/agent/runs \
  -H "Content-Type: application/json" \
  -d '{"requestId":"req-1","userMessage":"I want a refund for order ORD-1001, I was charged twice."}'
```

Example response (paused):

```json
{
  "executionId": "...",
  "status": "WAITING_FOR_APPROVAL",
  "pendingPrompt": "Approve refund of USD 49.99 for order ORD-1001 (customer: C-42)?"
}
```

### 2. Approve or reject

```bash
curl -X POST http://localhost:8080/api/agent/runs/{executionId}/approval \
  -H "Content-Type: application/json" \
  -d '{"approved":true, "reviewer":"alice", "note":"Verified duplicate charge"}'
```

Reject example:

```bash
curl -X POST http://localhost:8080/api/agent/runs/{executionId}/approval \
  -H "Content-Type: application/json" \
  -d '{"approved":false, "reviewer":"alice", "note":"Customer not eligible"}'
```

### 3. Check run status

```bash
curl http://localhost:8080/api/agent/runs/{executionId}
```

## Checkpoints

File checkpoints are written to `./data/checkpoints/{executionId}.json` (configurable via `agent.checkpoint.dir`).

Because state is checkpointed after each node, you can stop the app while a run is waiting for approval and resume later using the same `executionId`.

## Demo data

The in-memory `OrderService` contains:

| Order ID | Customer | Amount | Payment status | Expected behavior |
|---|---|---:|---|---|
| ORD-1001 | C-42 | 49.99 USD | PAID | Eligible for refund, pauses for approval |
| ORD-1002 | C-77 | 19.00 USD | REFUNDED | Not eligible, completes without approval |
| ORD-1003 | C-15 | 120.00 USD | PENDING | Not eligible, completes without approval |

## Extending the demo

### Add a real LLM classifier

The "classify request" step is behind the `RequestClassifier` interface. The default implementation is rule-based for offline use. To use a real model, add an LLM-backed `RequestClassifier` implementation (for example using Spring AI `ChatClient`) and wire it in as a Spring bean/profile.

### Other next steps

- Add parallel branches and sub-agents
- Persist checkpoints in a database (Postgres/Redis) instead of local files
- Add richer tracing (Micrometer / OpenTelemetry) around node execution
- Swap the local graph runtime for the official Spring AI Agent / `ModelGraphAgent` API when it is available

## How this maps to the ModelGraphAgent concept

| Announced capability | Where in this demo |
|---|---|
| Typed graph of nodes and edges | `graph/Graph.java`, `graph/Node.java`, `graph/GraphBuilder.java` |
| Model/classifier node | `RequestClassifier` + `RuleBasedRequestClassifier` + `ClassifyRequestNode` |
| Conditional routing | `GraphBuilder.route(...)` in `PaymentAgentConfiguration` |
| Tool node / Java function | `RetrieveOrderNode`, `VerifyPaymentNode`, `ExecuteRefundNode` |
| Human-in-the-loop approval | `HumanApprovalNode` returns `NodeResult.interrupt(...)`; controller resumes with decision |
| Checkpointing after graph nodes | `GraphExecutor` + `CheckpointStore` / `FileCheckpointStore` |
| Resume after crash | `POST /api/agent/runs/{id}/approval` reloads checkpoint and continues |
| Tracing / observability | `GraphObserver` / `LoggingGraphObserver` |
| Offline testing without an LLM | `PaymentSupportAgentTest` uses `RuleBasedRequestClassifier` |

## Documentation

- [Developer guide](docs/developer-guide.md)
- [Flow diagram](docs/flow-diagram.md)
- [ModelGraphAgent concept notes](docs/model-graph-agent-concept.md)

## License

This project is licensed under the MIT License. See [LICENSE](LICENSE).
