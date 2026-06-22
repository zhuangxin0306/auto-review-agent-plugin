package com.wordker.auditagent.sdk.spi.store;

import com.wordker.auditagent.sdk.spi.policy.DefaultPrompt;
import java.util.Optional;

public interface PromptStore {
    Optional<DefaultPrompt> activePrompt(String tenantId, String promptKey);
}