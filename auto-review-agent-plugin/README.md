# AutoReviewAgent Core SDK / 核心 SDK

`auto-review-agent-plugin` is the embeddable core library. It contains the audit DTOs, runtime builder, default agents, provider abstractions, storage abstractions, and extension SPI.

`auto-review-agent-plugin` 是可嵌入的核心库，包含审核 DTO、运行时构建器、默认 Agent、Provider 抽象、存储抽象和扩展 SPI。

## Maven Dependency / Maven 依赖

Use this dependency after running `mvn clean install` in this repository, or after publishing the artifacts to a Maven repository.

在本仓库执行 `mvn clean install` 后，或产物发布到 Maven 仓库后，可以在业务项目中使用：

```xml
<dependency>
  <groupId>io.github.zhuangxin0306</groupId>
  <artifactId>auto-review-agent-plugin</artifactId>
  <version>1.1.0</version>
</dependency>
```

## Version / 版本信息

Current version: `1.1.0`

更新重点：

- Structured RAG retrieval traces and score fields.
- Attribute filters for `scene/category/riskType/language/severity/sourceType`.
- OpenAI-compatible embedding client.
- Vector index rebuild helper.
- Configurable vector rerank weights and candidate size.
- Hybrid multi-retriever recall with rerank debug metadata.
- 30-case RAG retrieval evaluation test.

## Minimal Usage / 最小调用

```java
ReviewAgentEngine engine = new ReviewAgentRuntimeBuilder()
        .modelOptions(new OpenAiCompatibleModelClient.Options()
                .apiKey(System.getenv("AUTO_REVIEW_AGENT_MODEL_API_KEY"))
                .baseUrl("https://api.deepseek.com"))
        .defaultModel("deepseek-chat")
        .build();

AuditResult result = engine.review(request);
```

## Safe Defaults / 安全默认行为

The default runtime enables media-signal, content-analysis, and cognitive-reasoning agents. If the model provider is unavailable or no API key is configured, the engine returns `NEEDS_REVIEW` and `HUMAN_REVIEW`.

默认运行时会启用媒体信号、内容分析和认知推理 Agent。如果模型服务不可用，或没有配置 API Key，引擎会返回 `NEEDS_REVIEW` 和 `HUMAN_REVIEW`。

For deterministic local rules or tests, disable model-backed agents and add a custom agent:

如果只需要确定性的本地规则或测试，可以关闭依赖模型的 Agent，并添加自定义 Agent：

```java
ReviewAgentEngine engine = new ReviewAgentRuntimeBuilder()
        .mediaSignalAgentEnabled(false)
        .contentAnalysisAgentEnabled(false)
        .cognitiveReasoningAgentEnabled(false)
        .agent(new KeywordRejectAgent())
        .build();
```

## Extension Points / 扩展点

```text
SpecializedAgent      Custom audit agent / 自定义审核 Agent
ModelClient           Custom LLM or gateway integration / 自定义大模型或模型网关
EmbeddingModelClient  Custom embedding model or gateway / 自定义向量模型或模型网关
ModerationTool        Media or text moderation provider / 媒体或文本审核工具
PolicyRetriever       Policy retrieval / 规则检索
PromptStore           Prompt source / Prompt 来源
AgentSkill            Reusable tool callable by agents / Agent 可调用工具
ReviewAgentPlugin     ServiceLoader extension package / ServiceLoader 扩展包
```

## RAG Retrieval / RAG 检索

The SDK provides reusable pieces for policy RAG:

SDK 提供以下规则 RAG 组件：

- `VectorStorePolicyRetriever`: embeds the audit query, retrieves candidates from a `VectorStore`, then reranks with semantic, keyword, metadata, and severity signals.
- `HybridPolicyRetriever`: combines multiple retrievers such as vector search and TF-IDF, merges duplicate policy ids, and writes rerank debug metadata.
- `InMemoryTfIdfPolicyRetriever`: local keyword/TF-IDF fallback for tests or hybrid recall.
- `OpenAiCompatibleEmbeddingModelClient`: real embedding provider for OpenAI-compatible `/embeddings` APIs.
- `VectorIndexRebuilder`: rebuilds vector records from `DocumentChunk` data.

### Vector Rerank Options / 向量重排参数

```java
VectorStorePolicyRetriever.Options options = new VectorStorePolicyRetriever.Options()
        .candidateMultiplier(10)
        .minCandidateK(30)
        .semanticWeight(0.55)
        .keywordWeight(0.25)
        .metadataWeight(0.15)
        .highSeverityBoost(0.05);

PolicyRetriever retriever = new VectorStorePolicyRetriever(
        vectorStore,
        embeddingModelClient,
        "text-embedding-3-small",
        "policy-vector",
        options);
```

`candidateK` is calculated as:

```text
max(topK * candidateMultiplier, minCandidateK)
```

### Hybrid Retrieval / 多路召回

```java
PolicyRetriever vectorRetriever = new VectorStorePolicyRetriever(
        vectorStore, embeddingClient, "text-embedding-3-small");
PolicyRetriever tfidfRetriever = new InMemoryTfIdfPolicyRetriever(documentStore);

PolicyRetriever hybridRetriever = new HybridPolicyRetriever(
        List.of(vectorRetriever, tfidfRetriever),
        new HybridPolicyRetriever.Options()
                .candidateMultiplier(10)
                .minCandidateK(30));
```

Each returned `RetrievedPolicy` keeps structured retrieval fields:

```text
query, topK, candidateK, sourceId, score, semanticScore,
keywordScore, filter, latencyMillis, retrieverName
```

The metadata also includes `rerankDebug`, `hybridSources`, and source scores when hybrid retrieval is used.

### Attributes And Filters / 属性过滤

`VectorStore.VectorSearchRequest.attributes` and `PolicyRetrievalRequest.attributes` support these standard filters:

```text
scene, category, riskType, language, severity, sourceType
```

`PgVectorStore` filters `sourceType` from the `source_type` column and the other fields from `metadata_json`. `MilvusVectorStore` stores these fields as scalar columns for filtering. Existing Milvus collections created before this schema change should be migrated or rebuilt.

### Rebuild Vectors / 重建向量

Use `VectorIndexRebuilder` after changing the embedding model, dimensions, policy text, examples, or tags:

```java
EmbeddingModelClient embeddingClient = new OpenAiCompatibleEmbeddingModelClient(
        new OpenAiCompatibleEmbeddingModelClient.Options()
                .apiKey(System.getenv("AUTO_REVIEW_AGENT_EMBEDDING_API_KEY"))
                .baseUrl("https://api.openai.com/v1")
                .model("text-embedding-3-small"));

int rebuilt = new VectorIndexRebuilder(
        vectorStore,
        embeddingClient,
        "text-embedding-3-small")
        .rebuild(policyChunks);
```

### Evaluation / 评估

`RagRetrievalEvaluationTest` contains a 30-case fixed evaluation set and checks:

```text
hit@1, hit@3, recall@6, mrr
```

Use this pattern for business data: each evaluation case should include the query, filter attributes, and expected policy ids.

## ServiceLoader Plugin / ServiceLoader 插件

Implement `ReviewAgentPlugin`, then register the implementation class in:

实现 `ReviewAgentPlugin`，然后在以下文件中注册实现类：

```text
src/main/resources/META-INF/services/com.wordker.auditagent.sdk.spi.engine.ReviewAgentPlugin
```

Example file content:

文件内容示例：

```text
com.example.audit.BusinessReviewPlugin
```

## Build This Module / 构建本模块

```bash
mvn -pl auto-review-agent-plugin -am clean package
```
