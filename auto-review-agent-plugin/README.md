# AutoReviewAgent Core Plugin / 核心插件

`auto-review-agent-plugin` is the embeddable core SDK. It has no Spring, web server, or database runtime requirement. JVM applications can use it directly to build review workflows in-process.

`auto-review-agent-plugin` 是可嵌入的核心 SDK，不依赖 Spring、Web 服务或数据库运行时。JVM 应用可以直接在业务进程内复用它来构建审核流程。

## Install / 安装

```xml
<dependency>
  <groupId>io.github.zhuangxin0306</groupId>
  <artifactId>auto-review-agent-plugin</artifactId>
  <version>1.0.0</version>
</dependency>
```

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

The default runtime enables media-signal, content-analysis, and cognitive-reasoning agents. If the model provider is unavailable or no API key is configured, the engine fails closed and returns `NEEDS_REVIEW` with `HUMAN_REVIEW`.

默认运行时会启用媒体信号、内容分析和认知推理 Agent。如果模型服务不可用，或没有配置 API Key，引擎会安全降级，返回 `NEEDS_REVIEW` 和 `HUMAN_REVIEW`，不会自动放行。

For offline tests or deterministic local rules, disable model-backed agents and add your own agent:

如果需要离线测试，或只运行确定性的本地规则，可以关闭依赖模型的 Agent 并添加自定义 Agent：

```java
ReviewAgentEngine engine = new ReviewAgentRuntimeBuilder()
        .contentAnalysisAgentEnabled(false)
        .cognitiveReasoningAgentEnabled(false)
        .agent(new KeywordRejectAgent())
        .build();
```

## Extension Points / 扩展点

```text
SpecializedAgent      Custom audit agent / 自定义审核 Agent
ModelClient           Custom LLM or gateway integration / 自定义大模型或模型网关
ModerationTool        Custom media/text moderation provider / 自定义媒体或文本审核工具
PolicyRetriever       Custom policy retrieval / 自定义规则检索
PromptStore           Custom prompt source / 自定义 Prompt 来源
AgentSkill            Reusable tool callable by agents / Agent 可调用的复用工具
ReviewAgentPlugin     ServiceLoader package for extensions / 基于 ServiceLoader 的扩展包
```

## ServiceLoader Plugin / ServiceLoader 插件

Implement `ReviewAgentPlugin`, then register the implementation class in:

实现 `ReviewAgentPlugin`，然后在以下文件中注册实现类：

```text
src/main/resources/META-INF/services/com.wordker.auditagent.sdk.spi.engine.ReviewAgentPlugin
```

The file content should be the fully qualified implementation class name, for example:

文件内容应为实现类的完整类名，例如：

```text
com.example.audit.BusinessReviewPlugin
```

## Build / 构建

```powershell
mvn -pl auto-review-agent-plugin -am clean package
```
