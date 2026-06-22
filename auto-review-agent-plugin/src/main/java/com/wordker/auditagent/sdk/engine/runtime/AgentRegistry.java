package com.wordker.auditagent.sdk.engine.runtime;

import com.wordker.auditagent.sdk.spi.engine.SpecializedAgent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AgentRegistry {
    private final List<SpecializedAgent> agents;

    public AgentRegistry(Collection<SpecializedAgent> agents) {
        Map<String, SpecializedAgent> indexed = new LinkedHashMap<>();
        if (agents != null) {
            for (SpecializedAgent agent : agents) {
                if (agent != null && agent.name() != null && !agent.name().isBlank()) {
                    indexed.putIfAbsent(agent.name(), agent);
                }
            }
        }
        this.agents = indexed.values().stream()
                .sorted(Comparator.comparingInt(SpecializedAgent::order).thenComparing(SpecializedAgent::name))
                .toList();
    }

    public static AgentRegistry of(Collection<SpecializedAgent> agents) {
        return new AgentRegistry(agents);
    }

    public static AgentRegistry merge(Collection<SpecializedAgent> primaryAgents,
                                      Collection<SpecializedAgent> fallbackAgents) {
        List<SpecializedAgent> merged = new ArrayList<>();
        if (primaryAgents != null) {
            merged.addAll(primaryAgents);
        }
        if (fallbackAgents != null) {
            merged.addAll(fallbackAgents);
        }
        return new AgentRegistry(merged);
    }

    public List<SpecializedAgent> agents() {
        return agents;
    }
}
