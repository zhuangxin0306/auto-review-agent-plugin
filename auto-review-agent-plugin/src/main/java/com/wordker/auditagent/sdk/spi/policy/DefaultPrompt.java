package com.wordker.auditagent.sdk.spi.policy;

public record DefaultPrompt(
        String promptKey,
        String version,
        String model,
        String content,
        String outputSchemaJson
) {
}