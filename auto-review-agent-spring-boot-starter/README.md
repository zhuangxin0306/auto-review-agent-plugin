# AutoReviewAgent Spring Boot Starter / Spring Boot 启动器

`auto-review-agent-spring-boot-starter` provides Spring Boot 3 auto-configuration for the core SDK.

`auto-review-agent-spring-boot-starter` 为核心 SDK 提供 Spring Boot 3 自动装配。

## Maven Dependency / Maven 依赖

Use this dependency after running `mvn clean install` in this repository, or after publishing the artifacts to a Maven repository.

在本仓库执行 `mvn clean install` 后，或产物发布到 Maven 仓库后，可以在业务项目中使用：

```xml
<dependency>
  <groupId>io.github.zhuangxin0306</groupId>
  <artifactId>auto-review-agent-spring-boot-starter</artifactId>
  <version>1.1.0</version>
</dependency>
```

## Version / 版本信息

Current version: `1.1.0`

This version adds Spring Boot embedding configuration and RAG retrieval integration examples.

本版本新增 Spring Boot embedding 配置和 RAG 检索接入示例。

## Auto-configured Beans / 自动装配 Bean

- `ReviewAgentEngine`
- `ModelClient`
- `EmbeddingModelClient`
- `PolicyRetriever`
- `PromptStore`
- `ModerationTool`
- `SkillRegistry`
- `SkillExecutor`
- Default media, content-analysis, and cognitive agents / 默认媒体信号、内容分析和认知推理 Agent

User-defined beans of the same type are respected through `@ConditionalOnMissingBean`.

如果业务系统已经声明同类型 Bean，自动装配会通过 `@ConditionalOnMissingBean` 让出。

## Configuration / 配置

```yaml
auto-review-agent:
  enabled: true
  default-model: deepseek-chat
  model:
    api-key: ${AUTO_REVIEW_AGENT_MODEL_API_KEY:}
    base-url: https://api.deepseek.com
    timeout-seconds: 90
  embedding:
    provider: hashing
    api-key: ""
    base-url: https://api.openai.com/v1
    model: text-embedding-3-small
    timeout-seconds: 60
  agents:
    media-signal:
      enabled: true
    content-analysis:
      enabled: true
    cognitive:
      enabled: true
```

Embedding configuration:

向量模型配置：

- `provider: hashing` uses the deterministic local `HashingEmbeddingModelClient`; it is suitable for tests and offline demos.
- `provider: openai-compatible` creates `OpenAiCompatibleEmbeddingModelClient` and calls `${base-url}/embeddings`.
- If `embedding.api-key` is set, the starter also chooses the OpenAI-compatible embedding client automatically.

Production RAG example:

生产 RAG 示例：

```yaml
auto-review-agent:
  embedding:
    provider: openai-compatible
    api-key: ${AUTO_REVIEW_AGENT_EMBEDDING_API_KEY:}
    base-url: https://api.openai.com/v1
    model: text-embedding-3-small
```

To use vector or hybrid RAG in Spring Boot, provide your own `PolicyRetriever` bean. The starter will merge it with plugin default policies when present:

如需在 Spring Boot 中使用向量或多路 RAG，请声明自己的 `PolicyRetriever` Bean。starter 会自动接入该 Bean，并在存在插件默认规则时一起合并。

```java
@Bean
PolicyRetriever policyRetriever(VectorStore vectorStore,
                                DocumentStore documentStore,
                                EmbeddingModelClient embeddingClient) {
    PolicyRetriever vector = new VectorStorePolicyRetriever(
            vectorStore,
            embeddingClient,
            "text-embedding-3-small",
            "policy-vector",
            new VectorStorePolicyRetriever.Options()
                    .candidateMultiplier(10)
                    .minCandidateK(30)
                    .semanticWeight(0.55)
                    .keywordWeight(0.25)
                    .metadataWeight(0.15)
                    .highSeverityBoost(0.05));

    PolicyRetriever tfidf = new InMemoryTfIdfPolicyRetriever(documentStore);

    return new HybridPolicyRetriever(
            List.of(vector, tfidf),
            new HybridPolicyRetriever.Options()
                    .candidateMultiplier(10)
                    .minCandidateK(30));
}
```

Disable model-backed agents for deterministic local review:

如果只需要确定性的本地审核，可以关闭依赖模型的 Agent：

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
