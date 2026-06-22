package com.wordker.auditagent.sdk.spi.engine;

import com.wordker.auditagent.sdk.spi.context.AgentContext;

public interface SpecializedAgent {
    String name();
    int order();
    void process(AgentContext context);

    default boolean supports(AgentContext context) {
        return true;
    }

    default String routeGroup() {
        return String.valueOf(order());
    }

    default boolean parallelizable() {
        return false;
    }

    default AgentFailurePolicy failurePolicy() {
        return AgentFailurePolicy.FAIL_REVIEW;
    }

    default boolean participatesInVote() {
        return false;
    }
}
