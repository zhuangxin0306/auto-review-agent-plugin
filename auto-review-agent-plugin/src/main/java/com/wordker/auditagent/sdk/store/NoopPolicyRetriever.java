package com.wordker.auditagent.sdk.store;

import com.wordker.auditagent.sdk.spi.store.PolicyRetriever;
import java.util.List;

public class NoopPolicyRetriever implements PolicyRetriever {
    @Override
    public List<RetrievedPolicy> retrieve(PolicyRetrievalRequest request) {
        return List.of();
    }
}
