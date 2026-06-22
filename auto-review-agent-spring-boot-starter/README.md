# AutoReviewAgent Spring Boot Starter / Spring Boot 启动器

`auto-review-agent-spring-boot-starter` provides Spring Boot 3 auto-configuration for the core SDK.

`auto-review-agent-spring-boot-starter` 为核心 SDK 提供 Spring Boot 3 自动装配能力。

## Install / 安装

```xml
<dependency>
  <groupId>io.github.zhuangxin0306</groupId>
  <artifactId>auto-review-agent-spring-boot-starter</artifactId>
  <version>1.0.0</version>
</dependency>
```

## Auto-configured Beans / 自动装配 Bean

- `ReviewAgentEngine`
- `ModelClient`
- `PolicyRetriever`
- `PromptStore`
- `ModerationTool`
- `SkillRegistry`
- `SkillExecutor`
- Default media, content-analysis, and cognitive agents / 默认媒体信号、内容分析和认知推理 Agent

User-defined beans of the same type are respected through `@ConditionalOnMissingBean`.

如果业务系统已经声明了同类型 Bean，自动装配会通过 `@ConditionalOnMissingBean` 自动让出。

## Configuration / 配置

```yaml
auto-review-agent:
  enabled: true
  default-model: deepseek-chat
  model:
    api-key: ${AUTO_REVIEW_AGENT_MODEL_API_KEY:}
    base-url: https://api.deepseek.com
    timeout-seconds: 90
  agents:
    media-signal:
      enabled: true
    content-analysis:
      enabled: true
    cognitive:
      enabled: true
  engine:
    conditional-routing-enabled: true
    parallel-execution-enabled: true
    voting-enabled: true
    reflection-enabled: true
    schema-validation-enabled: true
```

Disable model-backed agents for deterministic local-only review:

如果只需要确定性的本地审核规则，可以关闭依赖模型的 Agent：

```yaml
auto-review-agent:
  agents:
    content-analysis:
      enabled: false
    cognitive:
      enabled: false
```

## Usage / 使用

```java
import com.wordker.auditagent.sdk.model.audit.AuditRequest;
import com.wordker.auditagent.sdk.model.audit.AuditResult;
import com.wordker.auditagent.sdk.spi.engine.ReviewAgentEngine;

public class ReviewService {
    private final ReviewAgentEngine reviewAgentEngine;

    public ReviewService(ReviewAgentEngine reviewAgentEngine) {
        this.reviewAgentEngine = reviewAgentEngine;
    }

    public AuditResult review(AuditRequest request) {
        return reviewAgentEngine.review(request);
    }
}
```
