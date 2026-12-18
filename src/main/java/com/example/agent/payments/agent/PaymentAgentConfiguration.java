package com.example.agent.payments.agent;

import com.example.agent.graph.CheckpointStore;
import com.example.agent.graph.FileCheckpointStore;
import com.example.agent.graph.Graph;
import com.example.agent.graph.GraphExecutor;
import com.example.agent.graph.GraphObserver;
import com.example.agent.graph.LoggingGraphObserver;
import com.example.agent.payments.agent.nodes.ClassifyRequestNode;
import com.example.agent.payments.agent.nodes.ExecuteRefundNode;
import com.example.agent.payments.agent.nodes.HumanApprovalNode;
import com.example.agent.payments.agent.nodes.RespondNode;
import com.example.agent.payments.agent.nodes.RetrieveOrderNode;
import com.example.agent.payments.agent.nodes.VerifyPaymentNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;

@Configuration
public class PaymentAgentConfiguration {

    @Bean
    public Graph<RefundAgentState> paymentSupportGraph(
            ClassifyRequestNode classifyRequestNode,
            RetrieveOrderNode retrieveOrderNode,
            VerifyPaymentNode verifyPaymentNode,
            HumanApprovalNode humanApprovalNode,
            ExecuteRefundNode executeRefundNode,
            RespondNode respondNode) {

        return Graph.<RefundAgentState>builder("payment-support-agent")
                .addNode(ClassifyRequestNode.ID, classifyRequestNode)
                .addNode(RetrieveOrderNode.ID, retrieveOrderNode)
                .addNode(VerifyPaymentNode.ID, verifyPaymentNode)
                .addNode(HumanApprovalNode.ID, humanApprovalNode)
                .addNode(ExecuteRefundNode.ID, executeRefundNode)
                .addNode(RespondNode.ID, respondNode)
                .entry(ClassifyRequestNode.ID)
                // Conditional routing: model/classifier decides intent -> next node.
                .route(ClassifyRequestNode.ID, state -> switch (state.getIntent()) {
                    case REFUND_REQUEST, ORDER_STATUS -> RetrieveOrderNode.ID;
                    case UNKNOWN -> RespondNode.ID;
                })
                // After retrieving the order, route by intent.
                .route(RetrieveOrderNode.ID, state -> switch (state.getIntent()) {
                    case REFUND_REQUEST -> VerifyPaymentNode.ID;
                    case ORDER_STATUS -> RespondNode.ID;
                    case UNKNOWN -> RespondNode.ID;
                })
                // VerifyPaymentNode returns explicit next (human approval or respond) for clarity.
                .edge(VerifyPaymentNode.ID, HumanApprovalNode.ID)
                // HumanApprovalNode and ExecuteRefundNode return explicit next nodes.
                .edge(ExecuteRefundNode.ID, RespondNode.ID)
                .end(RespondNode.ID)
                .build();
    }

    @Bean
    public CheckpointStore<RefundAgentState> refundCheckpointStore(
            @Value("${agent.checkpoint.dir:./data/checkpoints}") String checkpointDir) {
        return new FileCheckpointStore<>(Path.of(checkpointDir), RefundAgentState.class);
    }

    @Bean
    public GraphObserver<RefundAgentState> refundGraphObserver() {
        return new LoggingGraphObserver<>();
    }

    @Bean
    public GraphExecutor<RefundAgentState> paymentSupportGraphExecutor(
            Graph<RefundAgentState> paymentSupportGraph,
            CheckpointStore<RefundAgentState> refundCheckpointStore,
            GraphObserver<RefundAgentState> refundGraphObserver) {
        return new GraphExecutor<>(paymentSupportGraph, refundCheckpointStore, refundGraphObserver);
    }
}
