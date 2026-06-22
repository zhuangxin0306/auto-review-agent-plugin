package com.wordker.auditagent.sdk.model.risk;

/**
 * @deprecated Use com.wordker.auditagent.sdk.model.audit.AuditArtifact for generated review artifacts.
 */
@Deprecated
public record QuestionResult(
        String type,
        String question,
        String answer,
        String explanation
) {
}
