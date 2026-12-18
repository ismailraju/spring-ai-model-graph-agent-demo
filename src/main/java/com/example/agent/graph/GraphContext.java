package com.example.agent.graph;

import java.util.Map;
import java.util.Optional;

/**
 * Execution context passed to nodes. Carries execution metadata and the human decision
 * when resuming from an approval interrupt.
 */
public final class GraphContext {

    private final String executionId;
    private final String currentNodeId;
    private final Map<String, Object> metadata;
    private final HumanDecision humanDecision;

    public GraphContext(String executionId, String currentNodeId, Map<String, Object> metadata, HumanDecision humanDecision) {
        this.executionId = executionId;
        this.currentNodeId = currentNodeId;
        this.metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
        this.humanDecision = humanDecision;
    }

    public String executionId() {
        return executionId;
    }

    public String currentNodeId() {
        return currentNodeId;
    }

    public Map<String, Object> metadata() {
        return metadata;
    }

    public Optional<HumanDecision> humanDecision() {
        return Optional.ofNullable(humanDecision);
    }

    public GraphContext withNode(String nodeId) {
        return new GraphContext(executionId, nodeId, metadata, humanDecision);
    }

    public GraphContext withoutDecision() {
        return new GraphContext(executionId, currentNodeId, metadata, null);
    }
}
