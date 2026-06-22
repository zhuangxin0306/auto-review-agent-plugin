package com.wordker.auditagent.sdk.engine.content;

import com.wordker.auditagent.sdk.model.media.TextSegment;
import java.util.List;
import java.util.Map;

public record PreparedAuditContent(
        List<AuditContentChunk> chunks,
        List<AuditContentChunk> sampledChunks,
        List<TextSegment> promptTextSegments,
        String summary,
        String retrievalQuery,
        boolean condensed,
        int originalSegmentCount,
        int originalCharCount,
        int promptCharCount,
        Map<String, Object> attributes
) {
    public static final String CONTEXT_KEY = "preparedContent";

    public PreparedAuditContent {
        chunks = chunks != null ? List.copyOf(chunks) : List.of();
        sampledChunks = sampledChunks != null ? List.copyOf(sampledChunks) : List.of();
        promptTextSegments = promptTextSegments != null ? List.copyOf(promptTextSegments) : List.of();
        summary = summary != null ? summary : "";
        retrievalQuery = retrievalQuery != null ? retrievalQuery : "";
        attributes = attributes != null ? Map.copyOf(attributes) : Map.of();
    }

    public static PreparedAuditContent empty() {
        return new PreparedAuditContent(List.of(), List.of(), List.of(), "", "", false, 0, 0, 0, Map.of());
    }
}
