package com.example.agent.graph;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LoggingGraphObserver<S> implements GraphObserver<S> {

    private static final Logger log = LoggerFactory.getLogger(LoggingGraphObserver.class);

    @Override
    public void beforeNode(String executionId, String nodeId, S state) {
        log.info("execution={} node={} event=before", executionId, nodeId);
    }

    @Override
    public void afterNode(String executionId, String nodeId, NodeResult<S> result) {
        log.info("execution={} node={} event=after result={}", executionId, nodeId, result.kind());
    }

    @Override
    public void onRoute(String executionId, String fromNodeId, String toNodeId, S state) {
        log.info("execution={} event=route from={} to={}", executionId, fromNodeId, toNodeId);
    }

    @Override
    public void onInterrupt(String executionId, String nodeId, String prompt) {
        log.info("execution={} node={} event=interrupt prompt=\"{}\"", executionId, nodeId, prompt);
    }

    @Override
    public void onComplete(String executionId, S state) {
        log.info("execution={} event=complete", executionId);
    }

    @Override
    public void onError(String executionId, String nodeId, Exception error) {
        log.error("execution={} node={} event=error message={}", executionId, nodeId, error.getMessage(), error);
    }
}
