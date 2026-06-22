# AutoReviewAgent 安装与使用教程

本文档说明如何从源码构建、安装到本机 Maven 仓库、在 Java 或 Spring Boot 项目中引用，以及如何以 HTTP/CLI 方式运行适配服务。

当前仓库是源码发布版，Maven 产物尚未发布到 Maven Central。直接复制 `<dependency>` 到其他项目之前，需要先在本仓库执行 `mvn clean install`，或将产物发布到你自己的 Maven 仓库。

当前版本：`1.1.0`

本次更新重点：

- RAG 规则检索结构化 Trace。
- 向量检索 attributes 标准过滤。
- OpenAI-compatible embedding 客户端。
- 向量索引重建工具。
- 可配置 candidateK 和重排权重。
- Hybrid 多路召回与 rerank debug 信息。
- 30 条固定 RAG 评估案例和 hit@1、hit@3、recall@6、mrr 指标。

## 1. 环境要求

- Java 17 或更高版本
- Maven 3.9 或更高版本
- 如需真实 AI 审核结果，需要 OpenAI-compatible 模型服务和 API Key

检查环境：

```bash
java -version
mvn -version
```

## 2. 获取源码

```bash
git clone https://github.com/zhuangxin0306/auto-review-agent-plugin.git
cd auto-review-agent-plugin
```

项目结构：

```text
pom.xml
README.md
auto-review-agent-plugin/
auto-review-agent-spring-boot-starter/
auto-review-agent-adapter-server/
docs/
```

## 3. 构建与测试

构建全部模块：

```bash
mvn clean package
```

运行测试：

```bash
mvn test
```

构建指定模块：

```bash
mvn -pl auto-review-agent-plugin -am clean package
mvn -pl auto-review-agent-spring-boot-starter -am clean package
mvn -pl auto-review-agent-adapter-server -am clean package
```

构建产物：

```text
auto-review-agent-plugin/target/auto-review-agent-plugin-1.1.0.jar
auto-review-agent-spring-boot-starter/target/auto-review-agent-spring-boot-starter-1.1.0.jar
auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.1.0.jar
```

## 4. 安装到本机 Maven 仓库

如果你想在本机其他 Maven 项目中通过坐标引用本库，请先执行：

```bash
mvn clean install
```

安装后，产物会进入本机 Maven 仓库，例如：

```text
~/.m2/repository/io/github/zhuangxin0306/
```

`<dependency>` 不是安装命令，它只是业务项目 `pom.xml` 中的依赖声明。

## 5. 普通 Java 项目接入核心 SDK

适用场景：

- 业务项目是 Java、Kotlin 或 Scala。
- 审核引擎与业务系统运行在同一个 JVM 进程内。
- 需要自定义 Agent、模型客户端、规则检索或 Prompt 来源。

业务项目 `pom.xml`：

```xml
<dependency>
  <groupId>io.github.zhuangxin0306</groupId>
  <artifactId>auto-review-agent-plugin</artifactId>
  <version>1.1.0</version>
</dependency>
```

创建请求：

```java
import com.wordker.auditagent.sdk.model.audit.AuditRequest;
import com.wordker.auditagent.sdk.model.media.TextSegment;
import java.util.List;
import java.util.Map;

AuditRequest request = new AuditRequest(
        "tenant-a",
        "content-1001",
        "article",
        "user-9",
        "publish",
        "zh-CN",
        "zh-CN",
        "deepseek-chat",
        null,
        null,
        List.of(new TextSegment("seg-1", "需要审核的文本内容", null, null, "zh-CN")),
        Map.of("scene", "content_publish"));
```

调用审核引擎：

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

处理结果：

```java
switch (result.getDecision()) {
    case APPROVED -> {
        // 发布或放行
    }
    case REJECTED -> {
        // 拒绝、拦截或下架
    }
    case NEEDS_REVIEW -> {
        // 转人工审核
    }
}
```

推荐业务映射：

```text
APPROVED      -> 发布 / 放行
REJECTED      -> 拒绝 / 拦截 / 下架
NEEDS_REVIEW  -> 人工审核
```

## 6. Spring Boot 项目接入

