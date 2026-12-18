package com.example.agent.graph;

/**
 * A typed node in an agent graph. Nodes receive the current state and return a result
 * that tells the executor what to do next (continue, end, or interrupt for human input).
 */
@FunctionalInterface
public interface Node<S> {

    NodeResult<S> apply(S state, GraphContext context) throws Exception;

    /**
     * Human-readable name for observability. Defaults to the implementation class name.
     */
    default String name() {
        return getClass().getSimpleName();
    }
}
