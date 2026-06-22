package com.wordker.auditagent.sdk.spi.provider;

import java.util.Map;

public record ModelCallRequest(
        String tenantId,
        String model,
        String prompt,
        Map<String, Object> options
) {
    public ModelCallRequest {
        options = options != null ? Map.copyOf(options) : Map.of();
    }
}