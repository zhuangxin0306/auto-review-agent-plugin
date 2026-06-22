package com.wordker.auditagent.sdk.model.audit;

import com.wordker.auditagent.sdk.model.media.MediaResource;
import com.wordker.auditagent.sdk.model.media.TextSegment;
import java.util.List;
import java.util.Map;

public record AuditRequest(
        String tenantId,
        String subjectId,
        String subjectType,
        String userId,
        String stage,
        String sourceLang,
        String targetLang,
        String modelName,
        AuditSubject subject,
        MediaResource media,
        List<TextSegment> textSegments,
        Map<String, Object> businessContext
) {
    public AuditRequest {
        textSegments = textSegments != null ? List.copyOf(textSegments) : List.of();
        businessContext = businessContext != null ? Map.copyOf(businessContext) : Map.of();
        media = media != null ? media : new MediaResource(null, null, List.of(), List.of());
    }

    public String contentLocale() {
        return sourceLang;
    }

    public String outputLocale() {
        return targetLang;
    }
}
