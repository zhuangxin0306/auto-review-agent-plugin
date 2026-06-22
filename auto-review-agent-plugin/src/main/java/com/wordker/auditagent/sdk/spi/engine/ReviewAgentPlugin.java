package com.wordker.auditagent.sdk.spi.engine;

import com.wordker.auditagent.sdk.spi.policy.DefaultPolicy;
import com.wordker.auditagent.sdk.spi.policy.DefaultPrompt;
import com.wordker.auditagent.sdk.spi.provider.ModerationTool;
import com.wordker.auditagent.sdk.spi.skill.AgentSkill;
import java.util.List;

public interface ReviewAgentPlugin {
    String pluginId();

    default List<SpecializedAgent> agents() {
        return List.of();
    }

    default List<ModerationTool> tools() {
        return List.of();
    }

    default List<DefaultPolicy> defaultPolicies() {
        return List.of();
    }

    default List<DefaultPrompt> defaultPrompts() {
        return List.of();
    }

    default List<AgentSkill> skills() {
        return List.of();
    }
}
