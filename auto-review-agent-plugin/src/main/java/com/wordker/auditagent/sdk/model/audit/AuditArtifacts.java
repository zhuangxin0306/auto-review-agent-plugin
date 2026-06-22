package com.wordker.auditagent.sdk.model.audit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AuditArtifacts {
    private final List<AuditArtifact> items = Collections.synchronizedList(new ArrayList<>());
    private final Map<String, Object> attributes = Collections.synchronizedMap(new HashMap<>());

    public List<AuditArtifact> getItems() {
        return items;
    }

    public Map<String, Object> getAttributes() {
        return attributes;
    }

    public AuditArtifacts add(AuditArtifact artifact) {
        if (artifact != null) {
            items.add(artifact);
        }
        return this;
    }

    public List<AuditArtifact> byType(String type) {
        if (type == null) {
            return List.of();
        }
        return items.stream()
                .filter(item -> type.equals(item.getType()))
                .toList();
    }
}
