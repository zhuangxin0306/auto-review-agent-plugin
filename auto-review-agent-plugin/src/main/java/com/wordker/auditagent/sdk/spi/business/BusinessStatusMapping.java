package com.wordker.auditagent.sdk.spi.business;

import java.util.Map;

public record BusinessStatusMapping(
        String status,
        String action,
        String reason,
        Map<String, Object> attributes
) {
    public BusinessStatusMapping {
        attributes = attributes != null ? Map.copyOf(attributes) : Map.of();
    }
}