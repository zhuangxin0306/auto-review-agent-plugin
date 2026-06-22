package com.wordker.auditagent.sdk.model.audit;

import java.util.Map;

public record AuditSubject(
        String subjectId,
        String subjectType,
        String title,
        String description,
        String ownerId,
        String tenantId,
        Map<String, Object> attributes
) {
    public AuditSubject {
        attributes = attributes != null ? Map.copyOf(attributes) : Map.of();
    }
}