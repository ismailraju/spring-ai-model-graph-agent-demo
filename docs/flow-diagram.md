# Flow Diagram & Concept (Mermaid)

This document explains the **concept** and **runtime flow** of the `spring-ai-model-graph-agent-demo` project.

## 1. Core concept

Instead of implementing an AI agent as a free-running LLM loop, this project models the agent as a **typed graph**:

- **State** (`RefundAgentState`) is an explicit Java object that flows through the graph.
- **Nodes** are typed units of work (`Node<RefundAgentState>`).
- **Edges** define control flow (unconditional or conditional routing).
- **The executor** runs nodes, checkpoints state after each node, and can pause/resume.
- **Human approval** is an interrupt: the graph pauses, waits for a decision, then resumes from the checkpoint.

This gives predictable control flow for business actions (like refunds).

## 2. High-level architecture

```mermaid
flowchart LR
    U[User / API Client] --> C[AgentController]
    C --> E[GraphExecutor]
    E --> G[Graph&lt;RefundAgentState&gt;]
    E --> S[(CheckpointStore<br/>FileCheckpointStore)]
    G --> N1[ClassifyRequestNode]
    G --> N2[RetrieveOrderNode]
    G --> N3[VerifyPaymentNode]
    G --> N4[HumanApprovalNode]
    G --> N5[ExecuteRefundNode]
    G --> N6[RespondNode]

    N1 --> CL[RequestClassifier<br/>RuleBased / LLM]
    N2 --> OS[OrderService]
    N3 --> PS[PaymentService]
    N5 --> PS

    E --> O[GraphObserver<br/>LoggingGraphObserver]
```

## 3. Payment-support agent graph (main flow)

```mermaid
flowchart TD
    A([Start]) --> B[ClassifyRequestNode<br/>Model/classifier node]
    B -->|REFUND_REQUEST or ORDER_STATUS| C[RetrieveOrderNode<br/>Tool: OrderService]
    B -->|UNKNOWN| H[RespondNode]

    C -->|ORDER_STATUS| H
    C -->|REFUND_REQUEST| D[VerifyPaymentNode<br/>Tool: PaymentService]

    D -->|Eligible: PAID| E[HumanApprovalNode<br/>Interrupt for approval]
    D -->|Not eligible| H

    E -->|Approved| F[ExecuteRefundNode<br/>Tool: PaymentService]
    E -->|Rejected| H

    F --> H
    H --> Z([End / COMPLETED])
```

## 4. Node responsibilities

```mermaid
flowchart LR
    subgraph Graph[Typed Graph: Graph&lt;RefundAgentState&gt;]
        direction TB
        classify[Classify Request\n- reads userMessage\n- sets intent, orderId]
        retrieve[Retrieve Order\n- loads Order by orderId\n- sets order]
        verify[Verify Payment\n- checks refund eligibility\n- sets refundEligible]
        approve[Human Approval\n- pauses for decision\n- resumes on approval/reject]
        refund[Execute Refund\n- calls PaymentService\n- sets refundResult]
        respond[Respond\n- sets final response]
    end

    classify --> retrieve --> verify --> approve --> refund --> respond
```

## 5. Execution sequence (happy path: refund approved)

