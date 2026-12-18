package com.example.agent.graph;

import java.util.Objects;
import java.util.function.Function;

/**
 * A directed edge. If {@code router} is null, the edge is unconditional and goes to {@code to}.
 * If {@code router} is present, it computes the next node id from the current state.
 */
public final class Edge<S> {

    private final String from;
    private final String to;
    private final Function<S, String> router;

    private Edge(String from, String to, Function<S, String> router) {
        this.from = Objects.requireNonNull(from, "from");
        this.to = to;
        this.router = router;
    }

    public static <S> Edge<S> to(String from, String to) {
        return new Edge<>(from, Objects.requireNonNull(to, "to"), null);
    }

    public static <S> Edge<S> route(String from, Function<S, String> router) {
        return new Edge<>(from, null, Objects.requireNonNull(router, "router"));
    }

    public String from() {
        return from;
    }

    public String resolve(S state) {
        if (router != null) {
            String next = router.apply(state);
            return Objects.requireNonNull(next, "router returned null next node id");
        }
        return to;
    }

    public boolean isConditional() {
        return router != null;
    }
}
