package com.wordker.auditagent.sdk.engine.content;

import com.wordker.auditagent.sdk.engine.runtime.ReviewEngineOptions;
import com.wordker.auditagent.sdk.spi.context.AgentContext;

public interface AuditInputPreprocessor {
    void prepare(AgentContext context, ReviewEngineOptions options);
}
