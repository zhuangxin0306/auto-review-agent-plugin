package com.wordker.auditagent.sdk.engine.runtime;

import com.wordker.auditagent.sdk.spi.engine.SpecializedAgent;
import java.util.List;

public record ReviewPlan(List<ReviewPlanStep> steps) {
    public ReviewPlan {
        steps = steps != null ? List.copyOf(steps) : List.of();
    }

    public record ReviewPlanStep(int order, String routeGroup, boolean parallel, List<SpecializedAgent> agents) {
        public ReviewPlanStep {
            routeGroup = routeGroup != null ? routeGroup : String.valueOf(order);
            agents = agents != null ? List.copyOf(agents) : List.of();
        }
    }
}
