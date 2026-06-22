package com.wordker.auditagent.starter.autoconfigure;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.wordker.auditagent.sdk.spi.engine.ReviewAgentEngine;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ReviewAgentEngineAutoConfigurationTest {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ReviewAgentEngineAutoConfiguration.class));

    @Test
    void createsReviewAgentEngineByDefault() {
        contextRunner
                .withPropertyValues(
                        "auto-review-agent.model.api-key=test-key",
                        "auto-review-agent.agents.content-analysis.enabled=false",
                        "auto-review-agent.agents.cognitive.enabled=false")
                .run(context -> assertTrue(context.getBean(ReviewAgentEngine.class) != null));
    }

    @Test
    void backsOffWhenDisabled() {
        contextRunner
                .withPropertyValues("auto-review-agent.enabled=false")
                .run(context -> assertTrue(context.getBeansOfType(ReviewAgentEngine.class).isEmpty()));
    }
}
