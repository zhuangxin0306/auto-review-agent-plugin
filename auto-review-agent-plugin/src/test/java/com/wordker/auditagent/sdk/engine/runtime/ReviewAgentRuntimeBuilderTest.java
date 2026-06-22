package com.wordker.auditagent.sdk.engine.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.wordker.auditagent.sdk.model.audit.AuditDecision;
import com.wordker.auditagent.sdk.model.audit.AuditRequest;
import com.wordker.auditagent.sdk.model.risk.RecommendedAction;
import com.wordker.auditagent.sdk.model.risk.RiskLevel;
import com.wordker.auditagent.sdk.spi.context.AgentContext;
import com.wordker.auditagent.sdk.spi.engine.ReviewAgentEngine;
import com.wordker.auditagent.sdk.spi.engine.SpecializedAgent;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReviewAgentRuntimeBuilderTest {
    @Test
    void buildsOfflineRuntimeWithCustomAgent() {
        ReviewAgentEngine engine = new ReviewAgentRuntimeBuilder()
                .mediaSignalAgentEnabled(false)
                .contentAnalysisAgentEnabled(false)
                .cognitiveReasoningAgentEnabled(false)
                .serviceLoaderEnabled(false)
                .agent(new ApproveAgent())
                .build();

        var result = engine.review(sampleRequest("ordinary content"));

        assertEquals(AuditDecision.APPROVED, result.getDecision());
        assertEquals(RiskLevel.LOW, result.getRiskLevel());
        assertEquals(RecommendedAction.ALLOW, result.getRecommendedAction());
        assertEquals("approved by deterministic test agent", result.getReason());
    }

    @Test
    void failsClosedWhenDefaultModelClientHasNoApiKey() {
        ReviewAgentEngine engine = new ReviewAgentRuntimeBuilder()
                .mediaSignalAgentEnabled(false)
                .serviceLoaderEnabled(false)
                .build();

        var result = engine.review(sampleRequest("content requiring model review"));

        assertEquals(AuditDecision.NEEDS_REVIEW, result.getDecision());
        assertEquals(RiskLevel.UNKNOWN, result.getRiskLevel());
        assertEquals(RecommendedAction.HUMAN_REVIEW, result.getRecommendedAction());
        assertTrue(result.getReason().contains("human review required"));
    }

    private AuditRequest sampleRequest(String text) {
        return new AuditRequest(
                "tenant-a",
                "content-1",
                "article",
                "user-1",
                "publish",
                "en",
                "en",
                "deepseek-chat",
                null,
                null,
                List.of(new com.wordker.auditagent.sdk.model.media.TextSegment("seg-1", text, null, null, "en")),
                Map.of("scene", "test"));
    }

    private static final class ApproveAgent implements SpecializedAgent {
        @Override
        public String name() {
            return "ApproveAgent";
        }

        @Override
        public int order() {
            return 1;
        }

        @Override
        public void process(AgentContext context) {
            context.result().setDecision(AuditDecision.APPROVED);
            context.result().setRiskLevel(RiskLevel.LOW);
            context.result().setRecommendedAction(RecommendedAction.ALLOW);
            context.result().setConfidence(0.95d);
            context.result().setReason("approved by deterministic test agent");
        }
    }
}
