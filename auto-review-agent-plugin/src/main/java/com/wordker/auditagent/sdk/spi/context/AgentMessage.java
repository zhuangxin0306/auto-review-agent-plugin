package com.wordker.auditagent.sdk.spi.context;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

public class AgentMessage {
    private String from;
    private String topic;
    private Object payload;
    private Instant createdAt = Instant.now();
    private final Map<String, Object> attributes = new HashMap<>();

    public AgentMessage() {
    }

    public AgentMessage(String from, String topic, Object payload, Map<String, Object> attributes) {
        this.from = from;
        this.topic = topic;
        this.payload = payload;
        if (attributes != null) {
            this.attributes.putAll(attributes);
        }
    }

    public static AgentMessage of(String from, String topic, Object payload) {
        return new AgentMessage(from, topic, payload, Map.of());
    }

    public String getFrom() {
        return from;
    }

    public void setFrom(String from) {
        this.from = from;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }

    public Object getPayload() {
        return payload;
    }

    public void setPayload(Object payload) {
        this.payload = payload;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Map<String, Object> getAttributes() {
        return attributes;
    }
}
