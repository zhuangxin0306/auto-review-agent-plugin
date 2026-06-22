# AutoReviewAgent / 自动审核 Agent

AutoReviewAgent is a production-ready Java 17 audit-agent SDK for content review workflows. It provides a reusable review engine, extension SPI, default agents, an optional Spring Boot starter, and an optional HTTP/CLI adapter for non-JVM systems.

AutoReviewAgent 是一个面向生产环境的 Java 17 内容审核 Agent SDK，提供可复用的审核引擎、扩展 SPI、默认 Agent、可选 Spring Boot Starter，以及面向非 JVM 系统的 HTTP/CLI 适配服务。

Detailed Chinese installation and usage guide: [docs/INSTALLATION.zh-CN.md](docs/INSTALLATION.zh-CN.md)

详细中文安装与使用教程：[docs/INSTALLATION.zh-CN.md](docs/INSTALLATION.zh-CN.md)

The project is intentionally business-neutral. It returns general audit results, and the caller maps those results to its own publishing, rejection, moderation, or manual-review states.

本项目刻意保持业务中立，只返回通用审核结果；业务系统应自行把结果映射为发布、拒绝、拦截、下架或人工复核等业务状态。

## Modules / 模块说明

```text
auto-review-agent-plugin/
  Core SDK, DTOs, default agents, runtime builder, providers, stores, and extension SPI.
  核心 SDK、DTO、默认 Agent、运行时构建器、Provider、Store 和扩展 SPI。

auto-review-agent-spring-boot-starter/
  Spring Boot 3 auto-configuration for injecting ReviewAgentEngine and related beans.
  Spring Boot 3 自动装配模块，用于注入 ReviewAgentEngine 和相关 Bean。

auto-review-agent-adapter-server/
  Standalone HTTP and CLI adapter for Python, Go, Node.js, PHP, and other non-JVM systems.
  独立 HTTP/CLI 适配服务，供 Python、Go、Node.js、PHP 等非 JVM 系统调用。
```

## Requirements / 环境要求

- Java 17 or later / Java 17 或更高版本
- Maven 3.9 or later / Maven 3.9 或更高版本
- An OpenAI-compatible chat completion provider for real AI review decisions / 如需真实 AI 审核，需要 OpenAI-compatible 聊天补全模型服务

Without a configured model API key, the engine remains fail-closed and returns a conservative human-review result instead of approving content silently.

如果没有配置模型 API Key，引擎会按安全优先策略降级为人工审核结果，不会静默放行内容。

## Build / 构建

From the repository root:

在仓库根目录执行：

```powershell
mvn clean package
```

If Maven is not on `PATH`, use your local Maven executable:

如果 `mvn` 不在 `PATH` 中，可以使用本机 Maven 绝对路径：

```powershell
D:\java\apache-maven-3.9.6\bin\mvn.cmd clean package
```

Build outputs:

构建产物：

```text
auto-review-agent-plugin/target/auto-review-agent-plugin-1.0.0.jar
auto-review-agent-spring-boot-starter/target/auto-review-agent-spring-boot-starter-1.0.0.jar
auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.0.0.jar
```

## Maven Coordinates / Maven 坐标

Core SDK:

核心 SDK：

```xml
<dependency>
  <groupId>io.github.zhuangxin0306</groupId>
  <artifactId>auto-review-agent-plugin</artifactId>
  <version>1.0.0</version>
</dependency>
```

For Spring Boot applications:

Spring Boot 项目使用：

```xml
<dependency>
  <groupId>io.github.zhuangxin0306</groupId>
  <artifactId>auto-review-agent-spring-boot-starter</artifactId>
  <version>1.0.0</version>
</dependency>
```

## Quick Java Usage / Java 快速接入

```java
import com.wordker.auditagent.sdk.engine.runtime.ReviewAgentRuntimeBuilder;
import com.wordker.auditagent.sdk.model.audit.AuditRequest;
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

## Adapter Server / 适配服务

Start the standalone adapter after packaging:

打包后启动独立适配服务：

```powershell
java -jar auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.0.0.jar serve
```

Default HTTP endpoints:

默认 HTTP 接口：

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

`AuditResult` uses stable, business-neutral enums:

`AuditResult` 使用稳定且业务中立的枚举：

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
NEEDS_REVIEW  -> send to manual review / 转人工审核
```

## Extension Points / 扩展点

- `SpecializedAgent`: add a custom review step / 添加自定义审核步骤
- `ModelClient`: integrate another LLM or gateway / 接入其他大模型或模型网关
- `ModerationTool`: integrate image, video, audio, or text moderation / 接入图片、视频、音频或文本审核工具
- `PolicyRetriever`: load tenant or scenario-specific policies / 加载租户或场景级审核规则
- `PromptStore`: load prompts from files, databases, or plugins / 从文件、数据库或插件加载 Prompt
- `AgentSkill`: expose reusable tools to agents / 向 Agent 暴露可复用工具
- `ReviewAgentPlugin`: package multiple extensions through Java ServiceLoader / 通过 Java ServiceLoader 打包多个扩展

## Production Notes / 生产环境注意事项

- Configure a real model API key before expecting AI decisions. / 如需真实 AI 审核结果，请配置模型 API Key。
- Treat `NEEDS_REVIEW` as the safe fallback state. / 将 `NEEDS_REVIEW` 视为安全兜底状态。
- Keep business state transitions outside this library. / 业务状态流转应放在本库之外处理。
- Register custom plugins with `META-INF/services/com.wordker.auditagent.sdk.spi.engine.ReviewAgentPlugin`. / 自定义插件需通过该 ServiceLoader 文件注册。
- Do not commit generated `target/` directories or local log files. / 不要提交生成的 `target/` 目录或本地日志文件。

## License / 许可证

Apache License 2.0.
