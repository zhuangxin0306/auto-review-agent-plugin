package com.wordker.auditagent.sdk.engine.content;

import com.wordker.auditagent.sdk.engine.runtime.ReviewEngineOptions;
import com.wordker.auditagent.sdk.model.audit.AuditArtifact;
import com.wordker.auditagent.sdk.model.media.TextSegment;
import com.wordker.auditagent.sdk.spi.context.AgentContext;
import com.wordker.auditagent.sdk.spi.skill.SkillResult;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;

public class DefaultAuditInputPreprocessor implements AuditInputPreprocessor {
    public static final String SUMMARY_SKILL_ID = "content.summary";
    private static final String SOURCE = "AuditInputPreprocessor";

    @Override
    public void prepare(AgentContext context, ReviewEngineOptions options) {
        if (context == null || context.request() == null) {
            return;
        }
        ReviewEngineOptions effectiveOptions = options != null ? options : new ReviewEngineOptions();
        List<TextSegment> originalSegments = context.request().textSegments();
        List<AuditContentChunk> chunks = chunk(originalSegments, effectiveOptions);
        int originalChars = originalSegments.stream()
                .map(TextSegment::text)
                .filter(Objects::nonNull)
                .mapToInt(String::length)
                .sum();
        if (chunks.isEmpty()) {
            context.setPreparedContent(PreparedAuditContent.empty());
            return;
        }

        boolean condensed = effectiveOptions.isLongContentProcessingEnabled()
                && (originalChars > effectiveOptions.longContentMaxPromptChars()
                || chunks.size() > effectiveOptions.longContentMaxPromptChunks());
        List<AuditContentChunk> sampledChunks = condensed
                ? sample(chunks, effectiveOptions.longContentMaxPromptChunks())
                : chunks;
        String summary = condensed ? summarize(context, sampledChunks, effectiveOptions) : "";
        List<TextSegment> promptSegments = condensed
                ? condensedPromptSegments(summary, sampledChunks, effectiveOptions)
                : originalSegments;
        if (effectiveOptions.isLongContentProcessingEnabled()) {
            promptSegments = fitPromptBudget(promptSegments, effectiveOptions.longContentMaxPromptChars());
        }
        String retrievalQuery = retrievalQuery(context, summary, sampledChunks, effectiveOptions);
        int promptChars = promptSegments.stream()
                .map(TextSegment::text)
                .filter(Objects::nonNull)
                .mapToInt(String::length)
                .sum();

        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("condensed", condensed);
        attributes.put("originalSegmentCount", originalSegments.size());
        attributes.put("originalCharCount", originalChars);
        attributes.put("chunkCount", chunks.size());
        attributes.put("sampledChunkCount", sampledChunks.size());
        attributes.put("promptCharCount", promptChars);
        attributes.put("chunkSizeChars", effectiveOptions.longContentChunkSizeChars());
        attributes.put("chunkOverlapChars", effectiveOptions.longContentChunkOverlapChars());

        PreparedAuditContent preparedContent = new PreparedAuditContent(
                chunks,
                sampledChunks,
                promptSegments,
                summary,
                retrievalQuery,
                condensed,
                originalSegments.size(),
                originalChars,
                promptChars,
                attributes);
        context.setPreparedContent(preparedContent);
        context.metadata().put(PreparedAuditContent.CONTEXT_KEY, attributes);
        context.artifacts().add(AuditArtifact.of(
                "CONTENT_PREPARATION",
                SOURCE,
                condensed ? "Long content prepared" : "Content prepared",
                condensed
                        ? "Input was chunked, sampled, and condensed before model reasoning."
                        : "Input was prepared without condensation.",
                attributes,
                attributes));
    }

    private List<AuditContentChunk> chunk(List<TextSegment> segments, ReviewEngineOptions options) {
        int chunkSize = Math.max(500, options.longContentChunkSizeChars());
        int overlap = Math.max(0, Math.min(options.longContentChunkOverlapChars(), chunkSize / 2));
        List<AuditContentChunk> chunks = new ArrayList<>();
        int index = 0;
        for (TextSegment segment : segments) {
            String text = segment.text() != null ? segment.text() : "";
            if (text.isBlank()) {
                continue;
            }
            if (text.length() <= chunkSize) {
                chunks.add(new AuditContentChunk(chunkId(segment.id(), index), segment.id(), index,
                        0, text.length(), text, segment.language(), Map.of("strategy", "whole-segment")));
                index++;
                continue;
            }
            int start = 0;
            while (start < text.length()) {
                int end = Math.min(text.length(), start + chunkSize);
                chunks.add(new AuditContentChunk(chunkId(segment.id(), index), segment.id(), index,
                        start, end, text.substring(start, end), segment.language(), Map.of("strategy", "split")));
                index++;
                if (end >= text.length()) {
                    break;
                }
                start = Math.max(end - overlap, start + 1);
            }
        }
        return chunks;
    }

