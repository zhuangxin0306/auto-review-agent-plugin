package com.wordker.auditagent.sdk.spi.store;

import com.wordker.auditagent.sdk.model.audit.AuditRequest;
import com.wordker.auditagent.sdk.model.audit.AuditResult;

public interface TraceStore {
    default String start(AuditRequest request) {
        return null;
    }

    default void toolCall(String runId, String toolName, String status, String inputSummary,
                          String outputSummary, String errorMessage, long latencyMs) {
    }

    default void finish(String runId, AuditResult result) {
    }

    default void fail(String runId, Throwable error) {
    }
}