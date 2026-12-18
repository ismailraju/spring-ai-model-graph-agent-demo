package com.example.agent.payments.agent;

/**
 * Port for the "model node" that understands and classifies a request.
 * Implementations can call an LLM or use deterministic rules (for offline tests).
 */
public interface RequestClassifier {

    ClassificationResult classify(String userMessage);
}
