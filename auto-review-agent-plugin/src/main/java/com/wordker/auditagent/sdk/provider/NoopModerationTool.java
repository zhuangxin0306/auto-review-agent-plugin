package com.wordker.auditagent.sdk.provider;

import com.wordker.auditagent.sdk.model.audit.AuditRequest;
import com.wordker.auditagent.sdk.model.risk.ModerationSignal;
import com.wordker.auditagent.sdk.spi.provider.ModerationTool;
import java.util.List;

public class NoopModerationTool implements ModerationTool {
    @Override
    public String name() {
        return "NoopModerationTool";
    }

    @Override
    public List<ModerationSignal> inspect(AuditRequest request) {
        return List.of();
    }
}
