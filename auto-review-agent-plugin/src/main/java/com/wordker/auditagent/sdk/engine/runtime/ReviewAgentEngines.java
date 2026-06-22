package com.wordker.auditagent.sdk.engine.runtime;

import com.wordker.auditagent.sdk.spi.engine.SpecializedAgent;
import com.wordker.auditagent.sdk.spi.store.TraceStore;
import java.util.ArrayList;
import java.util.List;

public final class ReviewAgentEngines {
    private ReviewAgentEngines() {
    }

    public static DefaultReviewAgentEngine fromAgents(List<SpecializedAgent> agents) {
        return new DefaultReviewAgentEngine(agents, null);
    }

    public static DefaultReviewAgentEngine fromAgents(List<SpecializedAgent> agents, ReviewEngineOptions options) {
        return new DefaultReviewAgentEngine(agents, null, options, null, null, null, null);
    }

    public static DefaultReviewAgentEngine fromPlugins(List<com.wordker.auditagent.sdk.spi.engine.ReviewAgentPlugin> plugins,
                                                       TraceStore traceStore) {
        return fromPlugins(plugins, traceStore, new ReviewEngineOptions());
    }

    public static DefaultReviewAgentEngine fromPlugins(List<com.wordker.auditagent.sdk.spi.engine.ReviewAgentPlugin> plugins,
                                                       TraceStore traceStore,
                                                       ReviewEngineOptions options) {
        List<SpecializedAgent> agents = new ArrayList<>();
        for (var plugin : plugins) {
            agents.addAll(plugin.agents());
        }
        return new DefaultReviewAgentEngine(agents, traceStore, options, null, null, null, null);
    }

    public static DefaultReviewAgentEngine fromServiceLoader(TraceStore traceStore) {
        return fromServiceLoader(traceStore, new ReviewEngineOptions());
    }

    public static DefaultReviewAgentEngine fromServiceLoader(TraceStore traceStore, ReviewEngineOptions options) {
        return new DefaultReviewAgentEngine(PluginRegistry.loadFromServiceLoader().agents(), traceStore,
                options, null, null, null, null);
    }
}
