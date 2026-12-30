# CampusBridge 2.0 助手服务开发与运行

`agent-service/` 使用 Python 3.13 和 uv。业务接口由 1.0 的 `core-service` 提供，启动方法见[业务服务开发与运行](../core/development.md)。客户端请求、事件及恢复示例见[助手接口指南](api-guide.md)。

## 1. 环境配置

[开发环境](../../deploy/dev/docker-compose.yml)和[测试环境](../../deploy/test/docker-compose.yml)均使用 `pgvector/pgvector:pg16`，数据库名为 `campusbridge_agent`，默认分别监听 `127.0.0.1:5432` 和 `127.0.0.1:5433`。按[开发环境示例](../../deploy/dev/.env.example)配置 `deploy/dev/.env` 后，从仓库根目录启动助手数据库。

```bash
docker compose -f deploy/dev/docker-compose.yml up -d --wait agent-postgres
```

配置通过环境变量或本地 `agent-service/.env` 提供。凭据仅存于本机或部署平台的密钥配置中。

| 变量 | 用途 |
| --- | --- |
| `AGENT_DATABASE_URL` | 必填。使用 `postgresql://用户名:密码@主机:端口/数据库名`，连接信息中的保留字符按 URL 规则编码 |
| `JWT_SECRET` | 必填。与 1.0 业务服务一致，至少 32 字节 |
| `BUSINESS_API_BASE_URL` | 业务服务根地址，默认 `http://127.0.0.1:8080`，客户端自动拼接 `/api/v1` |
| `BUSINESS_HEALTH_CHECK` | 设为 `true` 时健康接口一并探测业务服务，默认关闭 |
| `MAIN_AGENT` | 对话和长对话摘要共用的模型。未配置时可管理会话、检查服务，启动推理返回 503。兼容接口缺少模型规格时，在 JSON 中用 `max_input_tokens` 指定实际输入上限 |
| `MAIN_AGENT_FALLBACK` | 可选，主推理请求失败时使用的备用模型 |
| `EMBEDDING`、`EMBEDDING_DIMS` | OpenAI 兼容的向量模型及维度，默认 1,536 维。需与数据库向量列及所选模型一致 |
| `MEMORY_EXTRACTION` | 可选，Mem0 提取记忆所用的模型，默认复用 `MAIN_AGENT`。提取与向量模型均可用时启用长期记忆 |
| `MEMORY_EXTRACTION_TURNS`、`MEMORY_IDLE_SECONDS` | 长期记忆批量提取的新增轮数和空闲秒数，默认分别为 5 和 1,800。达到任一条件后，后台从上次成功处理的位置读取新增对话 |
| `LANGFUSE_PUBLIC_KEY`、`LANGFUSE_SECRET_KEY`、`LANGFUSE_BASE_URL` | 自托管 Langfuse 项目凭据与服务地址。追踪保留调用、耗时和用量等信息，屏蔽输入输出正文 |

对话模型使用 JSON 对象，`provider` 支持 `openai` 和 `anthropic`，默认 `openai`。向量配置使用同样的 `name`、`api_key` 和可选的 `base_url` 字段。

