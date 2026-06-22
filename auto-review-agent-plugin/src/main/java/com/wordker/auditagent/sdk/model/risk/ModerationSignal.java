package com.wordker.auditagent.sdk.model.risk;

import java.util.HashMap;
import java.util.Map;

public class ModerationSignal {
    private String source;
    private String status;
    private RiskLevel riskLevel = RiskLevel.UNKNOWN;
    private String reason;
    private final Map<String, Object> raw = new HashMap<>();

    public static ModerationSignal needsReview(String source, String reason) {
        ModerationSignal signal = new ModerationSignal();
        signal.setSource(source);
        signal.setStatus("NEEDS_REVIEW");
        signal.setRiskLevel(RiskLevel.MEDIUM);
        signal.setReason(reason);
        return signal;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public RiskLevel getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(RiskLevel riskLevel) {
        this.riskLevel = riskLevel;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Map<String, Object> getRaw() {
        return raw;
    }
}