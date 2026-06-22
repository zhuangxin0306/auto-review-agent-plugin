package com.wordker.auditagent.sdk.spi.policy;

public record DefaultPolicy(
        String policyKey,
        String version,
        String category,
        String severity,
        String title,
        String content,
        String examples
) {
}