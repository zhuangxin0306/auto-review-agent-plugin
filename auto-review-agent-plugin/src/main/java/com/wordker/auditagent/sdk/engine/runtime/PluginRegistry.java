package com.wordker.auditagent.sdk.engine.runtime;

import com.wordker.auditagent.sdk.spi.engine.ReviewAgentPlugin;
import com.wordker.auditagent.sdk.spi.engine.SpecializedAgent;
import com.wordker.auditagent.sdk.spi.policy.DefaultPolicy;
import com.wordker.auditagent.sdk.spi.policy.DefaultPrompt;
import com.wordker.auditagent.sdk.spi.provider.ModerationTool;
import com.wordker.auditagent.sdk.spi.skill.AgentSkill;
import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;

public class PluginRegistry {
    private final List<ReviewAgentPlugin> plugins;

    public PluginRegistry(List<ReviewAgentPlugin> plugins) {
        this.plugins = plugins != null ? List.copyOf(plugins) : List.of();
    }

    public static PluginRegistry loadFromServiceLoader() {
        List<ReviewAgentPlugin> plugins = new ArrayList<>();
        ServiceLoader.load(ReviewAgentPlugin.class).forEach(plugins::add);
        return new PluginRegistry(plugins);
    }

    public List<ReviewAgentPlugin> plugins() {
        return plugins;
    }

    public List<SpecializedAgent> agents() {
        List<SpecializedAgent> agents = new ArrayList<>();
        for (ReviewAgentPlugin plugin : plugins) {
            agents.addAll(plugin.agents());
        }
        return agents;
    }

    public List<ModerationTool> tools() {
        List<ModerationTool> tools = new ArrayList<>();
        for (ReviewAgentPlugin plugin : plugins) {
            tools.addAll(plugin.tools());
        }
        return tools;
    }

    public List<DefaultPolicy> defaultPolicies() {
        List<DefaultPolicy> policies = new ArrayList<>();
        for (ReviewAgentPlugin plugin : plugins) {
            policies.addAll(plugin.defaultPolicies());
        }
        return policies;
    }

    public List<DefaultPrompt> defaultPrompts() {
        List<DefaultPrompt> prompts = new ArrayList<>();
        for (ReviewAgentPlugin plugin : plugins) {
            prompts.addAll(plugin.defaultPrompts());
        }
        return prompts;
    }

    public List<AgentSkill> skills() {
        List<AgentSkill> skills = new ArrayList<>();
        for (ReviewAgentPlugin plugin : plugins) {
            skills.addAll(plugin.skills());
        }
        return skills;
    }
}
