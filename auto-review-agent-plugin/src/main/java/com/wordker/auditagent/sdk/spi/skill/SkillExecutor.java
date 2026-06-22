package com.wordker.auditagent.sdk.spi.skill;

import com.wordker.auditagent.sdk.spi.context.AgentContext;
import java.util.Map;

public class SkillExecutor {
    private final SkillRegistry registry;

    public SkillExecutor(SkillRegistry registry) {
        this.registry = registry != null ? registry : SkillRegistry.empty();
    }

    public static SkillExecutor empty() {
        return new SkillExecutor(SkillRegistry.empty());
    }

    public SkillResult execute(String skillId, AgentContext context) {
        return execute(skillId, context, Map.of());
    }

    public SkillResult execute(String skillId, AgentContext context, Map<String, Object> input) {
        AgentSkill skill = registry.find(skillId).orElse(null);
        if (skill == null) {
            return SkillResult.failed(skillId, "agent skill not found: " + skillId);
        }
        SkillInvocation invocation = new SkillInvocation(skillId, context, input);
        try {
            if (!skill.supports(invocation)) {
                SkillResult result = SkillResult.skipped(skillId, "skill does not support current invocation");
                publish(context, skillId, "skill.skipped", result);
                return result;
            }
            SkillResult result = skill.execute(invocation);
            result = result != null ? result : SkillResult.success(skillId, Map.of());
            publish(context, skillId, "skill.completed", result);
            return result;
        } catch (Exception e) {
            SkillResult result = SkillResult.failed(skillId, e.getMessage());
            publish(context, skillId, "skill.failed", result);
            return result;
        }
    }

    public SkillRegistry registry() {
        return registry;
    }

    private void publish(AgentContext context, String skillId, String topic, SkillResult result) {
        if (context != null) {
            context.messageBus().publish(skillId, topic, result);
        }
    }
}
