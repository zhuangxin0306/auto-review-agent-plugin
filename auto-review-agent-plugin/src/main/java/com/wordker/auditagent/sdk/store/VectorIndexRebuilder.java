package com.wordker.auditagent.sdk.store;

import com.wordker.auditagent.sdk.model.rag.DocumentChunk;
import com.wordker.auditagent.sdk.model.rag.VectorRecord;
import com.wordker.auditagent.sdk.spi.provider.EmbeddingModelClient;
import com.wordker.auditagent.sdk.spi.store.VectorStore;
import java.util.List;

public class VectorIndexRebuilder {
    private final VectorStore vectorStore;
    private final EmbeddingModelClient embeddingModelClient;
    private final String embeddingModel;

    public VectorIndexRebuilder(VectorStore vectorStore,
                                EmbeddingModelClient embeddingModelClient,
                                String embeddingModel) {
        this.vectorStore = vectorStore;
        this.embeddingModelClient = embeddingModelClient;
        this.embeddingModel = embeddingModel;
    }

    public int rebuild(Iterable<DocumentChunk> documents) {
        if (vectorStore == null || embeddingModelClient == null || documents == null) {
            return 0;
        }
        int count = 0;
        for (DocumentChunk document : documents) {
            if (document == null || document.id() == null || document.id().isBlank()) {
                continue;
            }
            List<Double> vector = embeddingModelClient.embed(new EmbeddingModelClient.EmbeddingRequest(
                    document.tenantId(), embeddingModel, document.searchableText())).vector();
            vectorStore.upsert(new VectorRecord(
                    document.tenantId(),
                    document.id(),
                    document.sourceType(),
                    document.sourceId(),
                    document.title(),
                    document.content(),
                    embeddingModel,
                    vector,
                    document.metadata()));
            count++;
        }
        return count;
    }
}
