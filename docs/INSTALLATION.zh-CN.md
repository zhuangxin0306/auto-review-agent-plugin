# AutoReviewAgent 安装与使用教程

本文档说明如何从源码构建、安装到本机 Maven 仓库、在 Java 或 Spring Boot 项目中引用，以及如何以 HTTP/CLI 方式运行适配服务。

当前仓库是源码发布版，Maven 产物尚未发布到 Maven Central。直接复制 `<dependency>` 到其他项目之前，需要先在本仓库执行 `mvn clean install`，或将产物发布到你自己的 Maven 仓库。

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
auto-review-agent-plugin/target/auto-review-agent-plugin-1.0.0.jar
auto-review-agent-spring-boot-starter/target/auto-review-agent-spring-boot-starter-1.0.0.jar
auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.0.0.jar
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
  <version>1.0.0</version>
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
  <version>1.0.0</version>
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
java -jar auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.0.0.jar serve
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
java -jar auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.0.0.jar review request.json
```

从标准输入读取：

```bash
cat request.json | java -jar auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.0.0.jar review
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
