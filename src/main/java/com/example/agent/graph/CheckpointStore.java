package com.example.agent.graph;

import java.util.Optional;

public interface CheckpointStore<S> {

    void save(Checkpoint<S> checkpoint);

    Optional<Checkpoint<S>> load(String executionId);
}
