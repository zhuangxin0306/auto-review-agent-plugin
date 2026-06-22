package com.wordker.auditagent.sdk.spi.context;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class AgentMessageBus {
    private final List<AgentMessage> messages = new ArrayList<>();

    public synchronized void publish(AgentMessage message) {
        if (message != null) {
            messages.add(message);
        }
    }

    public void publish(String from, String topic, Object payload) {
        publish(new AgentMessage(from, topic, payload, Map.of()));
    }

    public synchronized List<AgentMessage> all() {
        return List.copyOf(messages);
    }

    public synchronized List<AgentMessage> byTopic(String topic) {
        if (topic == null) {
            return List.of();
        }
        return messages.stream()
                .filter(message -> topic.equals(message.getTopic()))
                .toList();
    }
}
