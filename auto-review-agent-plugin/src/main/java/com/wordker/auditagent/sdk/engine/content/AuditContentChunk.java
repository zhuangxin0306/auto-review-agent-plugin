package com.wordker.auditagent.sdk.engine.content;

import java.util.Map;

public record AuditContentChunk(
        String id,
        String sourceSegmentId,
        int index,
        int startOffset,
        int endOffset,
        String text,
        String language,
        Map<String, Object> metadata
) {
    public AuditContentChunk {
        text = text != null ? text : "";
        metadata = metadata != null ? Map.copyOf(metadata) : Map.of();
    }

    public int length() {
        return text.length();
    }
}
