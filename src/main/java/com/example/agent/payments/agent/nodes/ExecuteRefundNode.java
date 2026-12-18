package com.example.agent.payments.agent.nodes;

import com.example.agent.graph.GraphContext;
import com.example.agent.graph.Node;
import com.example.agent.graph.NodeResult;
import com.example.agent.payments.agent.RefundAgentState;
import com.example.agent.payments.domain.RefundResult;
import com.example.agent.payments.service.PaymentService;
import org.springframework.stereotype.Component;

@Component
public class ExecuteRefundNode implements Node<RefundAgentState> {

    public static final String ID = "execute-refund";

    private final PaymentService paymentService;

    public ExecuteRefundNode(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @Override
    public NodeResult<RefundAgentState> apply(RefundAgentState state, GraphContext context) {
        RefundResult result = paymentService.executeRefund(state.getOrder(), "Approved by " + state.getReviewer());
        state.setRefundResult(result);
        state.setResponse("Refund " + result.refundId() + " was issued for order " + result.orderId()
                + " (" + result.amount() + " " + state.getOrder().currency() + ").");
        return NodeResult.continueTo(state, RespondNode.ID);
    }
}
