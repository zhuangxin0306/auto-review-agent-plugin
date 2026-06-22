package com.wordker.auditagent.sdk.spi.skill;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class SkillRegistry {
    private final Map<String, AgentSkill> skillsById = new LinkedHashMap<>();

    public SkillRegistry() {
    }

    public SkillRegistry(Collection<AgentSkill> skills) {
        registerAll(skills);
    }

    public static SkillRegistry empty() {
        return new SkillRegistry();
    }

    public static SkillRegistry of(Collection<AgentSkill> skills) {
        return new SkillRegistry(skills);
    }

    public synchronized SkillRegistry register(AgentSkill skill) {
        if (skill == null) {
            return this;
        }
        String skillId = skill.skillId();
        if (skillId == null || skillId.isBlank()) {
            throw new IllegalArgumentException("skillId must not be blank");
        }
        skillsById.put(skillId, skill);
        return this;
    }

    public synchronized SkillRegistry registerAll(Collection<AgentSkill> skills) {
        if (skills != null) {
            for (AgentSkill skill : skills) {
                register(skill);
            }
        }
        return this;
    }

    public synchronized Optional<AgentSkill> find(String skillId) {
        return Optional.ofNullable(skillsById.get(skillId));
    }

    public synchronized AgentSkill require(String skillId) {
        return find(skillId).orElseThrow(() -> new IllegalArgumentException("agent skill not found: " + skillId));
    }

    public synchronized List<AgentSkill> skills() {
        return List.copyOf(new ArrayList<>(skillsById.values()));
    }
}
