# AutoReviewAgent 安装与使用教程

本文档面向准备下载、构建、集成、部署 AutoReviewAgent 的开发者。它会把几个容易混淆的概念拆开说明：

- `mvn clean package`：构建当前项目，生成 jar。
- `mvn clean install`：构建当前项目，并把 jar 安装到本机 Maven 仓库。
- `<dependency>...</dependency>`：在另一个 Java 项目的 `pom.xml` 中声明依赖，用来引用已经发布或已经安装的 jar。
- `adapter-server`：把审核能力包装成 HTTP/CLI 服务，供非 Java 系统调用。

## 1. 环境准备

### 1.1 安装 JDK

AutoReviewAgent 要求 Java 17 或更高版本。

检查命令：

```powershell
java -version
```

期望看到类似输出：

```text
java version "17.x.x"
```

如果没有 Java 17，请先安装 JDK 17，并确认 `java` 在 `PATH` 中。

### 1.2 安装 Maven

检查命令：

```powershell
mvn -version
```

如果系统找不到 `mvn`，可以使用本机 Maven 的绝对路径，例如：

```powershell
D:\java\apache-maven-3.9.6\bin\mvn.cmd -version
```

后续命令中的 `mvn` 都可以替换成你的 Maven 绝对路径。

## 2. 获取项目源码

如果项目已经发布到 GitHub，可以执行：

```powershell
git clone https://github.com/<your-org>/<your-repo>.git
cd <your-repo>
```

如果你是在当前本地目录开发，直接进入项目根目录：

```powershell
cd D:\auto-review-agent-plugin
```

项目根目录应包含：

```text
pom.xml
README.md
auto-review-agent-plugin/
auto-review-agent-spring-boot-starter/
auto-review-agent-adapter-server/
```

## 3. 构建项目

在项目根目录执行：

```powershell
mvn clean package
```

如果本机没有全局 `mvn`：

```powershell
D:\java\apache-maven-3.9.6\bin\mvn.cmd clean package
```

构建成功后会生成：

```text
auto-review-agent-plugin/target/auto-review-agent-plugin-1.0.0.jar
auto-review-agent-spring-boot-starter/target/auto-review-agent-spring-boot-starter-1.0.0.jar
auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.0.0.jar
```

如果只想构建某一个模块：

```powershell
mvn -pl auto-review-agent-plugin -am clean package
mvn -pl auto-review-agent-spring-boot-starter -am clean package
mvn -pl auto-review-agent-adapter-server -am clean package
```

参数说明：

- `-pl`：指定要构建的模块。
- `-am`：同时构建该模块依赖的其他模块。

## 4. 运行测试

执行全部离线单元测试：

```powershell
mvn test
```

当前测试不需要启动 HTTP 服务，也不需要真实模型 API Key。

## 5. 安装到本机 Maven 仓库

如果你想在本机另一个 Java 项目里直接引用这个插件，先执行：

```powershell
mvn clean install
```

这个命令会把三个模块安装到本机 Maven 仓库，通常位于：

```text
C:\Users\<你的用户名>\.m2\repository\com\wordker\
```

安装后，其他本机 Maven 项目就可以通过 `<dependency>` 引用它。

## 6. 在普通 Java 项目中使用核心 SDK

适用场景：

- 你的项目是 Java、Kotlin 或 Scala。
- 你希望审核引擎和业务系统运行在同一个 JVM 进程内。
- 你希望自己控制 Agent、模型客户端、规则检索、Prompt 来源等扩展点。

### 6.1 添加 Maven 依赖

在你的业务项目 `pom.xml` 中加入：

```xml
<dependency>
  <groupId>io.github.zhuangxin0306</groupId>
  <artifactId>auto-review-agent-plugin</artifactId>
  <version>1.0.0</version>
</dependency>
```

注意：这段不是安装命令，而是依赖声明。它告诉 Maven：当前业务项目需要引用 `auto-review-agent-plugin` 这个 jar。

### 6.2 配置模型 API Key

推荐使用环境变量：

```powershell
$env:AUTO_REVIEW_AGENT_MODEL_API_KEY="your-api-key"
```

如果模型服务不是默认地址，也可以配置：

```powershell
$env:AUTO_REVIEW_AGENT_MODEL_BASE_URL="https://api.deepseek.com"
```

### 6.3 创建审核请求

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

### 6.4 创建审核引擎并调用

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

### 6.5 处理审核结果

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

推荐映射：

```text
APPROVED      -> 发布 / 放行
REJECTED      -> 拒绝 / 拦截 / 下架
NEEDS_REVIEW  -> 人工审核
```

## 7. 在 Spring Boot 项目中使用

适用场景：

- 你的业务系统是 Spring Boot 3。
- 你希望通过 Spring 容器自动注入 `ReviewAgentEngine`。
- 你希望用配置文件控制默认 Agent 和模型参数。

### 7.1 添加 Maven 依赖

```xml
<dependency>
  <groupId>io.github.zhuangxin0306</groupId>
  <artifactId>auto-review-agent-spring-boot-starter</artifactId>
  <version>1.0.0</version>
</dependency>
```

### 7.2 添加配置

`application.yml` 示例：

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

### 7.3 注入并调用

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

### 7.4 覆盖默认 Bean

如果你声明了自己的 `ModelClient`、`PolicyRetriever`、`PromptStore` 或 `ModerationTool` Bean，starter 会优先使用你的 Bean。

