package com.wordker.auditagent.sdk.engine.runtime;

import com.wordker.auditagent.sdk.model.audit.AuditResult;
import java.util.List;

public interface AuditResultValidator {
    List<String> validate(AuditResult result);
}
