package com.wordker.auditagent.sdk.engine.runtime;

import com.wordker.auditagent.sdk.engine.content.AuditInputPreprocessor;
import com.wordker.auditagent.sdk.engine.content.DefaultAuditInputPreprocessor;
import com.wordker.auditagent.sdk.model.audit.AuditDecision;
import com.wordker.auditagent.sdk.model.audit.AuditRequest;
import com.wordker.auditagent.sdk.model.audit.AuditResult;
import com.wordker.auditagent.sdk.model.risk.RecommendedAction;
import com.wordker.auditagent.sdk.model.risk.RiskLevel;
import com.wordker.auditagent.sdk.spi.context.AgentContext;
import com.wordker.auditagent.sdk.spi.context.AgentVote;
import com.wordker.auditagent.sdk.spi.engine.AgentFailurePolicy;
import com.wordker.auditagent.sdk.spi.engine.ReviewAgentEngine;
import com.wordker.auditagent.sdk.spi.engine.SpecializedAgent;
import com.wordker.auditagent.sdk.spi.skill.SkillExecutor;
import com.wordker.auditagent.sdk.spi.store.TraceStore;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class DefaultReviewAgentEngine implements ReviewAgentEngine {
    private final List<SpecializedAgent> agents;
    private final TraceStore traceStore;
    private final ReviewEngineOptions options;
    private final AgentPlanner planner;
    private final AgentVoteAggregator voteAggregator;
    private final AuditResultValidator resultValidator;
    private final ResultReviewer resultReviewer;
    private final SkillExecutor skillExecutor;
    private final AuditInputPreprocessor inputPreprocessor;

    public DefaultReviewAgentEngine(List<SpecializedAgent> agents, TraceStore traceStore) {
        this(agents, traceStore, new ReviewEngineOptions(), new DefaultAgentPlanner(),
                new MajorityVoteAggregator(), new DefaultAuditResultValidator(), new ConservativeResultReviewer());
    }

    public DefaultReviewAgentEngine(List<SpecializedAgent> agents, TraceStore traceStore,
                                    ReviewEngineOptions options,
                                    AgentPlanner planner,
                                    AgentVoteAggregator voteAggregator,
                                    AuditResultValidator resultValidator,
                                    ResultReviewer resultReviewer) {
        this(agents, traceStore, options, planner, voteAggregator, resultValidator, resultReviewer, SkillExecutor.empty());
    }

    public DefaultReviewAgentEngine(List<SpecializedAgent> agents, TraceStore traceStore,
                                    ReviewEngineOptions options,
                                    AgentPlanner planner,
                                    AgentVoteAggregator voteAggregator,
                                    AuditResultValidator resultValidator,
                                    ResultReviewer resultReviewer,
                                    SkillExecutor skillExecutor) {
        this(agents, traceStore, options, planner, voteAggregator, resultValidator, resultReviewer,
                skillExecutor, new DefaultAuditInputPreprocessor());
    }

    public DefaultReviewAgentEngine(List<SpecializedAgent> agents, TraceStore traceStore,
                                    ReviewEngineOptions options,
                                    AgentPlanner planner,
                                    AgentVoteAggregator voteAggregator,
                                    AuditResultValidator resultValidator,
                                    ResultReviewer resultReviewer,
                                    SkillExecutor skillExecutor,
                                    AuditInputPreprocessor inputPreprocessor) {
        this.agents = agents != null
                ? agents.stream().sorted(Comparator.comparingInt(SpecializedAgent::order)).toList()
                : List.of();
        this.traceStore = traceStore != null ? traceStore : new TraceStore() {};
        this.options = options != null ? options : new ReviewEngineOptions();
        this.planner = planner != null ? planner : new DefaultAgentPlanner();
        this.voteAggregator = voteAggregator != null ? voteAggregator : new MajorityVoteAggregator();
        this.resultValidator = resultValidator != null ? resultValidator : new DefaultAuditResultValidator();
        this.resultReviewer = resultReviewer != null ? resultReviewer : new ConservativeResultReviewer();
        this.skillExecutor = skillExecutor != null ? skillExecutor : SkillExecutor.empty();
        this.inputPreprocessor = inputPreprocessor != null ? inputPreprocessor : new DefaultAuditInputPreprocessor();
    }

    @Override
    public AuditResult review(AuditRequest request) {
        String runId = traceStore.start(request);
        AgentContext context = new AgentContext(request);
        context.setSkillExecutor(skillExecutor);
        if (runId != null) {
            context.metadata().put("runId", runId);
        }
        ExecutorService executor = Executors.newFixedThreadPool(Math.max(1, options.parallelism()));
        try {
            inputPreprocessor.prepare(context, options);
            ReviewPlan plan = planner.plan(agents, context, options);
            context.metadata().put("agentPlanSteps", plan.steps().size());
            boolean stop = false;
            for (ReviewPlan.ReviewPlanStep step : plan.steps()) {
                if (stop) {
                    break;
                }
                stop = step.parallel()
                        ? executeParallel(runId, context, step.agents(), executor)
                        : executeSequential(runId, context, step.agents());
            }
            if (options.isVotingEnabled()) {
                voteAggregator.aggregate(context);
            }
            List<String> validationErrors = options.isSchemaValidationEnabled()
                    ? resultValidator.validate(context.result())
                    : List.of();
            if (!validationErrors.isEmpty()) {
                context.result().getMetadata().put("schemaErrors", validationErrors);
            }
            if (options.isReflectionEnabled()) {
                resultReviewer.review(context, validationErrors, options);
            }
            ensureConservativeDefault(context.result());
            traceStore.finish(runId, context.result());
            return context.result();
        } catch (RuntimeException e) {
            context.result().setDecision(AuditDecision.NEEDS_REVIEW);
            context.result().setRiskLevel(RiskLevel.UNKNOWN);
            context.result().setRecommendedAction(RecommendedAction.HUMAN_REVIEW);
            context.result().setReason("embedded review failed; human review required: " + e.getMessage());
            traceStore.fail(runId, e);
            return context.result();
        } finally {
            executor.shutdownNow();
        }
    }

    private boolean executeSequential(String runId, AgentContext context, List<SpecializedAgent> stepAgents) {
        boolean stop = false;
        for (SpecializedAgent agent : stepAgents) {
            if (executeAgent(runId, context, agent)) {
                stop = true;
                break;
            }
        }
        return stop;
    }

    private boolean executeParallel(String runId, AgentContext context, List<SpecializedAgent> stepAgents,
                                    ExecutorService executor) {
        try {
            List<Future<Boolean>> futures = stepAgents.stream()
                    .map(agent -> executor.submit(() -> executeAgent(runId, context, agent)))
                    .toList();
            boolean stop = false;
            for (Future<Boolean> future : futures) {
                stop = future.get() || stop;
            }
            return stop;
        } catch (Exception e) {
            throw new RuntimeException("parallel agent step failed", e);
        }
    }

    private boolean executeAgent(String runId, AgentContext context, SpecializedAgent agent) {
        long start = System.currentTimeMillis();
        if (!agent.supports(context)) {
            traceStore.toolCall(runId, agent.name(), "SKIPPED", "condition=false", null, null,
                    System.currentTimeMillis() - start);
            context.messageBus().publish(agent.name(), "agent.skipped", "condition=false");
            return false;
        }
        try {
            agent.process(context);
            if (agent.participatesInVote()) {
                context.vote(new AgentVote(
                        agent.name(),
                        context.result().getDecision(),
                        context.result().getRiskLevel(),
                        context.result().getRecommendedAction(),
                        context.result().getConfidence() != null ? context.result().getConfidence() : 0d,
                        context.result().getReason()));
            }
            traceStore.toolCall(runId, agent.name(), "SUCCESS", null, null, null,
                    System.currentTimeMillis() - start);
            context.messageBus().publish(agent.name(), "agent.completed", agent.name());
            return false;
        } catch (Exception e) {
            traceStore.toolCall(runId, agent.name(), "FAILED", null, null, e.getMessage(),
                    System.currentTimeMillis() - start);
            context.messageBus().publish(agent.name(), "agent.failed", e.getMessage());
            return handleAgentFailure(context, agent, e);
        }
    }

    private boolean handleAgentFailure(AgentContext context, SpecializedAgent agent, Exception error) {
        AgentFailurePolicy policy = options.failurePolicies().getOrDefault(agent.name(), agent.failurePolicy());
        context.result().getMetadata().put(agent.name() + ".failure", error.getMessage());
        if (policy == AgentFailurePolicy.CONTINUE) {
            return false;
        }
        if (policy == AgentFailurePolicy.SKIP_REMAINING) {
            return true;
        }
        if (policy == AgentFailurePolicy.HUMAN_REVIEW) {
            context.result().setDecision(AuditDecision.NEEDS_REVIEW);
            context.result().setRiskLevel(RiskLevel.UNKNOWN);
            context.result().setRecommendedAction(RecommendedAction.HUMAN_REVIEW);
            context.result().setReason(agent.name() + " failed; human review required: " + error.getMessage());
            return true;
        }
        throw error instanceof RuntimeException runtimeException ? runtimeException : new RuntimeException(error);
    }

    private void ensureConservativeDefault(AuditResult result) {
        if (result.getReason() == null || result.getReason().isBlank()) {
            result.setDecision(AuditDecision.NEEDS_REVIEW);
            result.setRiskLevel(RiskLevel.UNKNOWN);
            result.setRecommendedAction(RecommendedAction.HUMAN_REVIEW);
            result.setReason("No agent produced a reliable final decision; human review required.");
        }
    }
}
