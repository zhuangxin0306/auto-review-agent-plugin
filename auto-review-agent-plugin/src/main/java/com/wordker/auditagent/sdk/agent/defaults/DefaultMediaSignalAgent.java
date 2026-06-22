package com.wordker.auditagent.sdk.agent.defaults;

import com.wordker.auditagent.sdk.model.risk.ModerationSignal;
import com.wordker.auditagent.sdk.spi.context.AgentContext;
import com.wordker.auditagent.sdk.spi.engine.AgentFailurePolicy;
import com.wordker.auditagent.sdk.spi.engine.SpecializedAgent;
import com.wordker.auditagent.sdk.spi.provider.ModerationTool;
import java.util.List;

public class DefaultMediaSignalAgent implements SpecializedAgent {
    private final ModerationTool moderationTool;

    public DefaultMediaSignalAgent(ModerationTool moderationTool) {
        this.moderationTool = moderationTool;
    }

    @Override
    public String name() {
        return "MediaSignalAgent";
    }

    @Override
    public int order() {
        return 10;
    }

    @Override
    public boolean supports(AgentContext context) {
        if (context.request().media() == null) {
            return false;
        }
        var media = context.request().media();
        return hasText(media.videoUrl())
                || hasText(media.audioUrl())
                || !media.frameUrls().isEmpty()
                || !media.imageUrls().isEmpty();
    }

    @Override
    public AgentFailurePolicy failurePolicy() {
        return AgentFailurePolicy.CONTINUE;
    }

    @Override
    public void process(AgentContext context) {
        if (moderationTool == null) {
            return;
        }
        try {
            List<ModerationSignal> signals = moderationTool.inspect(context.request());
            context.moderationSignals().addAll(signals);
        } catch (Exception e) {
            context.moderationSignals().add(
                    ModerationSignal.needsReview(name(), "media moderation failed: " + e.getMessage()));
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
