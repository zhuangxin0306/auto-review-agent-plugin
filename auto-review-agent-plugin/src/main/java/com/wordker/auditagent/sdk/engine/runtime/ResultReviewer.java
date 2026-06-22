package com.wordker.auditagent.sdk.engine.runtime;

import com.wordker.auditagent.sdk.spi.context.AgentContext;
import java.util.List;

public interface ResultReviewer {
    void review(AgentContext context, List<String> validationErrors, ReviewEngineOptions options);
}
