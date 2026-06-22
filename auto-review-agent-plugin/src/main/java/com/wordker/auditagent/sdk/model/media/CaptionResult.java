package com.wordker.auditagent.sdk.model.media;

/**
 * @deprecated Use com.wordker.auditagent.sdk.model.audit.AuditArtifact with type NORMALIZED_TEXT or CONTENT_OBSERVATION.
 */
@Deprecated
public record CaptionResult(
        String segmentId,
        String normalizedText,
        String translation,
        String difficulty
) {
}
