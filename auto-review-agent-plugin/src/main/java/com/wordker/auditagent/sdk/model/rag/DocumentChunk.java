package com.wordker.auditagent.sdk.model.rag;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public record DocumentChunk(
        String tenantId,
        String id,
        String sourceType,
        String sourceId,
        String title,
        String content,
        String category,
        List<String> tags,
        Map<String, Object> metadata
) {
    public DocumentChunk {
        tags = tags != null ? List.copyOf(tags) : List.of();
        metadata = metadata != null ? Map.copyOf(metadata) : Map.of();
    }

    public String searchableText() {
        return String.join(" ",
                Objects.toString(title, ""),
                Objects.toString(category, ""),
                String.join(" ", tags),
                Objects.toString(content, ""));
    }

    public String metadataValue(String key) {
        Object value = metadata.get(key);
        return value != null ? String.valueOf(value) : "";
    }
}