示例：

```java
import com.wordker.auditagent.sdk.spi.provider.ModelClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ReviewAgentConfig {
    @Bean
    public ModelClient modelClient() {
        return request -> "{}";
    }
}
```

## 8. 使用 HTTP Adapter 服务

适用场景：

- 业务系统不是 Java。
- 你希望 Python、Go、Node.js、PHP 等系统通过 HTTP 调用审核能力。
- 你希望把审核引擎作为独立进程部署。

### 8.1 构建 Adapter

```powershell
mvn -pl auto-review-agent-adapter-server -am clean package
```

### 8.2 配置环境变量

```powershell
$env:AUTO_REVIEW_AGENT_HOST="0.0.0.0"
$env:AUTO_REVIEW_AGENT_PORT="18080"
$env:AUTO_REVIEW_AGENT_DEFAULT_MODEL="deepseek-chat"
$env:AUTO_REVIEW_AGENT_MODEL_API_KEY="your-api-key"
$env:AUTO_REVIEW_AGENT_MODEL_BASE_URL="https://api.deepseek.com"
```

### 8.3 启动服务

```powershell
java -jar auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.0.0.jar serve
```

默认监听：

```text
http://0.0.0.0:18080
```

### 8.4 健康检查

```powershell
curl http://127.0.0.1:18080/health
```

期望响应：

```json
{"status":"UP"}
```

### 8.5 调用审核接口

接口：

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

PowerShell 调用示例：

```powershell
$body = @{
  tenantId = "tenant-a"
  subjectId = "content-1001"
  subjectType = "article"
  userId = "user-9"
  stage = "publish"
  sourceLang = "zh-CN"
  targetLang = "zh-CN"
  modelName = "deepseek-chat"
  textSegments = @(
    @{
      id = "seg-1"
      text = "需要审核的文本内容"
      language = "zh-CN"
    }
  )
  businessContext = @{
    scene = "content_publish"
  }
} | ConvertTo-Json -Depth 10

Invoke-RestMethod `
  -Method Post `
  -Uri "http://127.0.0.1:18080/api/review" `
  -ContentType "application/json; charset=utf-8" `
  -Body $body
```

## 9. 使用 CLI 审核

把请求保存为 `request.json`：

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

```powershell
java -jar auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.0.0.jar review request.json
```

从标准输入读取：

```powershell
Get-Content request.json | java -jar auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.0.0.jar review
```

## 10. 离线或本地规则模式

如果不想调用大模型，可以关闭模型 Agent，并加入自定义 Agent。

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

## 11. 发布到 GitHub 后别人如何使用

只发布到 GitHub 不等于发布到 Maven Central。别人能否直接写 `<dependency>` 使用，取决于你是否把 jar 发布到了 Maven 仓库。

### 11.1 仅 GitHub 源码发布

别人需要：

```powershell
git clone https://github.com/<your-org>/<your-repo>.git
cd <your-repo>
mvn clean install
```

然后在自己的项目中写依赖：

```xml
<dependency>
  <groupId>io.github.zhuangxin0306</groupId>
  <artifactId>auto-review-agent-plugin</artifactId>
  <version>1.0.0</version>
</dependency>
```

### 11.2 发布到私有 Maven 仓库

如果公司有 Nexus、Artifactory 或 GitHub Packages，可以执行：

```powershell
mvn clean deploy
```

前提是你已经在 `pom.xml` 或 Maven `settings.xml` 中配置了仓库地址和认证信息。

### 11.3 发布到 Maven Central

如果发布到 Maven Central，其他用户无需克隆源码，只需要在自己的 `pom.xml` 中声明依赖即可。

## 12. 常见问题

### 12.1 为什么没有 API Key 时返回人工审核？

这是安全设计。审核系统不应该在模型不可用时默认放行内容，因此默认降级为 `NEEDS_REVIEW` 和 `HUMAN_REVIEW`。

### 12.2 `<dependency>` 是安装命令吗？

不是。`<dependency>` 是业务项目里的依赖声明。真正安装到本机 Maven 仓库的命令是：

```powershell
mvn clean install
```

### 12.3 Java 项目应该用哪个模块？

普通 Java/Kotlin/Scala 项目使用：

```text
auto-review-agent-plugin
```

Spring Boot 项目优先使用：

```text
auto-review-agent-spring-boot-starter
```

非 Java 项目使用：

```text
auto-review-agent-adapter-server
```

### 12.4 构建产物要提交到 GitHub 吗？

不建议提交 `target/`。源码仓库提交源代码、README、LICENSE、测试和配置即可。构建产物应由 Maven、CI 或 Release 流程生成。

### 12.5 生产环境推荐哪种方式？

- Java/Spring Boot 单体或服务内审核：使用 SDK 或 Starter。
- 多语言系统统一接入：部署 Adapter Server。
- 需要业务强规则：添加自定义 `SpecializedAgent`。
- 需要租户或场景规则：实现 `PolicyRetriever`。
- 需要接入公司模型网关：实现 `ModelClient`。

## 13. 发布前检查清单

发布前建议执行：

```powershell
mvn clean test
mvn clean package
```

确认：

- README 能正常显示中文。
- `.gitignore` 已忽略 `target/` 和日志文件。
- `LICENSE` 已存在。
- 版本号已统一。
- 没有提交本地 API Key、日志、IDE 临时文件。
- adapter 启动参数和模型 API Key 已在部署环境中配置。
