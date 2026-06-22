package com.wordker.auditagent.sdk.engine.runtime;

import com.wordker.auditagent.sdk.spi.context.AgentContext;
import com.wordker.auditagent.sdk.spi.engine.SpecializedAgent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DefaultAgentPlanner implements AgentPlanner {
    @Override
    public ReviewPlan plan(List<SpecializedAgent> agents, AgentContext context, ReviewEngineOptions options) {
        List<SpecializedAgent> routedAgents = agents == null ? List.of() : agents.stream()
                .filter(agent -> !options.isConditionalRoutingEnabled() || agent.supports(context))
                .sorted(Comparator.comparingInt(SpecializedAgent::order).thenComparing(SpecializedAgent::name))
                .toList();

        Map<String, List<SpecializedAgent>> groups = new LinkedHashMap<>();
        for (SpecializedAgent agent : routedAgents) {
            String key = agent.order() + "::" + agent.routeGroup();
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(agent);
        }

        List<ReviewPlan.ReviewPlanStep> steps = new ArrayList<>();
        for (List<SpecializedAgent> groupAgents : groups.values()) {
            SpecializedAgent first = groupAgents.get(0);
            boolean parallel = groupAgents.size() > 1
                    && options.isParallelExecutionEnabled()
                    && groupAgents.stream().allMatch(SpecializedAgent::parallelizable);
            steps.add(new ReviewPlan.ReviewPlanStep(first.order(), first.routeGroup(), parallel, groupAgents));
        }
        return new ReviewPlan(steps);
    }
}
