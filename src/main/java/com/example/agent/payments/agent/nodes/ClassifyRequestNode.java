package com.example.agent.payments.agent.nodes;

import com.example.agent.graph.GraphContext;
import com.example.agent.graph.Node;
import com.example.agent.graph.NodeResult;
import com.example.agent.payments.agent.ClassificationResult;
import com.example.agent.payments.agent.RefundAgentState;
import com.example.agent.payments.agent.RequestClassifier;
import org.springframework.stereotype.Component;

@Component
public class ClassifyRequestNode implements Node<RefundAgentState> {

    public static final String ID = "classify-request";

    private final RequestClassifier classifier;

    public ClassifyRequestNode(RequestClassifier classifier) {
        this.classifier = classifier;
    }

    @Override
    public NodeResult<RefundAgentState> apply(RefundAgentState state, GraphContext context) {
        ClassificationResult result = classifier.classify(state.getUserMessage());
        state.setIntent(result.intent());
        state.setOrderId(result.orderId());
        // Routing is handled by the graph edge from this node.
        return NodeResult.continueWithEdge(state);
    }
}
