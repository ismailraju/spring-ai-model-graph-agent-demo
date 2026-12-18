package com.example.agent.graph;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Fluent builder for a typed agent graph.
 */
public final class GraphBuilder<S> {

    private final String name;
    private final Map<String, Node<S>> nodes = new LinkedHashMap<>();
    private final Map<String, Edge<S>> edges = new LinkedHashMap<>();
    private String entryNodeId;

    GraphBuilder(String name) {
        this.name = Objects.requireNonNull(name, "name");
    }

    public GraphBuilder<S> addNode(String id, Node<S> node) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(node, "node");
        if (nodes.containsKey(id)) {
            throw new IllegalArgumentException("Duplicate node id '" + id + "'");
        }
        nodes.put(id, node);
        return this;
    }

    public GraphBuilder<S> entry(String nodeId) {
        this.entryNodeId = Objects.requireNonNull(nodeId, "nodeId");
        return this;
    }

    public GraphBuilder<S> edge(String from, String to) {
        edges.put(from, Edge.to(from, to));
        return this;
    }

    public GraphBuilder<S> route(String from, Function<S, String> router) {
        edges.put(from, Edge.route(from, router));
        return this;
    }

    public GraphBuilder<S> end(String from) {
        return edge(from, Graph.END);
    }

    public Graph<S> build() {
        if (entryNodeId == null) {
            throw new IllegalStateException("Graph entry node is required");
        }
        // Basic validation: edge endpoints must exist (or END).
        for (Edge<S> edge : edges.values()) {
            if (!nodes.containsKey(edge.from())) {
                throw new IllegalStateException("Edge references unknown source node '" + edge.from() + "'");
            }
            if (!edge.isConditional()) {
                String to = edge.resolve(null);
                if (!Graph.END.equals(to) && !nodes.containsKey(to)) {
                    throw new IllegalStateException("Edge references unknown target node '" + to + "'");
                }
            }
        }
        return new Graph<>(name, entryNodeId, nodes, edges);
    }
}
