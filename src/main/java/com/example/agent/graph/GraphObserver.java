package com.example.agent.graph;

public interface GraphObserver<S> {

    default void beforeNode(String executionId, String nodeId, S state) {
    }

    default void afterNode(String executionId, String nodeId, NodeResult<S> result) {
    }

    default void onRoute(String executionId, String fromNodeId, String toNodeId, S state) {
    }

    default void onInterrupt(String executionId, String nodeId, String prompt) {
    }

    default void onComplete(String executionId, S state) {
    }

    default void onError(String executionId, String nodeId, Exception error) {
    }
}
