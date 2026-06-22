package com.wordker.auditagent.sdk.agent.defaults;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wordker.auditagent.sdk.prompt.PromptRenderer;
import com.wordker.auditagent.sdk.spi.provider.ModelClient;
import com.wordker.auditagent.sdk.spi.store.PromptStore;

/**
 * @deprecated Use {@link DefaultContentAnalysisAgent}. This alias is kept for existing integrations.
 */
@Deprecated
public class DefaultLinguisticsAgent extends DefaultContentAnalysisAgent {
    public DefaultLinguisticsAgent(ModelClient modelClient, PromptStore promptStore, String defaultModel) {
        super(modelClient, promptStore, defaultModel);
    }

    public DefaultLinguisticsAgent(ModelClient modelClient, PromptStore promptStore, String defaultModel,
                                   ObjectMapper objectMapper, PromptRenderer promptRenderer) {
        super(modelClient, promptStore, defaultModel, objectMapper, promptRenderer);
    }
}
