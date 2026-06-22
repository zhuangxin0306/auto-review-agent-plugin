package com.wordker.auditagent.sdk.spi.skill;

import com.wordker.auditagent.sdk.spi.context.AgentContext;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public record SkillInvocation(
        String skillId,
        AgentContext context,
        Map<String, Object> input
) {
    public SkillInvocation {
        input = input != null ? Collections.unmodifiableMap(new HashMap<>(input)) : Map.of();
    }

    public Object inputValue(String key) {
        return input.get(key);
    }
}
