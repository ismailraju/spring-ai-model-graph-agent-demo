package com.example.agent.graph;

import java.time.Instant;
import java.util.Map;

/**
 * Persisted execution checkpoint. Saved after each node so execution can be resumed.
 */
public record Checkpoint<S>(
        String executionId,
        String graphName,
        ExecutionStatus status,
        String nextNodeId,
        S state,
        String pendingPrompt,
        Map<String, Object> pendingContext,
        String lastNodeId,
        Instant updatedAt
) {
    public Checkpoint<S> withStatus(ExecutionStatus newStatus, String newNextNodeId, S newState, String newLastNodeId) {
        return new Checkpoint<>(executionId, graphName, newStatus, newNextNodeId, newState, pendingPrompt, pendingContext, newLastNodeId, Instant.now());
    }
}
