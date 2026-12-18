package com.example.agent.payments.agent.nodes;

import com.example.agent.graph.GraphContext;
import com.example.agent.graph.Node;
import com.example.agent.graph.NodeResult;
import com.example.agent.payments.agent.RequestIntent;
import com.example.agent.payments.agent.RefundAgentState;
import org.springframework.stereotype.Component;

@Component
public class RespondNode implements Node<RefundAgentState> {

    public static final String ID = "respond";

    @Override
    public NodeResult<RefundAgentState> apply(RefundAgentState state, GraphContext context) {
        if (state.getResponse() == null || state.getResponse().isBlank()) {
            state.setResponse(defaultResponse(state));
        }
        return NodeResult.end(state);
    }

    private String defaultResponse(RefundAgentState state) {
        if (state.getIntent() == RequestIntent.ORDER_STATUS && state.getOrder() != null) {
            return "Order " + state.getOrder().orderId() + " payment status is " + state.getOrder().paymentStatus() + ".";
        }
        if (state.getIntent() == RequestIntent.UNKNOWN) {
            return "I can help with refund requests or order/payment status. Please include an order ID (for example: ORD-1001).";
        }
        return "Request processed.";
    }
}