适用场景：

- 业务系统是 Spring Boot 3。
- 希望通过 Spring 容器自动注入 `ReviewAgentEngine`。
- 希望通过配置文件控制模型参数和默认 Agent。

业务项目 `pom.xml`：

```xml
<dependency>
  <groupId>io.github.zhuangxin0306</groupId>
  <artifactId>auto-review-agent-spring-boot-starter</artifactId>
  <version>1.1.0</version>
</dependency>
```

`application.yml`：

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
```

注入并调用：

```java
import com.wordker.auditagent.sdk.model.audit.AuditRequest;
import com.wordker.auditagent.sdk.model.audit.AuditResult;
import com.wordker.auditagent.sdk.spi.engine.ReviewAgentEngine;
import org.springframework.stereotype.Service;

@Service
public class ContentReviewService {
    private final ReviewAgentEngine reviewAgentEngine;

    public ContentReviewService(ReviewAgentEngine reviewAgentEngine) {
        this.reviewAgentEngine = reviewAgentEngine;
    }

    public AuditResult review(AuditRequest request) {
        return reviewAgentEngine.review(request);
    }
}
```

如果业务系统声明了自己的 `ModelClient`、`PolicyRetriever`、`PromptStore` 或 `ModerationTool` Bean，starter 会优先使用业务系统提供的 Bean。

## 7. HTTP Adapter 服务

适用场景：

- 调用方不是 Java 系统。
- 需要通过 HTTP 统一接入审核能力。
- 希望把审核引擎作为独立进程部署。

构建：

```bash
mvn -pl auto-review-agent-adapter-server -am clean package
```

配置环境变量：

```bash
export AUTO_REVIEW_AGENT_HOST=0.0.0.0
export AUTO_REVIEW_AGENT_PORT=18080
export AUTO_REVIEW_AGENT_DEFAULT_MODEL=deepseek-chat
export AUTO_REVIEW_AGENT_MODEL_API_KEY=your-api-key
export AUTO_REVIEW_AGENT_MODEL_BASE_URL=https://api.deepseek.com
```

Windows PowerShell 可使用：

```powershell
$env:AUTO_REVIEW_AGENT_MODEL_API_KEY="your-api-key"
$env:AUTO_REVIEW_AGENT_MODEL_BASE_URL="https://api.deepseek.com"
```

启动：

```bash
java -jar auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.1.0.jar serve
```

健康检查：

```bash
curl http://127.0.0.1:18080/health
```

响应：

```json
{"status":"UP"}
```

审核接口：

```http
POST /api/review
Content-Type: application/json
```

请求示例：

```json
{
  "tenantId": "tenant-a",
  "subjectId": "content-1001",
  "subjectType": "article",
  "userId": "user-9",
  "stage": "publish",
  "sourceLang": "zh-CN",
  "targetLang": "zh-CN",
  "modelName": "deepseek-chat",
  "textSegments": [
    {
      "id": "seg-1",
      "text": "需要审核的文本内容",
      "language": "zh-CN"
    }
  ],
  "businessContext": {
    "scene": "content_publish"
  }
}
```

## 8. CLI 调用

保存请求为 `request.json`：

```json
{
  "tenantId": "tenant-a",
  "subjectId": "content-1001",
  "subjectType": "article",
  "userId": "user-9",
  "stage": "publish",
  "sourceLang": "zh-CN",
  "targetLang": "zh-CN",
  "modelName": "deepseek-chat",
  "textSegments": [
    {
      "id": "seg-1",
      "text": "需要审核的文本内容",
      "language": "zh-CN"
    }
  ]
}
```

从文件读取：

```bash
java -jar auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.1.0.jar review request.json
```

从标准输入读取：

```bash
cat request.json | java -jar auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.1.0.jar review
```

## 9. 离线或本地规则模式

如果不想调用大模型，可以关闭模型 Agent，并加入自定义 Agent：

```java
ReviewAgentEngine engine = new ReviewAgentRuntimeBuilder()
        .mediaSignalAgentEnabled(false)
        .contentAnalysisAgentEnabled(false)
        .cognitiveReasoningAgentEnabled(false)
        .agent(new KeywordRejectAgent())
        .build();
