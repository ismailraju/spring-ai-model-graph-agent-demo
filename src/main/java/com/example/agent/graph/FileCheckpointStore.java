package com.example.agent.graph;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Simple file-based checkpoint store. Persists one JSON file per execution.
 * This makes crash/resume easy to demo locally.
 */
public class FileCheckpointStore<S> implements CheckpointStore<S> {

    private final Path directory;
    private final ObjectMapper objectMapper;
    private final JavaType checkpointType;

    public FileCheckpointStore(Path directory, Class<S> stateType) {
        this(directory, stateType, defaultMapper());
    }

    public FileCheckpointStore(Path directory, Class<S> stateType, ObjectMapper objectMapper) {
        this.directory = directory;
        this.objectMapper = objectMapper;
        this.checkpointType = objectMapper.getTypeFactory().constructParametricType(Checkpoint.class, stateType);
    }

    private static ObjectMapper defaultMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        return mapper;
    }

    @Override
    public synchronized void save(Checkpoint<S> checkpoint) {
        try {
            Files.createDirectories(directory);
            Path file = fileFor(checkpoint.executionId());
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(file.toFile(), checkpoint);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to save checkpoint " + checkpoint.executionId(), e);
        }
    }

    @Override
    public synchronized Optional<Checkpoint<S>> load(String executionId) {
        Path file = fileFor(executionId);
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        try {
            Checkpoint<S> checkpoint = objectMapper.readValue(file.toFile(), checkpointType);
            return Optional.of(checkpoint);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load checkpoint " + executionId, e);
        }
    }

    private Path fileFor(String executionId) {
        String safe = executionId.replaceAll("[^a-zA-Z0-9._-]", "_");
        return directory.resolve(safe + ".json");
    }
}