使用支持[图片工具结果](https://developers.openai.com/api/docs/guides/function-calling)的 OpenAI Responses 端点时，在对话模型配置中设置 [`"use_responses_api": true`](https://docs.langchain.com/oss/python/integrations/chat/openai)。省略时沿用 SDK 的端点选择。下面的示例使用占位值。

```dotenv
MAIN_AGENT='{"provider":"openai","name":"chat-model","api_key":"replace-me","base_url":"https://model.example.invalid/v1"}'
EMBEDDING='{"name":"embedding-model","api_key":"replace-me","base_url":"https://model.example.invalid/v1"}'
```

## 2. 迁移与启动

从仓库根目录执行以下命令。工作进程在内存中按会话管理活动执行、追加输入和取消请求，同一实例使用一个 Uvicorn worker。不同会话可以并发运行。

```bash
cd agent-service
uv sync --locked
uv run --locked alembic upgrade head
uv run --locked uvicorn campusbridge_agent.main:app --host 127.0.0.1 --port 8000
```

`GET http://127.0.0.1:8000/api/agent/v1/health` 检查 PostgreSQL 和 pgvector。交互式接口说明位于 `/docs`。使用项目[容器镜像](../../agent-service/Dockerfile)时，入口命令自动执行 Alembic 升级。

| 数据 | 管理方式 |
| --- | --- |
| 会话目录与待处理消息、账号设置、Canvas | SQLAlchemy Core 表与显式语句，结构变更追加到 [Alembic 迁移目录](../../agent-service/migrations/versions/) |
| 消息、工具调用与结果、内嵌界面、摘要进度与中断 | LangGraph PostgreSQL Checkpointer 在启动时初始化和升级 |
| 跨会话记忆 | Mem0 OSS 使用 PostgreSQL 的 `agent_memories` 集合及关联索引。SDK 的近期消息与变更历史使用内存 SQLite，会话原文由 Checkpointer 持久化。详见[上下文工程设计](design/context-engineering.md) |

[初始迁移](../../agent-service/migrations/versions/0001_agent_schema.py)负责在空库中启用 `vector` 扩展并创建应用表。[记忆进度迁移](../../agent-service/migrations/versions/0002_memory_progress.py)为账号增加召回版本和记忆起始时间，为会话增加提取进度。已完成初始迁移的数据库直接执行 `alembic upgrade head`，从升级后的新增对话开始批量提取。迁移账号没有启用扩展的权限时，由数据库管理员预先启用。使用早期开发版的环境需新建空库并切换 `AGENT_DATABASE_URL`，旧库数据需另行迁移。

## 3. 验证与生成文件

在仓库根目录按验证范围选择入口。

| 验证范围 | 命令 |
| --- | --- |
| 单元测试，验证认证、工具契约、消息和流式事件等 | `(cd agent-service && uv run --locked pytest tests/unit)` |
| 指定集成测试，例如记忆提取与召回 | `bash agent-service/test-postgres.sh tests/integration/test_memories.py` |
| 对接真实 1.0 服务 | `bash agent-service/test-postgres.sh tests/integration/test_core_service.py` |
| 完整验收 | `bash agent-service/test-postgres.sh` |

单元测试可直接在本地运行。集成测试脚本通过 Docker 启动独立的 PostgreSQL 和 pgvector，执行 Alembic 迁移。双服务测试另行启动 Java 业务服务、MySQL 和 Redis，验证账号权限、版本冲突、写入结果与图片访问。脚本退出时清理临时环境。传入 pytest 路径或 `-k` 筛选表达式即可定向验证。

完整验收包含 Ruff 格式与静态检查、Pyright、单元和集成测试、Alembic 元数据比对。在 `agent-service/reports/` 中查看 `pytest.xml`、`coverage.xml` 和 `html/index.html`。覆盖率统计助手服务源码的行和分支，排除 OpenAPI 生成的客户端。

离线测试使用应用默认值和测试夹具提供的配置，模型和向量服务分别由脚本模型和本地向量替身代替。供应商 SDK 测试使用模拟 HTTP 响应，检查实际请求体和事件转换。脚本模型验证指定调用的参数、授权和回执。模型能否自行选择目标、切换任务和处理不确定结果，按[核心能力验收条件](srs.md#48-核心能力验收条件)另行评测。

`CAMPUSBRIDGE_REAL_MODEL_SMOKE=1 bash agent-service/test-postgres.sh -k test_configured_main_model` 单独验证真实主模型的流式响应，需配置 `MAIN_AGENT`，并按模型供应商规则计费。

### 3.1 生成文件

- [业务接口定义](../openapi.yaml)或[业务工具目录](../../agent-service/src/campusbridge_agent/tools/catalog.py)中的接口映射变化时，重新生成 Python 客户端和工具绑定。工具目录以 1.0 的 `operationId` 关联模型使用的工具名。
- 调整 A2UI 组件后重新导出客户端目录和[模型可读的组件说明](../../agent-service/skills/a2ui/SKILL.md)。两份生成物共用[组件目录定义](../../agent-service/src/campusbridge_agent/ui/catalog.py)。

```bash
cd agent-service
uv run --locked python scripts/generate_business_client.py
uv run --locked python scripts/generate_ui_catalog.py
git diff -- src/campusbridge_agent/clients/generated src/campusbridge_agent/ui/campus_catalog.json skills/a2ui
```

### 3.2 持续集成

工作分支推送助手服务、Skills、业务接口定义、测试部署配置或相关 CI 配置的变更时，GitHub Actions 运行[助手服务检查](../../.github/workflows/agent-service.yml)。主分支由[统一 CI](../../.github/workflows/ci.yml) 调用同一套检查，[触发范围](../../.github/filters.yml)还包括双服务联调依赖的 1.0 服务、数据库配置和演示数据。

流水线核对生成文件，执行完整离线验收，并从空库启动助手镜像检查健康接口。运行摘要列出测试数量和行、分支覆盖率，`agent-service-reports` 提供 JUnit 和覆盖率报告。