```

自定义 Agent 示例：

```java
import com.wordker.auditagent.sdk.model.audit.AuditDecision;
import com.wordker.auditagent.sdk.model.risk.RecommendedAction;
import com.wordker.auditagent.sdk.model.risk.RiskLevel;
import com.wordker.auditagent.sdk.spi.context.AgentContext;
import com.wordker.auditagent.sdk.spi.engine.SpecializedAgent;

public class KeywordRejectAgent implements SpecializedAgent {
    @Override
    public String name() {
        return "KeywordRejectAgent";
    }

    @Override
    public int order() {
        return 1;
    }

    @Override
    public void process(AgentContext context) {
        boolean hit = context.request().textSegments().stream()
                .anyMatch(segment -> segment.text() != null && segment.text().contains("禁止词"));
        if (hit) {
            context.result().setDecision(AuditDecision.REJECTED);
            context.result().setRiskLevel(RiskLevel.HIGH);
            context.result().setRecommendedAction(RecommendedAction.BLOCK);
            context.result().setReason("命中业务禁止词");
            context.result().getEvidence().add("keyword: 禁止词");
        }
    }
}
```

## 10. 发布与分发说明

GitHub 源码发布不等于 Maven Central 发布。

如果只发布源码，使用方需要：

```bash
git clone https://github.com/zhuangxin0306/auto-review-agent-plugin.git
cd auto-review-agent-plugin
mvn clean install
```

然后才能在本机其他 Maven 项目中使用依赖坐标。

如果发布到私有 Maven 仓库或 Maven Central，使用方可以直接在业务项目中声明依赖，无需克隆源码。

## 11. 常见问题

### 为什么没有 API Key 时返回人工审核？

这是安全默认行为。审核系统不应该在模型不可用时默认放行内容，因此会降级为 `NEEDS_REVIEW` 和 `HUMAN_REVIEW`。

### 普通 Java、Spring Boot、非 Java 系统分别用哪个模块？

```text
普通 Java/Kotlin/Scala 项目  -> auto-review-agent-plugin
Spring Boot 3 项目           -> auto-review-agent-spring-boot-starter
Python/Go/Node/PHP 等系统     -> auto-review-agent-adapter-server
```

### 构建产物要提交到 GitHub 吗？

不建议提交 `target/`。源码仓库应提交源代码、README、LICENSE、测试和配置。构建产物应由 Maven、CI 或 Release 流程生成。

## 12. 发布前检查清单

```bash
mvn clean test
mvn clean package
```

确认：

- README 和教程能正常显示中文。
- `.gitignore` 已忽略 `target/` 和日志文件。
- `LICENSE` 已存在。
- 版本号和 Maven 坐标一致。
- 没有提交 API Key、日志、IDE 临时文件或构建产物。

## 13. RAG 规则检索配置与使用

本次版本增强了规则 RAG 检索能力，适合把审核规则、违规样例、业务场景、风险类型等写入向量库，并在认知推理 Agent 执行前召回相关规则。

### 13.1 核心组件

```text
VectorStorePolicyRetriever
  向量召回 + 语义分、关键词分、元数据匹配分、严重等级加权重排。

HybridPolicyRetriever
  合并向量、TF-IDF、插件默认规则或自定义 retriever 的多路召回结果，按 sourceType/sourceId 去重后统一重排。

OpenAiCompatibleEmbeddingModelClient
  调用 OpenAI-compatible /embeddings 接口，生成真实语义向量。

VectorIndexRebuilder
  当规则文本、examples、tags、embedding 模型或向量维度变化后，用 DocumentChunk 批量重建向量库。

RagRetrievalEvaluationTest
  内置 30 条固定评估案例，验证 hit@1、hit@3、recall@6、mrr。
```

### 13.2 Spring Boot embedding 配置

本地测试可以使用默认 hashing embedding；生产环境建议切换为真实 embedding 服务：

```yaml
auto-review-agent:
  embedding:
    provider: openai-compatible
    api-key: ${AUTO_REVIEW_AGENT_EMBEDDING_API_KEY:}
    base-url: https://api.openai.com/v1
    model: text-embedding-3-small
    timeout-seconds: 60
