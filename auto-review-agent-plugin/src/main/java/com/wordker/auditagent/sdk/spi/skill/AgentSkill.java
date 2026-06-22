package com.wordker.auditagent.sdk.spi.skill;

public interface AgentSkill {
    String skillId();

    default String name() {
        return skillId();
    }

    default String description() {
        return "";
    }

    default boolean supports(SkillInvocation invocation) {
        return true;
    }

    SkillResult execute(SkillInvocation invocation);
}
