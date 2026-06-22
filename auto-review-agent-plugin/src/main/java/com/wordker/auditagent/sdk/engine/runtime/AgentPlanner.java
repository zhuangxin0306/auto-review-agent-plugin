package com.wordker.auditagent.sdk.engine.runtime;

import com.wordker.auditagent.sdk.spi.context.AgentContext;
import com.wordker.auditagent.sdk.spi.engine.SpecializedAgent;
import java.util.List;

public interface AgentPlanner {
    ReviewPlan plan(List<SpecializedAgent> agents, AgentContext context, ReviewEngineOptions options);
}