```

字段说明：

```text
provider
  hashing: 使用本地 HashingEmbeddingModelClient，适合测试和离线演示。
  openai-compatible: 使用 OpenAiCompatibleEmbeddingModelClient，调用 {base-url}/embeddings。

api-key
  embedding 服务 API Key。只要配置了 api-key，starter 也会自动选择 openai-compatible 客户端。

base-url
  embedding 服务基础地址，例如 https://api.openai.com/v1 或你的模型网关地址。

model
  embedding 模型名。写入向量库和查询召回必须使用同一个模型名。
```

### 13.3 规则数据建议

每条规则建议拆成可命中的语义单元，并补全以下字段：

```text
id/sourceId      稳定规则 id，例如 policy-copyright
title            规则标题
content          规则正文
examples         违规样例、边界样例、常见用户表达
tags             同义词、风险词、业务关键词
scene            场景，例如 video/comment/profile/message
category         大类，例如 safety/regulated/privacy
riskType         风险类型，例如 copyright/fraud/self-harm
language         语言，例如 zh-CN/en
severity         严重等级，例如 HIGH/MEDIUM/LOW
sourceType       通常可以设置为 POLICY
```

当前标准过滤字段：

```text
scene, category, riskType, language, severity, sourceType
```

### 13.4 创建 HybridPolicyRetriever

业务系统可以声明自己的 `PolicyRetriever` Bean，starter 会自动使用它：

```java
import com.wordker.auditagent.sdk.provider.HybridPolicyRetriever;
import com.wordker.auditagent.sdk.spi.provider.EmbeddingModelClient;
import com.wordker.auditagent.sdk.spi.store.DocumentStore;
import com.wordker.auditagent.sdk.spi.store.PolicyRetriever;
import com.wordker.auditagent.sdk.spi.store.VectorStore;
import com.wordker.auditagent.sdk.store.InMemoryTfIdfPolicyRetriever;
import com.wordker.auditagent.sdk.store.VectorStorePolicyRetriever;
import java.util.List;
import org.springframework.context.annotation.Bean;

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

`candidateK` 计算方式：

```text
candidateK = max(topK * candidateMultiplier, minCandidateK)
```

建议从 `candidateMultiplier=10`、`minCandidateK=30` 开始，通过评估集调参。

### 13.5 重建向量

当以下任一内容变化时，需要重建向量：

```text
embedding 模型
向量维度
规则正文 content
违规样例 examples
标签 tags
metadata 中影响过滤或重排的字段
```

示例：

```java
import com.wordker.auditagent.sdk.provider.OpenAiCompatibleEmbeddingModelClient;
import com.wordker.auditagent.sdk.store.VectorIndexRebuilder;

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

### 13.6 检索 Trace 与调试

每条 `RetrievedPolicy` 会保留结构化字段：

```text
query
topK
candidateK
sourceId
score
semanticScore
keywordScore
filter
latencyMillis
retrieverName
```

Hybrid 检索还会在 metadata 中写入：

```text
rerankDebug
hybridSources
hybridSourceScore
hybridMetadataMatchScore
hybridRouteBoost
```

认知推理 Agent 会把检索 Trace 写入：

```text
AuditResult.metadata["retrievalTraces"]
```

建议排查召回问题时打印 top10 的 `sourceId/score/semanticScore/keywordScore/rerankDebug`。

### 13.7 离线评估

`RagRetrievalEvaluationTest` 展示了固定评估集写法。每条评估样本建议包含：

```text
query
filter attributes，例如 scene/riskType/language
expected policy ids
```

当前测试指标：

```text
hit@1
hit@3
recall@6
mrr
```

调参建议顺序：

```text
1. 扩充真实业务 query -> expected policy ids 评估集。
2. 补齐 policy examples/tags/riskType/scene/language。
3. 接入真实 embedding 并重建向量。
4. 调整 candidateMultiplier、minCandidateK 和 rerank 权重。
5. 查看 rerankDebug，定位是召回不足、过滤过严还是重排权重不合理。
```
