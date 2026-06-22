package com.wordker.auditagent.sdk.model.audit;

import java.util.HashMap;
import java.util.Map;

public class AuditArtifact {
    private String type;
    private String source;
    private String name;
    private String summary;
    private Object content;
    private final Map<String, Object> attributes = new HashMap<>();

    public AuditArtifact() {
    }

    public AuditArtifact(String type, String source, String name, String summary, Object content,
                         Map<String, Object> attributes) {
        this.type = type;
        this.source = source;
        this.name = name;
        this.summary = summary;
        this.content = content;
        if (attributes != null) {
            this.attributes.putAll(attributes);
        }
    }

    public static AuditArtifact of(String type, String source, String name, String summary,
                                   Object content, Map<String, Object> attributes) {
        return new AuditArtifact(type, source, name, summary, content, attributes);
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public Object getContent() {
        return content;
    }

    public void setContent(Object content) {
        this.content = content;
    }

    public Map<String, Object> getAttributes() {
        return attributes;
    }
}
