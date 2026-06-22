package com.wordker.auditagent.sdk.engine.runtime;

import com.wordker.auditagent.sdk.model.audit.AuditDecision;
import com.wordker.auditagent.sdk.model.risk.RecommendedAction;
import com.wordker.auditagent.sdk.model.risk.RiskLevel;
import com.wordker.auditagent.sdk.spi.context.AgentContext;
import java.util.List;

public class ConservativeResultReviewer implements ResultReviewer {
    @Override
    public void review(AgentContext context, List<String> validationErrors, ReviewEngineOptions options) {
        if (validationErrors != null && !validationErrors.isEmpty()) {
            forceHumanReview(context, "result schema invalid: " + String.join("; ", validationErrors));
            return;
        }
        Double confidence = context.result().getConfidence();
        boolean autoDecision = context.result().getDecision() == AuditDecision.APPROVED
                || context.result().getDecision() == AuditDecision.REJECTED;
        if (autoDecision && confidence != null && confidence < options.minimumConfidenceForAutoDecision()) {
            forceHumanReview(context, "low confidence; human review required");
        }
    }

    private void forceHumanReview(AgentContext context, String reason) {
        context.result().setDecision(AuditDecision.NEEDS_REVIEW);
        context.result().setRiskLevel(RiskLevel.UNKNOWN);
        context.result().setRecommendedAction(RecommendedAction.HUMAN_REVIEW);
        context.result().setReason(reason);
        context.result().getMetadata().put("reflectionApplied", true);
    }
}
