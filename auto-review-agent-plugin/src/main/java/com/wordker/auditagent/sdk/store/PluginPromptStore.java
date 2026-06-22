package com.wordker.auditagent.sdk.store;

import com.wordker.auditagent.sdk.spi.policy.DefaultPrompt;
import com.wordker.auditagent.sdk.spi.store.PromptStore;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class PluginPromptStore implements PromptStore {
    private final Map<String, DefaultPrompt> promptsByKey;

    public PluginPromptStore(List<DefaultPrompt> prompts) {
        Map<String, DefaultPrompt> indexed = new LinkedHashMap<>();
        if (prompts != null) {
            for (DefaultPrompt prompt : prompts) {
                if (prompt != null && prompt.promptKey() != null && !prompt.promptKey().isBlank()) {
                    indexed.putIfAbsent(prompt.promptKey(), prompt);
                }
            }
        }
        this.promptsByKey = Map.copyOf(indexed);
    }

    @Override
    public Optional<DefaultPrompt> activePrompt(String tenantId, String promptKey) {
        return Optional.ofNullable(promptsByKey.get(promptKey));
    }

    public List<DefaultPrompt> prompts() {
        return List.copyOf(promptsByKey.values());
    }
}
