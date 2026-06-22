# AutoReviewAgent Adapter Server / 适配服务

`auto-review-agent-adapter-server` exposes the core SDK through HTTP and CLI. Use it when the caller is Python, Go, Node.js, PHP, Ruby, or another non-JVM system.

`auto-review-agent-adapter-server` 通过 HTTP 和 CLI 暴露核心 SDK，适用于 Python、Go、Node.js、PHP、Ruby 或其他非 JVM 系统。

## Version / 版本信息

Current version: `1.1.0`

当前版本：`1.1.0`

This adapter version follows the core SDK `1.1.0` release. The HTTP/CLI surface is unchanged; the embedded engine can use the upgraded RAG retrieval, embedding configuration, and retrieval trace capabilities when wired by the runtime.

本适配服务版本跟随核心 SDK `1.1.0`。HTTP/CLI 接口保持兼容；运行时接入后可使用升级后的 RAG 检索、embedding 配置和检索 Trace 能力。

## Build / 构建

```bash
mvn -pl auto-review-agent-adapter-server -am clean package
```

## Start HTTP Server / 启动 HTTP 服务

```bash
java -jar auto-review-agent-adapter-server/target/auto-review-agent-adapter-server-1.1.0.jar serve
```

Default address:

默认监听地址：

```text
http://0.0.0.0:18080
```

## Environment / 环境变量

```text
AUTO_REVIEW_AGENT_HOST=0.0.0.0
AUTO_REVIEW_AGENT_PORT=18080
AUTO_REVIEW_AGENT_DEFAULT_MODEL=deepseek-chat
AUTO_REVIEW_AGENT_MODEL_API_KEY=
AUTO_REVIEW_AGENT_MODEL_BASE_URL=https://api.deepseek.com
AUTO_REVIEW_AGENT_MODEL_TIMEOUT_SECONDS=90
AUTO_REVIEW_AGENT_MODEL_MAX_REQUESTS_PER_MINUTE=120
AUTO_REVIEW_AGENT_MODEL_MAX_TOKENS_PER_MINUTE=120000
AUTO_REVIEW_AGENT_MODEL_FALLBACK_API_KEY=
AUTO_REVIEW_AGENT_MODEL_FALLBACK_BASE_URL=
AUTO_REVIEW_AGENT_MODEL_FALLBACK_MODEL=
AUTO_REVIEW_AGENT_SERVICE_LOADER_ENABLED=true
```

`AUTO_REVIEW_AGENT_MODEL_API_KEY` is required for real model-backed review. Without it, the engine returns a conservative manual-review result.

如需真实模型审核，必须配置 `AUTO_REVIEW_AGENT_MODEL_API_KEY`。如果未配置，引擎会返回保守的人工审核结果。

## HTTP API / HTTP 接口

```http
GET /health
```

```json
{"status":"UP"}
```

```http
POST /api/review
Content-Type: application/json
```

`/review` is kept as a compatibility alias.

`/review` 是兼容路径，功能与 `/api/review` 相同。

Example request:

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

Example response:

响应示例：

```json
{
  "decision": "NEEDS_REVIEW",
  "riskLevel": "UNKNOWN",
  "recommendedAction": "HUMAN_REVIEW",
  "score": null,
  "confidence": null,
  "reason": "No agent produced a reliable final decision; human review required.",
  "evidence": [],
  "artifacts": {
    "items": [],
    "attributes": {}
  },
  "metadata": {}
}
```

## CLI / 命令行

Read from a file:

从文件读取请求：

```bash
java -jar auto-review-agent-adapter-server-1.1.0.jar review request.json
```

Read from standard input:

从标准输入读取请求：

```bash
cat request.json | java -jar auto-review-agent-adapter-server-1.1.0.jar review
```
