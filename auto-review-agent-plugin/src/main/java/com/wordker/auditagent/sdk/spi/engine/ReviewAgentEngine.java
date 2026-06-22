package com.wordker.auditagent.sdk.spi.engine;

import com.wordker.auditagent.sdk.model.audit.AuditRequest;
import com.wordker.auditagent.sdk.model.audit.AuditResult;

public interface ReviewAgentEngine {
    AuditResult review(AuditRequest request);
}