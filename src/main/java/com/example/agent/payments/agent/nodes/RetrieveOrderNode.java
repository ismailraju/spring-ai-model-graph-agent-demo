package com.example.agent.payments.agent.nodes;

import com.example.agent.graph.GraphContext;
import com.example.agent.graph.Node;
import com.example.agent.graph.NodeResult;
import com.example.agent.payments.agent.RefundAgentState;
import com.example.agent.payments.domain.Order;
import com.example.agent.payments.service.OrderService;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class RetrieveOrderNode implements Node<RefundAgentState> {

    public static final String ID = "retrieve-order";

    private final OrderService orderService;

    public RetrieveOrderNode(OrderService orderService) {
        this.orderService = orderService;
    }

    @Override
    public NodeResult<RefundAgentState> apply(RefundAgentState state, GraphContext context) {
        if (state.getOrderId() == null || state.getOrderId().isBlank()) {
            state.setResponse("I couldn't find an order ID in your request. Please provide an order ID (for example: ORD-1001).");
            return NodeResult.continueTo(state, RespondNode.ID);
        }

        Optional<Order> order = orderService.findById(state.getOrderId());
        if (order.isEmpty()) {
            state.setResponse("I couldn't find order " + state.getOrderId() + ". Please check the order ID and try again.");
            return NodeResult.continueTo(state, RespondNode.ID);
        }

        state.setOrder(order.get());
        return NodeResult.continueWithEdge(state);
    }
}