```mermaid
sequenceDiagram
    autonumber
    participant User as User/Client
    participant API as AgentController
    participant Exec as GraphExecutor
    participant Store as CheckpointStore
    participant Graph as Graph Nodes
    participant Human as Reviewer

    User->>API: POST /api/agent/runs (requestId, userMessage)
    API->>Exec: start(initialState)
    Exec->>Store: save checkpoint (RUNNING, next=classify-request)

    Exec->>Graph: ClassifyRequestNode.apply()
    Graph-->>Exec: continueWithEdge (intent=REFUND_REQUEST, orderId=ORD-1001)
    Exec->>Store: save checkpoint (after classify)

    Exec->>Graph: RetrieveOrderNode.apply()
    Graph-->>Exec: continueWithEdge (order loaded)
    Exec->>Store: save checkpoint (after retrieve)

    Exec->>Graph: VerifyPaymentNode.apply()
    Graph-->>Exec: continueWithEdge (eligible=true)
    Exec->>Store: save checkpoint (after verify)

    Exec->>Graph: HumanApprovalNode.apply() (no decision)
    Graph-->>Exec: INTERRUPT (prompt + context)
    Exec->>Store: save checkpoint (WAITING_FOR_APPROVAL, next=human-approval)
    Exec-->>API: execution WAITING_FOR_APPROVAL
    API-->>User: 201 + pendingPrompt/context

    Note over User,Store: Process can crash/restart here. Checkpoint is already saved.

    Human->>API: POST /api/agent/runs/{id}/approval (approved=true)
    API->>Exec: resume(executionId, HumanDecision)
    Exec->>Store: load checkpoint
    Exec->>Graph: HumanApprovalNode.apply() (with decision)
    Graph-->>Exec: continueTo(execute-refund)
    Exec->>Store: save checkpoint

    Exec->>Graph: ExecuteRefundNode.apply()
    Graph-->>Exec: continueTo(respond)
    Exec->>Store: save checkpoint

    Exec->>Graph: RespondNode.apply()
    Graph-->>Exec: END
    Exec->>Store: save checkpoint (COMPLETED)
    Exec-->>API: execution COMPLETED
    API-->>Human: final response (refund issued)
```

## 6. Interrupt / resume concept

```mermaid
stateDiagram-v2
    [*] --> RUNNING: start(executionId, state)
    RUNNING --> RUNNING: node returns CONTINUE\n(save checkpoint)
    RUNNING --> WAITING_FOR_APPROVAL: node returns INTERRUPT\n(save checkpoint + prompt)
    WAITING_FOR_APPROVAL --> RUNNING: resume(executionId, HumanDecision)\n(load checkpoint, re-run same node)
    RUNNING --> COMPLETED: node returns END\n(save checkpoint)
    RUNNING --> FAILED: node throws error\n(save failed checkpoint)
    COMPLETED --> [*]
    FAILED --> [*]
```

## 7. Checkpoint concept

Each checkpoint stores enough information to continue safely:

```mermaid
flowchart TB
    CP[Checkpoint]
    CP --> ID[executionId]
    CP --> GN[graphName]
    CP --> ST[status\nRUNNING / WAITING_FOR_APPROVAL / COMPLETED / FAILED]
    CP --> NN[nextNodeId\nnode to run next / same node on interrupt]
    CP --> LS[lastNodeId]
    CP --> STATE[Typed state\nRefundAgentState]
    CP --> PP[pendingPrompt + pendingContext]
    CP --> TS[updatedAt]
```

Example (paused for approval):

```json
{
  "executionId": "exec-refund-1",
  "graphName": "payment-support-agent",
  "status": "WAITING_FOR_APPROVAL",
  "nextNodeId": "human-approval",
  "lastNodeId": "human-approval",
  "state": {
    "requestId": "req-1",
    "userMessage": "Refund order ORD-1001...",
    "intent": "REFUND_REQUEST",
    "orderId": "ORD-1001",
    "refundEligible": true
  },
  "pendingPrompt": "Approve refund of USD 49.99 for order ORD-1001 (customer: C-42)?"
}
```

## 8. Why graph-based (vs free-running loop)

```mermaid
flowchart LR
    subgraph Loop[Free-running LLM loop]
        L1[LLM decides next step] --> L2[Tool call]
        L2 --> L1
        L1 --> L3[Maybe refund?]
    end

    subgraph GraphApproach[Typed graph agent]
        G1[Classify] --> G2[Retrieve]
        G2 --> G3[Verify]
        G3 --> G4[Human Approval]
        G4 --> G5[Execute Refund]
        G5 --> G6[Respond]
    end
```

Graph-based advantages shown by this demo:

- **Control:** refund execution is reachable only through explicit nodes/edges.
- **Safety:** human approval is a hard interrupt before `ExecuteRefundNode`.
- **Resumability:** checkpoint after each node enables crash recovery.
- **Testability:** rule-based classifier allows offline JUnit tests (no LLM).
- **Observability:** node lifecycle events are emitted to `GraphObserver`.
