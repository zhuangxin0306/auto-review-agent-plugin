# AutoReviewAgent / 自动审核 Agent

AutoReviewAgent is a Java 17 SDK for building content review workflows with multiple review agents, pluggable model providers, policy retrieval, prompt stores, and optional HTTP access.

AutoReviewAgent 是一个 Java 17 内容审核 SDK，用于构建多 Agent 审核流程，支持可插拔模型服务、规则检索、Prompt 存储，并提供可选 HTTP 接入方式。

> Status: source release. Maven artifacts are not published to Maven Central yet. To use the Maven coordinates locally, run `mvn clean install` first.
>
> 状态：源码发布版。当前 Maven 产物尚未发布到 Maven Central。如需在本机通过 Maven 坐标引用，请先执行 `mvn clean install`。

## Version / 版本信息

Current version: `1.1.0`

当前版本：`1.1.0`

This release focuses on RAG policy retrieval quality and observability:

本版本重点升级 RAG 规则检索质量和可观测性：

- Added structured retrieval traces: query, topK, candidateK, sourceId, score, semanticScore, keywordScore, filter, latency, and retriever name.
- Added standard attribute filtering for vector retrieval: `scene`, `category`, `riskType`, `language`, `severity`, and `sourceType`.
- Added OpenAI-compatible embedding support and vector index rebuild helper.
- Added configurable vector rerank weights and candidate sizing.
- Added hybrid retrieval for vector + TF-IDF + custom retriever fusion.
- Added a 30-case RAG evaluation test set with `hit@1`, `hit@3`, `recall@6`, and `mrr`.

## Documentation / 文档

- Detailed Chinese guide / 中文详细教程: [docs/INSTALLATION.zh-CN.md](docs/INSTALLATION.zh-CN.md)
- Core SDK / 核心 SDK: [auto-review-agent-plugin/README.md](auto-review-agent-plugin/README.md)
- Spring Boot Starter / Spring Boot 启动器: [auto-review-agent-spring-boot-starter/README.md](auto-review-agent-spring-boot-starter/README.md)
- Adapter Server / HTTP 适配服务: [auto-review-agent-adapter-server/README.md](auto-review-agent-adapter-server/README.md)

## Modules / 模块

```text
auto-review-agent-plugin/
  Core SDK, DTOs, runtime builder, default agents, providers, stores, and extension SPI.
  核心 SDK、DTO、运行时构建器、默认 Agent、Provider、Store 和扩展 SPI。

auto-review-agent-spring-boot-starter/
  Spring Boot 3 auto-configuration for the core SDK.
  Spring Boot 3 自动装配模块。

auto-review-agent-adapter-server/
  Standalone HTTP and CLI adapter for non-JVM systems.
  面向非 JVM 系统的独立 HTTP/CLI 适配服务。
```

## Requirements / 环境要求

- Java 17+
- Maven 3.9+
- An OpenAI-compatible chat completion service for model-backed review decisions
- Optional: an OpenAI-compatible embeddings service for production RAG policy retrieval
- 如需真实 AI 审核结果，需要可兼容 OpenAI Chat Completions 的模型服务
- 如需生产级 RAG 规则检索，建议配置可兼容 OpenAI Embeddings 的向量模型服务

If the model API key is missing or the model provider is unavailable, the engine fails closed and returns a manual-review result.

如果缺少模型 API Key，或模型服务不可用，引擎会按安全优先策略降级为人工审核结果。

## Build / 构建

```bash
mvn clean package
```

Run tests:

运行测试：

```bash
mvn test
```

Install artifacts into the local Maven repository:

安装到本机 Maven 仓库：

```bash
mvn clean install
```

Build outputs:

构建产物：

```text
auto-review-agent-plugin/target/auto-review-agent-plugin-1.1.0.jar
auto-review-agent-spring-boot-starter/target/auto-review-agent-spring-boot-starter-1.1.0.jar
auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.1.0.jar
```

## Maven Coordinates / Maven 坐标

Use these coordinates after installing locally or publishing the artifacts to a Maven repository.

本机执行 `mvn clean install` 后，或发布到 Maven 仓库后，可以在业务项目中使用以下坐标。

Core SDK:

核心 SDK：

```xml
<dependency>
  <groupId>io.github.zhuangxin0306</groupId>
  <artifactId>auto-review-agent-plugin</artifactId>
  <version>1.1.0</version>
</dependency>
```

Spring Boot Starter:

Spring Boot 启动器：

```xml
<dependency>
  <groupId>io.github.zhuangxin0306</groupId>
  <artifactId>auto-review-agent-spring-boot-starter</artifactId>
  <version>1.1.0</version>
</dependency>
```

