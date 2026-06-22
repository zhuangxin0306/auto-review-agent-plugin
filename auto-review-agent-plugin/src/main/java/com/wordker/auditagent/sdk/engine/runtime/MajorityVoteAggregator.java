package com.wordker.auditagent.sdk.engine.runtime;

import com.wordker.auditagent.sdk.model.audit.AuditDecision;
import com.wordker.auditagent.sdk.model.risk.RecommendedAction;
import com.wordker.auditagent.sdk.model.risk.RiskLevel;
import com.wordker.auditagent.sdk.spi.context.AgentContext;
import com.wordker.auditagent.sdk.spi.context.AgentVote;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class MajorityVoteAggregator implements AgentVoteAggregator {
    @Override
    public void aggregate(AgentContext context) {
        List<AgentVote> votes = context.votes();
        if (votes.isEmpty()) {
            return;
        }
        context.result().setDecision(majority(votes, AgentVote::getDecision, AuditDecision.NEEDS_REVIEW));
        context.result().setRiskLevel(majority(votes, AgentVote::getRiskLevel, RiskLevel.UNKNOWN));
        context.result().setRecommendedAction(majority(votes, AgentVote::getRecommendedAction, RecommendedAction.HUMAN_REVIEW));
        double confidence = votes.stream().mapToDouble(AgentVote::getConfidence).average().orElse(0d);
        context.result().setConfidence(confidence);
        String reasons = votes.stream()
                .map(AgentVote::getReason)
                .filter(reason -> reason != null && !reason.isBlank())
                .collect(Collectors.joining(" | "));
        if (!reasons.isBlank()) {
            context.result().setReason(reasons);
        }
        context.result().getMetadata().put("voteCount", votes.size());
        context.result().getMetadata().put("voteApplied", true);
    }

    private <T> T majority(List<AgentVote> votes, Function<AgentVote, T> extractor, T fallback) {
        return votes.stream()
                .map(extractor)
                .filter(value -> value != null)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                .entrySet()
                .stream()
                .max(Comparator.comparingLong((Map.Entry<T, Long> entry) -> entry.getValue())
                        .thenComparing(entry -> severityRank(entry.getKey())))
                .map(Map.Entry::getKey)
                .orElse(fallback);
    }

    private int severityRank(Object value) {
        if (value == AuditDecision.REJECTED || value == RiskLevel.HIGH || value == RecommendedAction.BLOCK) {
            return 3;
        }
        if (value == AuditDecision.NEEDS_REVIEW || value == RiskLevel.MEDIUM || value == RecommendedAction.HUMAN_REVIEW) {
            return 2;
        }
        if (value == RiskLevel.UNKNOWN) {
            return 1;
        }
        return 0;
    }
}
