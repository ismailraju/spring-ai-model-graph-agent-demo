package com.example.agent.payments.agent.nodes;

import com.example.agent.graph.GraphContext;
import com.example.agent.graph.HumanDecision;
import com.example.agent.graph.Node;
import com.example.agent.graph.NodeResult;
import com.example.agent.payments.agent.RefundAgentState;
import com.example.agent.payments.domain.Order;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class HumanApprovalNode implements Node<RefundAgentState> {

    public static final String ID = "human-approval";

    @Override
    public NodeResult<RefundAgentState> apply(RefundAgentState state, GraphContext context) {
        // When resuming, the executor passes the human decision back into the same node.
        if (context.humanDecision().isPresent()) {
            HumanDecision decision = context.humanDecision().get();
            state.setApproved(decision.approved());
            state.setReviewer(decision.reviewer());
            state.setApprovalNote(decision.note());

            if (decision.approved()) {
                return NodeResult.continueTo(state, ExecuteRefundNode.ID);
            }

            state.setResponse("Refund for order " + safeOrderId(state)
                    + " was rejected by " + decision.reviewer()
                    + (decision.note() == null || decision.note().isBlank() ? "." : ": " + decision.note()));
            return NodeResult.continueTo(state, RespondNode.ID);
        }

        Order order = state.getOrder();
        String prompt = "Approve refund of " + order.currency() + " " + order.amount()
                + " for order " + order.orderId() + " (customer: " + order.customerId() + ")?";

        Map<String, Object> approvalContext = new LinkedHashMap<>();
        approvalContext.put("orderId", order.orderId());
        approvalContext.put("customerId", order.customerId());
        approvalContext.put("amount", order.amount());
        approvalContext.put("currency", order.currency());
        approvalContext.put("reason", "Customer requested refund");

        // Interrupt execution: the executor checkpoints state and waits for a human decision.
        return NodeResult.interrupt(state, prompt, approvalContext);
    }

    private String safeOrderId(RefundAgentState state) {
        return state.getOrder() != null ? state.getOrder().orderId() : state.getOrderId();
    }
}
