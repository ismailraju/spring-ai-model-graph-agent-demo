package com.example.agent.graph;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A typed, directed agent graph. Nodes do work; edges decide control flow.
 */
public final class Graph<S> {

    public static final String END = "__END__";

    private final String name;
    private final String entryNodeId;
    private final Map<String, Node<S>> nodes;
    private final Map<String, Edge<S>> edges;

    Graph(String name, String entryNodeId, Map<String, Node<S>> nodes, Map<String, Edge<S>> edges) {
        this.name = Objects.requireNonNull(name, "name");
        this.entryNodeId = Objects.requireNonNull(entryNodeId, "entryNodeId");
        this.nodes = Collections.unmodifiableMap(new LinkedHashMap<>(nodes));
        this.edges = Collections.unmodifiableMap(new LinkedHashMap<>(edges));
        if (!this.nodes.containsKey(entryNodeId)) {
            throw new IllegalArgumentException("Entry node '" + entryNodeId + "' is not registered");
        }
    }

    public static <S> GraphBuilder<S> builder(String name) {
        return new GraphBuilder<>(name);
    }

    public String name() {
        return name;
    }

    public String entryNodeId() {
        return entryNodeId;
    }

    public Map<String, Node<S>> nodes() {
        return nodes;
    }

    public Node<S> node(String id) {
        Node<S> node = nodes.get(id);
        if (node == null) {
            throw new IllegalArgumentException("Unknown node '" + id + "'");
        }
        return node;
    }

    public Optional<Edge<S>> edgeFrom(String nodeId) {
        return Optional.ofNullable(edges.get(nodeId));
    }
}
