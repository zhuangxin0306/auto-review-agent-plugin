package com.wordker.auditagent.sdk.spi.context;

import com.wordker.auditagent.sdk.model.audit.AuditDecision;
import com.wordker.auditagent.sdk.model.risk.RecommendedAction;
import com.wordker.auditagent.sdk.model.risk.RiskLevel;
import java.util.HashMap;
import java.util.Map;

public class AgentVote {
    private String agentName;
    private AuditDecision decision;
    private RiskLevel riskLevel;
    private RecommendedAction recommendedAction;
    private double confidence;
    private String reason;
    private final Map<String, Object> attributes = new HashMap<>();

    public AgentVote() {
    }

    public AgentVote(String agentName, AuditDecision decision, RiskLevel riskLevel,
                     RecommendedAction recommendedAction, double confidence, String reason) {
        this.agentName = agentName;
        this.decision = decision;
        this.riskLevel = riskLevel;
        this.recommendedAction = recommendedAction;
        this.confidence = confidence;
        this.reason = reason;
    }

    public String getAgentName() {
        return agentName;
    }

    public void setAgentName(String agentName) {
        this.agentName = agentName;
    }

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

    public double getConfidence() {
        return confidence;
    }

    public void setConfidence(double confidence) {
        this.confidence = confidence;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Map<String, Object> getAttributes() {
        return attributes;
    }
}
