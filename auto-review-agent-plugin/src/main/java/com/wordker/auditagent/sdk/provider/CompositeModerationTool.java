package com.wordker.auditagent.sdk.provider;

import com.wordker.auditagent.sdk.model.audit.AuditRequest;
import com.wordker.auditagent.sdk.model.risk.ModerationSignal;
import com.wordker.auditagent.sdk.spi.provider.ModerationTool;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CompositeModerationTool implements ModerationTool {
    private final List<ModerationTool> tools;

    public CompositeModerationTool(List<ModerationTool> tools) {
        Map<String, ModerationTool> indexed = new LinkedHashMap<>();
        if (tools != null) {
            for (ModerationTool tool : tools) {
                if (tool != null && tool != this && tool.name() != null && !tool.name().isBlank()) {
                    indexed.putIfAbsent(tool.name(), tool);
                }
            }
        }
        this.tools = List.copyOf(indexed.values());
    }

    @Override
    public String name() {
        return "CompositeModerationTool";
    }

    @Override
    public List<ModerationSignal> inspect(AuditRequest request) {
        List<ModerationSignal> signals = new ArrayList<>();
        for (ModerationTool tool : tools) {
            try {
                List<ModerationSignal> inspected = tool.inspect(request);
                if (inspected != null) {
                    signals.addAll(inspected);
                }
            } catch (Exception e) {
                signals.add(ModerationSignal.needsReview(
                        tool.name(),
                        "moderation tool failed: " + e.getMessage()));
            }
        }
        return signals;
    }

    public List<ModerationTool> tools() {
        return tools;
    }
}
