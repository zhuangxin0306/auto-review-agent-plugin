package com.wordker.auditagent.sdk.store;

import com.wordker.auditagent.sdk.spi.policy.DefaultPrompt;
import com.wordker.auditagent.sdk.spi.store.PromptStore;
import java.util.List;
import java.util.Optional;

public class CompositePromptStore implements PromptStore {
    private final List<PromptStore> stores;

    public CompositePromptStore(List<PromptStore> stores) {
        this.stores = stores != null
                ? stores.stream().filter(store -> store != null && store != this).toList()
                : List.of();
    }

    @Override
    public Optional<DefaultPrompt> activePrompt(String tenantId, String promptKey) {
        for (PromptStore store : stores) {
            try {
                Optional<DefaultPrompt> prompt = store.activePrompt(tenantId, promptKey);
                if (prompt != null && prompt.isPresent()) {
                    return prompt;
                }
            } catch (Exception ignored) {
                // A broken prompt source should not prevent lower-priority prompt fallback.
            }
        }
        return Optional.empty();
    }

    public List<PromptStore> stores() {
        return stores;
    }
}
