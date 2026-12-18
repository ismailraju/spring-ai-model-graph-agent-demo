package com.example.agent.payments.agent;

import com.example.agent.graph.Checkpoint;
import com.example.agent.graph.CheckpointStore;
import com.example.agent.graph.ExecutionStatus;
import com.example.agent.graph.FileCheckpointStore;
import com.example.agent.graph.Graph;
import com.example.agent.graph.GraphExecution;
import com.example.agent.graph.GraphExecutor;
import com.example.agent.graph.HumanDecision;
import com.example.agent.graph.LoggingGraphObserver;
import com.example.agent.payments.agent.nodes.ClassifyRequestNode;
import com.example.agent.payments.agent.nodes.ExecuteRefundNode;
import com.example.agent.payments.agent.nodes.HumanApprovalNode;
import com.example.agent.payments.agent.nodes.RespondNode;
import com.example.agent.payments.agent.nodes.RetrieveOrderNode;
import com.example.agent.payments.agent.nodes.VerifyPaymentNode;
import com.example.agent.payments.service.OrderService;
import com.example.agent.payments.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentSupportAgentTest {

    @TempDir
    Path tempDir;

    @Test
    void refundFlow_pausesForApproval_thenResumesAndExecutesRefund() {
        GraphExecutor<RefundAgentState> executor = newExecutor(tempDir);

        GraphExecution<RefundAgentState> started = executor.start(
                "exec-refund-1",
                new RefundAgentState("req-1", "I want a refund for order ORD-1001, I was charged twice.")
        );

        // The graph must pause before executing the refund.
        assertEquals(ExecutionStatus.WAITING_FOR_APPROVAL, started.status());
        assertEquals(HumanApprovalNode.ID, started.currentNodeId());
        assertEquals(RequestIntent.REFUND_REQUEST, started.state().getIntent());
        assertEquals("ORD-1001", started.state().getOrderId());
        assertTrue(started.state().getRefundEligible());
        assertNotNull(started.pendingPrompt());
        assertTrue(started.pendingPrompt().contains("ORD-1001"));

        // Simulate app restart: build a fresh executor pointing at the same checkpoint store.
        GraphExecutor<RefundAgentState> resumedExecutor = newExecutor(tempDir);
        GraphExecution<RefundAgentState> resumed = resumedExecutor.resume(
                "exec-refund-1",
                new HumanDecision(true, "alice", "Verified duplicate charge")
        );

        assertEquals(ExecutionStatus.COMPLETED, resumed.status());
        assertEquals(Boolean.TRUE, resumed.state().getApproved());
        assertEquals("alice", resumed.state().getReviewer());
        assertNotNull(resumed.state().getRefundResult());
        assertEquals("ORD-1001", resumed.state().getRefundResult().orderId());
        assertTrue(resumed.state().getResponse().contains("was issued"));
    }

    @Test
    void refundFlow_rejectedByHuman_doesNotExecuteRefund() {
        GraphExecutor<RefundAgentState> executor = newExecutor(tempDir);

        GraphExecution<RefundAgentState> started = executor.start(
                "exec-refund-2",
                new RefundAgentState("req-2", "Refund order ORD-1001 please")
        );
        assertEquals(ExecutionStatus.WAITING_FOR_APPROVAL, started.status());

        GraphExecution<RefundAgentState> resumed = executor.resume(
                "exec-refund-2",
                new HumanDecision(false, "bob", "Not eligible")
        );

        assertEquals(ExecutionStatus.COMPLETED, resumed.status());
        assertEquals(Boolean.FALSE, resumed.state().getApproved());
        assertEquals(null, resumed.state().getRefundResult());
        assertTrue(resumed.state().getResponse().contains("rejected"));
    }

    @Test
    void orderStatusFlow_completesWithoutHumanApproval() {
        GraphExecutor<RefundAgentState> executor = newExecutor(tempDir);

        GraphExecution<RefundAgentState> execution = executor.start(
                "exec-status-1",
                new RefundAgentState("req-3", "What is the payment status for ORD-1003?")
        );

        assertEquals(ExecutionStatus.COMPLETED, execution.status());
        assertEquals(RequestIntent.ORDER_STATUS, execution.state().getIntent());
        assertEquals("ORD-1003", execution.state().getOrderId());
        assertNotNull(execution.state().getOrder());
        assertTrue(execution.state().getResponse().contains("PENDING"));
    }

    @Test
    void ineligibleRefund_isRejectedWithoutHumanApproval() {
        GraphExecutor<RefundAgentState> executor = newExecutor(tempDir);

        GraphExecution<RefundAgentState> execution = executor.start(
                "exec-ineligible-1",
                new RefundAgentState("req-4", "Please refund order ORD-1002")
        );

        assertEquals(ExecutionStatus.COMPLETED, execution.status());
        assertEquals(Boolean.FALSE, execution.state().getRefundEligible());
        assertEquals(null, execution.state().getRefundResult());
        assertTrue(execution.state().getResponse().contains("REFUNDED"));
    }

    @Test
    void checkpointIsWrittenAfterPause() {
        GraphExecutor<RefundAgentState> executor = newExecutor(tempDir);

        executor.start("exec-checkpoint-1", new RefundAgentState("req-5", "Refund ORD-1001"));

        CheckpointStore<RefundAgentState> store = new FileCheckpointStore<>(tempDir, RefundAgentState.class);
        Checkpoint<RefundAgentState> checkpoint = store.load("exec-checkpoint-1").orElseThrow();

        assertEquals(ExecutionStatus.WAITING_FOR_APPROVAL, checkpoint.status());
        assertEquals(HumanApprovalNode.ID, checkpoint.nextNodeId());
        assertEquals("ORD-1001", checkpoint.state().getOrderId());
        assertNotNull(checkpoint.pendingPrompt());
    }

    private GraphExecutor<RefundAgentState> newExecutor(Path checkpointDir) {
        // Offline/deterministic classifier: no LLM call.
        RequestClassifier classifier = new RuleBasedRequestClassifier();
        OrderService orderService = new OrderService();
        PaymentService paymentService = new PaymentService();

        ClassifyRequestNode classify = new ClassifyRequestNode(classifier);
        RetrieveOrderNode retrieve = new RetrieveOrderNode(orderService);
        VerifyPaymentNode verify = new VerifyPaymentNode(paymentService);
        HumanApprovalNode approval = new HumanApprovalNode();
        ExecuteRefundNode execute = new ExecuteRefundNode(paymentService);
        RespondNode respond = new RespondNode();

        Graph<RefundAgentState> graph = Graph.<RefundAgentState>builder("payment-support-agent")
                .addNode(ClassifyRequestNode.ID, classify)
                .addNode(RetrieveOrderNode.ID, retrieve)
                .addNode(VerifyPaymentNode.ID, verify)
                .addNode(HumanApprovalNode.ID, approval)
                .addNode(ExecuteRefundNode.ID, execute)
                .addNode(RespondNode.ID, respond)
                .entry(ClassifyRequestNode.ID)
                .route(ClassifyRequestNode.ID, state -> switch (state.getIntent()) {
                    case REFUND_REQUEST, ORDER_STATUS -> RetrieveOrderNode.ID;
                    case UNKNOWN -> RespondNode.ID;
                })
                .route(RetrieveOrderNode.ID, state -> switch (state.getIntent()) {
                    case REFUND_REQUEST -> VerifyPaymentNode.ID;
                    case ORDER_STATUS, UNKNOWN -> RespondNode.ID;
                })
                .edge(VerifyPaymentNode.ID, HumanApprovalNode.ID)
                .edge(ExecuteRefundNode.ID, RespondNode.ID)
                .end(RespondNode.ID)
                .build();

        CheckpointStore<RefundAgentState> store = new FileCheckpointStore<>(checkpointDir, RefundAgentState.class);
        return new GraphExecutor<>(graph, store, new LoggingGraphObserver<>());
    }
}
