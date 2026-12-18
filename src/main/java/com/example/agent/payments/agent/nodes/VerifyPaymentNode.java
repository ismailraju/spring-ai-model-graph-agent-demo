package com.example.agent.payments.agent.nodes;

import com.example.agent.graph.GraphContext;
import com.example.agent.graph.Node;
import com.example.agent.graph.NodeResult;
import com.example.agent.payments.agent.RefundAgentState;
import com.example.agent.payments.domain.Order;
import com.example.agent.payments.service.PaymentService;
import org.springframework.stereotype.Component;

@Component
public class VerifyPaymentNode implements Node<RefundAgentState> {

    public static final String ID = "verify-payment";

    private final PaymentService paymentService;

    public VerifyPaymentNode(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @Override
    public NodeResult<RefundAgentState> apply(RefundAgentState state, GraphContext context) {
        Order order = state.getOrder();
        if (order == null) {
            state.setResponse("No order was loaded, so payment status could not be verified.");
            return NodeResult.continueTo(state, RespondNode.ID);
        }

        boolean eligible = paymentService.isRefundEligible(order);
        state.setRefundEligible(eligible);
        if (eligible) {
            state.setEligibilityReason("Order is PAID and eligible for refund.");
            return NodeResult.continueWithEdge(state);
        }

        state.setEligibilityReason("Order is not eligible for refund. Current payment status: " + order.paymentStatus() + ".");
        state.setResponse("Refund cannot be processed for order " + order.orderId()
                + " because its payment status is " + order.paymentStatus() + ".");
        return NodeResult.continueTo(state, RespondNode.ID);
    }
}
