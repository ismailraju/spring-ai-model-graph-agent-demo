package com.example.agent.graph;

import java.util.Map;
import java.util.Objects;

/**
 * Result returned by a node.
 *
 * @param <S> typed agent state
 */
public final class NodeResult<S> {

    public enum Kind {
        CONTINUE,
        END,
        INTERRUPT
    }

    private final Kind kind;
    private final S state;
    private final String nextNodeId;
    private final String interruptPrompt;
    private final Map<String, Object> interruptContext;

    private NodeResult(Kind kind, S state, String nextNodeId, String interruptPrompt, Map<String, Object> interruptContext) {
        this.kind = kind;
        this.state = state;
        this.nextNodeId = nextNodeId;
        this.interruptPrompt = interruptPrompt;
        this.interruptContext = interruptContext;
    }

    public static <S> NodeResult<S> continueTo(S state, String nextNodeId) {
        return new NodeResult<>(Kind.CONTINUE, Objects.requireNonNull(state, "state"), Objects.requireNonNull(nextNodeId, "nextNodeId"), null, Map.of());
    }

    /**
     * Continue execution and let the graph edge decide the next node.
     */
    public static <S> NodeResult<S> continueWithEdge(S state) {
        return new NodeResult<>(Kind.CONTINUE, Objects.requireNonNull(state, "state"), null, null, Map.of());
    }

    public static <S> NodeResult<S> end(S state) {
        return new NodeResult<>(Kind.END, Objects.requireNonNull(state, "state"), null, null, Map.of());
    }

    public static <S> NodeResult<S> interrupt(S state, String prompt, Map<String, Object> context) {
        return new NodeResult<>(Kind.INTERRUPT, Objects.requireNonNull(state, "state"), null,
                Objects.requireNonNull(prompt, "prompt"), context == null ? Map.of() : Map.copyOf(context));
    }

    public Kind kind() {
        return kind;
    }

    public S state() {
        return state;
    }

    public String nextNodeId() {
        return nextNodeId;
    }

    public String interruptPrompt() {
        return interruptPrompt;
    }

    public Map<String, Object> interruptContext() {
        return interruptContext;
    }
}
