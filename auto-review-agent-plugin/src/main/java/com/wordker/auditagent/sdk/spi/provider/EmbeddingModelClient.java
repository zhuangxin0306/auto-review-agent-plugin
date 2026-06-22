package com.wordker.auditagent.sdk.spi.provider;

import java.util.List;

public interface EmbeddingModelClient {
    EmbeddingResult embed(EmbeddingRequest request);

    record EmbeddingRequest(String tenantId, String model, String text) {
    }

    record EmbeddingResult(String model, List<Double> vector) {
    }
}