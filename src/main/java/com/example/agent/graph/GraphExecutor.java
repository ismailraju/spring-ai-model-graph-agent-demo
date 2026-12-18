package com.example.agent.graph;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Executes a typed graph with checkpointing and human-in-the-loop resume support.
 *
 * <p>Execution model:
 * <ul>
 *   <li>Run nodes sequentially following edges / node-declared transitions.</li>
 *   <li>Persist a checkpoint after each node.</li>
 *   <li>If a node returns INTERRUPT, pause and persist a WAITING_FOR_APPROVAL checkpoint.</li>
 *   <li>On resume, re-invoke the interrupted node with a {@link HumanDecision} in context.</li>
 * </ul>
 */
public class GraphExecutor<S> {

    private final Graph<S> graph;
    private final CheckpointStore<S> checkpointStore;
    private final GraphObserver<S> observer;

    public GraphExecutor(Graph<S> graph, CheckpointStore<S> checkpointStore, GraphObserver<S> observer) {
        this.graph = Objects.requireNonNull(graph, "graph");
        this.checkpointStore = Objects.requireNonNull(checkpointStore, "checkpointStore");
        this.observer = observer == null ? new GraphObserver<>() { } : observer;
    }

    public GraphExecution<S> start(S initialState) {
        return start(UUID.randomUUID().toString(), initialState);
    }

    public GraphExecution<S> start(String executionId, S initialState) {
        Objects.requireNonNull(initialState, "initialState");
        Checkpoint<S> checkpoint = new Checkpoint<>(
                executionId,
                graph.name(),
                ExecutionStatus.RUNNING,
                graph.entryNodeId(),
                initialState,
                null,
                Map.of(),
                null,
                Instant.now()
        );
        checkpointStore.save(checkpoint);
        return runLoop(checkpoint, null);
    }

    public GraphExecution<S> resume(String executionId, HumanDecision decision) {
        Objects.requireNonNull(decision, "decision");
        Checkpoint<S> checkpoint = checkpointStore.load(executionId)
                .orElseThrow(() -> new IllegalArgumentException("No checkpoint found for execution '" + executionId + "'"));
        if (checkpoint.status() != ExecutionStatus.WAITING_FOR_APPROVAL) {
            throw new IllegalStateException("Execution '" + executionId + "' is not waiting for approval (status=" + checkpoint.status() + ")");
        }
        Checkpoint<S> running = new Checkpoint<>(
                checkpoint.executionId(),
                checkpoint.graphName(),
                ExecutionStatus.RUNNING,
                checkpoint.nextNodeId(),
                checkpoint.state(),
                null,
                Map.of(),
                checkpoint.lastNodeId(),
                Instant.now()
        );
        checkpointStore.save(running);
        return runLoop(running, decision);
    }

    public GraphExecution<S> get(String executionId) {
        Checkpoint<S> checkpoint = checkpointStore.load(executionId)
                .orElseThrow(() -> new IllegalArgumentException("No checkpoint found for execution '" + executionId + "'"));
        return toExecution(checkpoint);
    }

    private GraphExecution<S> runLoop(Checkpoint<S> checkpoint, HumanDecision decision) {
        String currentNodeId = checkpoint.nextNodeId();
        S state = checkpoint.state();
        HumanDecision pendingDecision = decision;

        while (currentNodeId != null && !Graph.END.equals(currentNodeId)) {
            Node<S> node = graph.node(currentNodeId);
            GraphContext context = new GraphContext(checkpoint.executionId(), currentNodeId, Map.of("graph", graph.name()), pendingDecision);
            observer.beforeNode(checkpoint.executionId(), currentNodeId, state);

            final NodeResult<S> result;
            try {
                result = node.apply(state, context);
            } catch (Exception e) {
                observer.onError(checkpoint.executionId(), currentNodeId, e);
                Checkpoint<S> failed = new Checkpoint<>(checkpoint.executionId(), graph.name(), ExecutionStatus.FAILED,
                        currentNodeId, state, null, Map.of(), currentNodeId, Instant.now());
                checkpointStore.save(failed);
                throw new GraphExecutionException("Node '" + currentNodeId + "' failed", e);
            }

            observer.afterNode(checkpoint.executionId(), currentNodeId, result);
            state = result.state();
            // Decision is only consumed by the node that was interrupted.
            pendingDecision = null;

            if (result.kind() == NodeResult.Kind.INTERRUPT) {
                observer.onInterrupt(checkpoint.executionId(), currentNodeId, result.interruptPrompt());
                Checkpoint<S> paused = new Checkpoint<>(
                        checkpoint.executionId(),
                        graph.name(),
                        ExecutionStatus.WAITING_FOR_APPROVAL,
                        currentNodeId, // resume at the same node
                        state,
                        result.interruptPrompt(),
                        result.interruptContext(),
                        currentNodeId,
                        Instant.now()
                );
                checkpointStore.save(paused);
                return toExecution(paused);
            }

            if (result.kind() == NodeResult.Kind.END) {
                Checkpoint<S> done = new Checkpoint<>(checkpoint.executionId(), graph.name(), ExecutionStatus.COMPLETED,
                        Graph.END, state, null, Map.of(), currentNodeId, Instant.now());
                checkpointStore.save(done);
                observer.onComplete(checkpoint.executionId(), state);
                return toExecution(done);
            }

            // CONTINUE: prefer explicit next node, otherwise resolve graph edge.
            String nextNodeId = result.nextNodeId();
            if (nextNodeId == null || nextNodeId.isBlank()) {
                final S currentState = state;
                nextNodeId = graph.edgeFrom(currentNodeId)
                        .map(edge -> edge.resolve(currentState))
                        .orElse(Graph.END);
            }
            observer.onRoute(checkpoint.executionId(), currentNodeId, nextNodeId, state);

            Checkpoint<S> step = new Checkpoint<>(checkpoint.executionId(), graph.name(), ExecutionStatus.RUNNING,
                    nextNodeId, state, null, Map.of(), currentNodeId, Instant.now());
            checkpointStore.save(step);
            checkpoint = step;
            currentNodeId = nextNodeId;
        }

        Checkpoint<S> done = new Checkpoint<>(checkpoint.executionId(), graph.name(), ExecutionStatus.COMPLETED,
                Graph.END, state, null, Map.of(), checkpoint.lastNodeId(), Instant.now());
        checkpointStore.save(done);
        observer.onComplete(checkpoint.executionId(), state);
        return toExecution(done);
    }

    private GraphExecution<S> toExecution(Checkpoint<S> checkpoint) {
        return new GraphExecution<>(
                checkpoint.executionId(),
                checkpoint.status(),
                checkpoint.state(),
                checkpoint.nextNodeId(),
                checkpoint.pendingPrompt(),
                checkpoint.pendingContext(),
                checkpoint.lastNodeId()
        );
    }
}
