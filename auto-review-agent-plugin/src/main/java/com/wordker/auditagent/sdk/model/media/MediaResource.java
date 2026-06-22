package com.wordker.auditagent.sdk.model.media;

import java.util.List;

public record MediaResource(
        String videoUrl,
        String audioUrl,
        List<String> frameUrls,
        List<String> imageUrls
) {
    public MediaResource {
        frameUrls = frameUrls != null ? List.copyOf(frameUrls) : List.of();
        imageUrls = imageUrls != null ? List.copyOf(imageUrls) : List.of();
    }
}