package com.wordker.auditagent.sdk.engine.runtime;

import com.wordker.auditagent.sdk.spi.context.AgentContext;

public interface AgentVoteAggregator {
    void aggregate(AgentContext context);
}
