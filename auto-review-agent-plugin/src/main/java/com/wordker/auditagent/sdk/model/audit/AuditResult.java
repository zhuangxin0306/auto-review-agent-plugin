package com.wordker.auditagent.sdk.model.audit;

import com.wordker.auditagent.sdk.model.media.GeneratedAssets;
import com.wordker.auditagent.sdk.model.risk.RecommendedAction;
import com.wordker.auditagent.sdk.model.risk.RiskLevel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@SuppressWarnings("deprecation")
public class AuditResult {
    private AuditDecision decision = AuditDecision.NEEDS_REVIEW;
    private RiskLevel riskLevel = RiskLevel.UNKNOWN;
    private RecommendedAction recommendedAction = RecommendedAction.HUMAN_REVIEW;
    private Integer score;
    private Double confidence;
    private String reason;
    private String learningValue;
    private final List<String> evidence = Collections.synchronizedList(new ArrayList<>());
    private final AuditArtifacts artifacts = new AuditArtifacts();
    private final GeneratedAssets generatedAssets = new GeneratedAssets();
    private final Map<String, Object> metadata = Collections.synchronizedMap(new HashMap<>());

    public AuditDecision getDecision() {
        return decision;
    }

    public void setDecision(AuditDecision decision) {
        this.decision = decision;
    }

    public RiskLevel getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(RiskLevel riskLevel) {
        this.riskLevel = riskLevel;
    }

    public RecommendedAction getRecommendedAction() {
        return recommendedAction;
    }

    public void setRecommendedAction(RecommendedAction recommendedAction) {
        this.recommendedAction = recommendedAction;
    }

    public Integer getScore() {
        return score;
    }

    public void setScore(Integer score) {
        this.score = score;
    }

    public Double getConfidence() {
        return confidence;
    }

    public void setConfidence(Double confidence) {
        this.confidence = confidence;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    /**
     * @deprecated Use {@link #getMetadata()} or {@link #getArtifacts()} for domain-specific quality labels.
     */
    @Deprecated
    public String getLearningValue() {
        return learningValue;
    }

    /**
     * @deprecated Use {@link #getMetadata()} or {@link #getArtifacts()} for domain-specific quality labels.
     */
    @Deprecated
    public void setLearningValue(String learningValue) {
        this.learningValue = learningValue;
    }

    public List<String> getEvidence() {
        return evidence;
    }

    public AuditArtifacts getArtifacts() {
        return artifacts;
    }

    /**
     * @deprecated Use {@link #getArtifacts()} for general-purpose audit output. This method is kept for older
     * integrations that consumed business-specific generated media or learning assets.
     */
    @Deprecated
    public GeneratedAssets getGeneratedAssets() {
        return generatedAssets;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }
}
