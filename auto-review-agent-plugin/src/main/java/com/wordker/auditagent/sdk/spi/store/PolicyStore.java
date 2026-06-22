package com.wordker.auditagent.sdk.spi.store;

import com.wordker.auditagent.sdk.model.audit.AuditRequest;
import java.util.List;

public interface PolicyStore {
    List<String> retrieve(AuditRequest request, int limit);
}