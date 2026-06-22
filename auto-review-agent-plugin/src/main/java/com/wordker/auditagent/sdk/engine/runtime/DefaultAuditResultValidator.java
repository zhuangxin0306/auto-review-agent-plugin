package com.wordker.auditagent.sdk.engine.runtime;

import com.wordker.auditagent.sdk.model.audit.AuditArtifact;
import com.wordker.auditagent.sdk.model.audit.AuditResult;
import java.util.ArrayList;
import java.util.List;

public class DefaultAuditResultValidator implements AuditResultValidator {
    @Override
    public List<String> validate(AuditResult result) {
        List<String> errors = new ArrayList<>();
        if (result.getDecision() == null) {
            errors.add("decision is required");
        }
        if (result.getRiskLevel() == null) {
            errors.add("riskLevel is required");
        }
        if (result.getRecommendedAction() == null) {
            errors.add("recommendedAction is required");
        }
        if (result.getScore() != null && (result.getScore() < 0 || result.getScore() > 100)) {
            errors.add("score must be between 0 and 100");
        }
        if (result.getConfidence() != null && (result.getConfidence() < 0d || result.getConfidence() > 1d)) {
            errors.add("confidence must be between 0 and 1");
        }
        for (AuditArtifact artifact : result.getArtifacts().getItems()) {
            if (artifact.getType() == null || artifact.getType().isBlank()) {
                errors.add("artifact type is required");
            }
            if (artifact.getSource() == null || artifact.getSource().isBlank()) {
                errors.add("artifact source is required");
            }
        }
        return errors;
    }
}
