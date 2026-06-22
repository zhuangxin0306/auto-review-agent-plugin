package com.wordker.auditagent.sdk.engine.runtime;

import com.wordker.auditagent.sdk.spi.engine.AgentFailurePolicy;
import java.util.HashMap;
import java.util.Map;

public class ReviewEngineOptions {
    private boolean conditionalRoutingEnabled = true;
    private boolean parallelExecutionEnabled = true;
    private boolean votingEnabled = true;
    private boolean reflectionEnabled = true;
    private boolean schemaValidationEnabled = true;
    private boolean longContentProcessingEnabled = true;
    private int parallelism = Math.max(2, Runtime.getRuntime().availableProcessors());
    private double minimumConfidenceForAutoDecision = 0.35d;
    private int longContentMaxPromptChars = 12000;
    private int longContentChunkSizeChars = 4000;
    private int longContentChunkOverlapChars = 300;
    private int longContentMaxPromptChunks = 8;
    private int longContentMaxSummaryChars = 3000;
    private int longContentMaxRetrievalQueryChars = 6000;
    private final Map<String, AgentFailurePolicy> failurePolicies = new HashMap<>();

    public boolean isConditionalRoutingEnabled() {
        return conditionalRoutingEnabled;
    }

    public ReviewEngineOptions conditionalRoutingEnabled(boolean conditionalRoutingEnabled) {
        this.conditionalRoutingEnabled = conditionalRoutingEnabled;
        return this;
    }

    public boolean isParallelExecutionEnabled() {
        return parallelExecutionEnabled;
    }

    public ReviewEngineOptions parallelExecutionEnabled(boolean parallelExecutionEnabled) {
        this.parallelExecutionEnabled = parallelExecutionEnabled;
        return this;
    }

    public boolean isVotingEnabled() {
        return votingEnabled;
    }

    public ReviewEngineOptions votingEnabled(boolean votingEnabled) {
        this.votingEnabled = votingEnabled;
        return this;
    }

    public boolean isReflectionEnabled() {
        return reflectionEnabled;
    }

    public ReviewEngineOptions reflectionEnabled(boolean reflectionEnabled) {
        this.reflectionEnabled = reflectionEnabled;
        return this;
    }

    public boolean isSchemaValidationEnabled() {
        return schemaValidationEnabled;
    }

    public ReviewEngineOptions schemaValidationEnabled(boolean schemaValidationEnabled) {
        this.schemaValidationEnabled = schemaValidationEnabled;
        return this;
    }

    public boolean isLongContentProcessingEnabled() {
        return longContentProcessingEnabled;
    }

    public ReviewEngineOptions longContentProcessingEnabled(boolean longContentProcessingEnabled) {
        this.longContentProcessingEnabled = longContentProcessingEnabled;
        return this;
    }

    public int parallelism() {
        return parallelism;
    }

    public ReviewEngineOptions parallelism(int parallelism) {
        this.parallelism = Math.max(1, parallelism);
        return this;
    }

    public double minimumConfidenceForAutoDecision() {
        return minimumConfidenceForAutoDecision;
    }

    public ReviewEngineOptions minimumConfidenceForAutoDecision(double minimumConfidenceForAutoDecision) {
        this.minimumConfidenceForAutoDecision = minimumConfidenceForAutoDecision;
        return this;
    }

    public int longContentMaxPromptChars() {
        return longContentMaxPromptChars;
    }

    public ReviewEngineOptions longContentMaxPromptChars(int longContentMaxPromptChars) {
        this.longContentMaxPromptChars = Math.max(1000, longContentMaxPromptChars);
        return this;
    }

    public int longContentChunkSizeChars() {
        return longContentChunkSizeChars;
    }

    public ReviewEngineOptions longContentChunkSizeChars(int longContentChunkSizeChars) {
        this.longContentChunkSizeChars = Math.max(500, longContentChunkSizeChars);
        return this;
    }

    public int longContentChunkOverlapChars() {
        return longContentChunkOverlapChars;
    }

    public ReviewEngineOptions longContentChunkOverlapChars(int longContentChunkOverlapChars) {
        this.longContentChunkOverlapChars = Math.max(0, longContentChunkOverlapChars);
        return this;
    }

    public int longContentMaxPromptChunks() {
        return longContentMaxPromptChunks;
    }

    public ReviewEngineOptions longContentMaxPromptChunks(int longContentMaxPromptChunks) {
        this.longContentMaxPromptChunks = Math.max(1, longContentMaxPromptChunks);
        return this;
    }

    public int longContentMaxSummaryChars() {
        return longContentMaxSummaryChars;
    }

    public ReviewEngineOptions longContentMaxSummaryChars(int longContentMaxSummaryChars) {
        this.longContentMaxSummaryChars = Math.max(500, longContentMaxSummaryChars);
        return this;
    }

    public int longContentMaxRetrievalQueryChars() {
        return longContentMaxRetrievalQueryChars;
    }

    public ReviewEngineOptions longContentMaxRetrievalQueryChars(int longContentMaxRetrievalQueryChars) {
        this.longContentMaxRetrievalQueryChars = Math.max(500, longContentMaxRetrievalQueryChars);
        return this;
    }

    public Map<String, AgentFailurePolicy> failurePolicies() {
        return failurePolicies;
    }

    public ReviewEngineOptions failurePolicy(String agentName, AgentFailurePolicy policy) {
        if (agentName != null && !agentName.isBlank() && policy != null) {
            failurePolicies.put(agentName, policy);
        }
        return this;
    }
}
