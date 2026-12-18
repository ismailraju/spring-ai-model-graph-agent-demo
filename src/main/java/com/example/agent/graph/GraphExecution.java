package com.example.agent.graph;

import java.util.Map;

public record GraphExecution<S>(
        String executionId,
        ExecutionStatus status,
        S state,
        String currentNodeId,
        String pendingPrompt,
        Map<String, Object> pendingContext,
        String lastNodeId
) {
    public boolean isWaitingForApproval() {
        return status == ExecutionStatus.WAITING_FOR_APPROVAL;
    }

    public boolean isCompleted() {
        return status == ExecutionStatus.COMPLETED;
    }
}
