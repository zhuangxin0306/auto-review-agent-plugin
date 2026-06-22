package com.wordker.auditagent.sdk.spi.business;

import com.wordker.auditagent.sdk.model.audit.AuditRequest;
import com.wordker.auditagent.sdk.model.audit.AuditResult;

public interface BusinessStatusMapper {
    BusinessStatusMapping map(AuditRequest request, AuditResult result);
}