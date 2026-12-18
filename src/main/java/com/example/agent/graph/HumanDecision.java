package com.example.agent.graph;

/**
 * Decision provided by a human when resuming an interrupted graph execution.
 */
public record HumanDecision(boolean approved, String reviewer, String note) {
}
