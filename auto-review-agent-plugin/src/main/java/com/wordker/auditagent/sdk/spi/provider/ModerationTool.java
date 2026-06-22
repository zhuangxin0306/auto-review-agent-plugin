package com.wordker.auditagent.sdk.spi.provider;

import com.wordker.auditagent.sdk.model.audit.AuditRequest;
import com.wordker.auditagent.sdk.model.risk.ModerationSignal;
import java.util.List;

public interface ModerationTool {
    String name();
    List<ModerationSignal> inspect(AuditRequest request);
}