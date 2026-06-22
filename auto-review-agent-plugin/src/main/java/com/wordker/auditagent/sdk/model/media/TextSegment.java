package com.wordker.auditagent.sdk.model.media;

public record TextSegment(
        String id,
        String text,
        Double startSeconds,
        Double endSeconds,
        String language
) {
}