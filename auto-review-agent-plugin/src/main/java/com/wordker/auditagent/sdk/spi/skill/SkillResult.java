package com.wordker.auditagent.sdk.spi.skill;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public record SkillResult(
        String skillId,
        SkillExecutionStatus status,
        String message,
        Map<String, Object> output
) {
    public SkillResult {
        status = status != null ? status : SkillExecutionStatus.SUCCESS;
        output = output != null ? Collections.unmodifiableMap(new HashMap<>(output)) : Map.of();
    }

    public static SkillResult success(String skillId, Map<String, Object> output) {
        return new SkillResult(skillId, SkillExecutionStatus.SUCCESS, null, output);
    }

    public static SkillResult skipped(String skillId, String message) {
        return new SkillResult(skillId, SkillExecutionStatus.SKIPPED, message, Map.of());
    }

    public static SkillResult failed(String skillId, String message) {
        return new SkillResult(skillId, SkillExecutionStatus.FAILED, message, Map.of());
    }

    public boolean isSuccess() {
        return status == SkillExecutionStatus.SUCCESS;
    }
}