    private String chunkId(String segmentId, int index) {
        String prefix = segmentId != null && !segmentId.isBlank() ? segmentId : "segment";
        return prefix + "#chunk-" + index;
    }

    private List<AuditContentChunk> sample(List<AuditContentChunk> chunks, int limit) {
        int max = Math.max(1, limit);
        if (chunks.size() <= max) {
            return chunks;
        }
        Map<Integer, AuditContentChunk> selected = new LinkedHashMap<>();
        selected.put(0, chunks.get(0));
        selected.put(chunks.size() - 1, chunks.get(chunks.size() - 1));
        if (max > 2) {
            double step = (double) (chunks.size() - 1) / (double) (max - 1);
            for (int i = 1; i < max - 1; i++) {
                int index = Math.min(chunks.size() - 1, Math.max(0, (int) Math.round(i * step)));
                selected.put(index, chunks.get(index));
            }
        }
        return new ArrayList<>(selected.values());
    }

    private String summarize(AgentContext context, List<AuditContentChunk> sampledChunks, ReviewEngineOptions options) {
        SkillResult skillResult = context.skillExecutor().execute(SUMMARY_SKILL_ID, context, Map.of(
                "chunks", sampledChunks,
                "maxSummaryChars", options.longContentMaxSummaryChars()));
        if (skillResult.isSuccess()) {
            Object summary = skillResult.output().get("summary");
            if (summary instanceof String text && !text.isBlank()) {
                return limit(text, options.longContentMaxSummaryChars());
            }
        }
        return extractiveSummary(sampledChunks, options.longContentMaxSummaryChars());
    }

    private String extractiveSummary(List<AuditContentChunk> sampledChunks, int maxSummaryChars) {
        StringJoiner joiner = new StringJoiner("\n");
        joiner.add("Extractive long-content summary based on sampled chunks.");
        for (AuditContentChunk chunk : sampledChunks) {
            joiner.add("[" + chunk.id() + ", chars " + chunk.startOffset() + "-" + chunk.endOffset() + "] "
                    + limit(singleLine(chunk.text()), Math.max(200, maxSummaryChars / Math.max(1, sampledChunks.size()))));
        }
        return limit(joiner.toString(), maxSummaryChars);
    }

    private List<TextSegment> condensedPromptSegments(String summary, List<AuditContentChunk> sampledChunks,
                                                      ReviewEngineOptions options) {
        List<TextSegment> segments = new ArrayList<>();
        if (summary != null && !summary.isBlank()) {
            segments.add(new TextSegment("prepared-summary", summary, null, null, null));
        }
        int perChunkLimit = Math.max(300, options.longContentMaxPromptChars() / Math.max(1, sampledChunks.size() + 1));
        for (AuditContentChunk chunk : sampledChunks) {
            String text = "[" + chunk.id() + ", source=" + chunk.sourceSegmentId()
                    + ", chars=" + chunk.startOffset() + "-" + chunk.endOffset() + "]\n"
                    + limit(chunk.text(), perChunkLimit);
            segments.add(new TextSegment(chunk.id(), text, null, null, chunk.language()));
        }
        return segments;
    }

    private List<TextSegment> fitPromptBudget(List<TextSegment> segments, int maxPromptChars) {
        int budget = Math.max(1000, maxPromptChars);
        int used = 0;
        List<TextSegment> fitted = new ArrayList<>();
        for (TextSegment segment : segments) {
            String text = segment.text() != null ? segment.text() : "";
            int remaining = budget - used;
            if (remaining <= 0) {
                break;
            }
            String fittedText = text.length() > remaining ? limit(text, remaining) : text;
            fitted.add(new TextSegment(segment.id(), fittedText, segment.startSeconds(), segment.endSeconds(), segment.language()));
            used += fittedText.length();
        }
        return fitted;
    }

    private String retrievalQuery(AgentContext context, String summary, List<AuditContentChunk> sampledChunks,
                                  ReviewEngineOptions options) {
        StringJoiner joiner = new StringJoiner("\n");
        if (context.request().subject() != null) {
            joiner.add(Objects.toString(context.request().subject().title(), ""));
            joiner.add(Objects.toString(context.request().subject().description(), ""));
        }
        if (summary != null && !summary.isBlank()) {
            joiner.add(summary);
        }
        for (AuditContentChunk chunk : sampledChunks) {
            joiner.add(limit(chunk.text(), 600));
        }
        return limit(joiner.toString(), options.longContentMaxRetrievalQueryChars());
    }

    private String limit(String value, int maxChars) {
        if (value == null) {
            return "";
        }
        int limit = Math.max(0, maxChars);
        if (value.length() <= limit) {
            return value;
        }
        if (limit <= 20) {
            return value.substring(0, limit);
        }
        return value.substring(0, limit - 14) + "\n[truncated]";
    }

    private String singleLine(String value) {
        return value == null ? "" : value.replaceAll("\\s+", " ").trim();
    }
}