## Quick Usage / 快速使用

```java
import com.wordker.auditagent.sdk.engine.runtime.ReviewAgentRuntimeBuilder;
import com.wordker.auditagent.sdk.model.audit.AuditResult;
import com.wordker.auditagent.sdk.provider.OpenAiCompatibleModelClient;
import com.wordker.auditagent.sdk.spi.engine.ReviewAgentEngine;

OpenAiCompatibleModelClient.Options modelOptions = new OpenAiCompatibleModelClient.Options()
        .apiKey(System.getenv("AUTO_REVIEW_AGENT_MODEL_API_KEY"))
        .baseUrl("https://api.deepseek.com");

ReviewAgentEngine engine = new ReviewAgentRuntimeBuilder()
        .modelOptions(modelOptions)
        .defaultModel("deepseek-chat")
        .build();

AuditResult result = engine.review(request);
```

## RAG Policy Retrieval / RAG 规则检索

The core SDK now includes a production-oriented RAG retrieval path for policy matching:

核心 SDK 已内置面向规则命中的 RAG 检索能力：

- `VectorStorePolicyRetriever`: vector search with configurable candidate size and rerank weights.
- `HybridPolicyRetriever`: merges vector, TF-IDF, plugin, or custom retrievers, deduplicates by policy id, and reranks candidates.
- `OpenAiCompatibleEmbeddingModelClient`: calls OpenAI-compatible `/embeddings` APIs for real semantic vectors.
- `VectorIndexRebuilder`: rebuilds vector records from `DocumentChunk` policy data after changing embedding models or policy text.
- Structured retrieval traces are preserved in `RetrievedPolicy` and `AuditResult.metadata["retrievalTraces"]`.

Supported vector stores:

```text
InMemoryVectorStore   Local tests and small offline demos
PgVectorStore         PostgreSQL + pgvector, HNSW cosine index
MilvusVectorStore     Milvus collection with scalar filters
```

RAG filters currently support:

```text
scene, category, riskType, language, severity, sourceType
```

For Spring Boot, enable a real embedding provider with:

```yaml
auto-review-agent:
  embedding:
    provider: openai-compatible
    api-key: ${AUTO_REVIEW_AGENT_EMBEDDING_API_KEY:}
    base-url: https://api.openai.com/v1
    model: text-embedding-3-small
    timeout-seconds: 60
```

When the embedding model, dimensions, or policy text changes, rebuild the vector index before relying on RAG results.

当 embedding 模型、向量维度或规则文本变化时，需要重新生成并写入向量库。

## Adapter Server / 适配服务

```bash
mvn -pl auto-review-agent-adapter-server -am clean package
java -jar auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.1.0.jar serve
```

Default endpoints:

默认接口：

```text
GET  /health
POST /api/review
POST /review
```

Important environment variables:

关键环境变量：

```text
AUTO_REVIEW_AGENT_HOST=0.0.0.0
AUTO_REVIEW_AGENT_PORT=18080
AUTO_REVIEW_AGENT_DEFAULT_MODEL=deepseek-chat
AUTO_REVIEW_AGENT_MODEL_API_KEY=
AUTO_REVIEW_AGENT_MODEL_BASE_URL=https://api.deepseek.com
AUTO_REVIEW_AGENT_SERVICE_LOADER_ENABLED=true
```

## Result Contract / 结果契约

```text
decision:          APPROVED | REJECTED | NEEDS_REVIEW
riskLevel:         LOW | MEDIUM | HIGH | UNKNOWN
recommendedAction: ALLOW | BLOCK | HUMAN_REVIEW
```

Recommended business mapping:

推荐业务映射：

```text
APPROVED      -> publish or allow / 发布或放行
REJECTED      -> reject, block, or remove / 拒绝、拦截或下架
NEEDS_REVIEW  -> manual review / 人工审核
```

## Extension Points / 扩展点

- `SpecializedAgent`: custom review step / 自定义审核步骤
- `ModelClient`: custom LLM or gateway integration / 自定义大模型或模型网关
- `ModerationTool`: media or text moderation provider / 媒体或文本审核工具
- `PolicyRetriever`: tenant or scenario policy retrieval / 租户或场景规则检索
- `PromptStore`: prompt source / Prompt 来源
- `AgentSkill`: reusable tool callable by agents / Agent 可调用工具
- `ReviewAgentPlugin`: ServiceLoader extension package / ServiceLoader 扩展包

## License / 许可证

Apache License 2.0.
