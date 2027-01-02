# CampusBridge 2.0 助手服务开发与运行

`agent-service/` 使用 Python 3.13 和 uv。业务接口由 1.0 的 `core-service` 提供，启动方法见[业务服务开发与运行](../../core/development.md)。客户端请求、事件及恢复示例见[助手接口指南](../api-guide.md)。

## 1. 环境配置

[开发环境](../../../deploy/dev/docker-compose.yml)和[测试环境](../../../deploy/test/docker-compose.yml)均使用 `pgvector/pgvector:pg16`，数据库名为 `campusbridge_agent`，默认分别监听 `127.0.0.1:5432` 和 `127.0.0.1:5433`。按[开发环境示例](../../../deploy/dev/.env.example)配置 `deploy/dev/.env` 后，从仓库根目录启动助手数据库。

```bash
docker compose -f deploy/dev/docker-compose.yml up -d --wait agent-postgres
```

配置通过环境变量或本地 `agent-service/.env` 提供。凭据仅存于本机或部署平台的密钥配置中。配置模型用 `SecretStr` 等保密类型承载密钥和密码，含密码的数据库连接串在对象展示、日志和配置序列化时隐藏凭据。

| 变量 | 用途 |
| --- | --- |
| `AGENT_DATABASE_URL` | 必填。使用 `postgresql://用户名:密码@主机:端口/数据库名`，连接信息中的保留字符按 URL 规则编码 |
| `JWT_SECRET` | 必填。与 1.0 业务服务一致，至少 32 字节 |
| `BUSINESS_API_BASE_URL` | 业务服务根地址，默认 `http://127.0.0.1:8080`，客户端自动拼接 `/api/v1` |
| `BUSINESS_HEALTH_CHECK` | 设为 `true` 时健康接口一并探测业务服务，默认关闭 |
| `MAIN_AGENT` | 对话和长对话摘要共用的模型。未配置时可管理会话、检查服务，启动推理返回 503。兼容接口缺少模型规格时，在 JSON 中用 `max_input_tokens` 指定实际输入上限 |
| `EMBEDDING`、`EMBEDDING_DIMS` | OpenAI 兼容的向量模型及维度，默认 1,536 维。需与数据库向量列及所选模型一致 |
| `MEMORY_EXTRACTION` | 可选，Mem0 提取记忆所用的模型，默认复用 `MAIN_AGENT`。提取与向量模型均可用时启用长期记忆 |
| `MEMORY_EXTRACTION_TURNS`、`MEMORY_IDLE_SECONDS` | 长期记忆提取的触发轮数和空闲秒数，默认分别为 5 和 1,800。达到任一条件后，后台读取[最近几轮有效对话](context-engineering.md#32-后台批量提取) |
| `LANGFUSE_PUBLIC_KEY`、`LANGFUSE_SECRET_KEY`、`LANGFUSE_BASE_URL` | 自托管 Langfuse 项目凭据与服务地址。追踪保留调用、耗时和用量等信息，屏蔽输入输出正文 |

对话模型使用 JSON 对象，`provider` 支持 `openai` 和 `anthropic`，默认 `openai`。向量配置使用同样的 `name`、`api_key` 和可选的 `base_url` 字段。

使用支持[图片工具结果](https://developers.openai.com/api/docs/guides/function-calling)的 OpenAI Responses 端点时，在对话模型配置中设置 [`"use_responses_api": true`](https://docs.langchain.com/oss/python/integrations/chat/openai)。省略时沿用 SDK 的端点选择。下面的示例使用占位值。

```dotenv
MAIN_AGENT='{"provider":"openai","name":"chat-model","api_key":"replace-me","base_url":"https://model.example.invalid/v1"}'
EMBEDDING='{"name":"embedding-model","api_key":"replace-me","base_url":"https://model.example.invalid/v1"}'
```

## 2. 初始化与启动

从仓库根目录执行以下命令。Agent Service 以单实例、单 Uvicorn worker 运行，不同会话可以并发执行。服务进程管理活跃会话，客户端断线后任务继续执行。PostgreSQL 保存待处理输入和 LangGraph 检查点。进程重启后，记忆提取重新计数和计时，未触发的提取可以丢失。

```bash
cd agent-service
uv sync --locked
uv run --locked alembic upgrade head
uv run --locked uvicorn campusbridge_agent.main:app --host 127.0.0.1 --port 8000
```

`GET http://127.0.0.1:8000/api/agent/v1/health` 检查 PostgreSQL 和 pgvector。交互式接口说明位于 `/docs`。使用项目[容器镜像](../../../agent-service/Dockerfile)时，入口命令自动执行 `alembic upgrade head`。

| 数据 | 管理方式 |
| --- | --- |
| 会话目录、待处理输入、账号设置、内嵌界面和 Canvas | 由[初始化脚本](../../../agent-service/migrations/versions/0001_agent_schema.py)统一建表。会话索引存于 `agent_threads`，[会话输入](architecture.md#会话输入的保存与消费)逐条存于 `agent_pending_inputs`，两种界面共用 `agent_surfaces`，通过 SQLAlchemy Core 读写 |
| 消息、Steer 消费位点、工具调用与结果、摘要进度与中断 | LangGraph PostgreSQL Checkpointer 在启动时初始化和升级 |
| 跨会话记忆 | Mem0 OSS 使用 PostgreSQL 的 `agent_memories` 集合及关联索引。SDK 的近期消息与变更历史使用内存 SQLite，会话原文由 Checkpointer 持久化。详见[上下文工程设计](context-engineering.md) |

开发阶段直接在这份初始化脚本中修改表结构，用空库执行 `alembic upgrade head`，启用 `vector` 扩展并创建应用表。数据库账号权限不足时，由管理员预先启用扩展。

## 3. 验证与生成文件

在仓库根目录按验证范围选择入口。

| 验证范围 | 命令 |
| --- | --- |
| 单元测试，验证认证、工具契约、消息和流式事件等 | `(cd agent-service && uv run --locked pytest tests/unit)` |
| 指定集成测试，例如记忆提取与召回 | `bash agent-service/test-postgres.sh tests/integration/test_memories.py` |
| 对接真实 1.0 服务 | `bash agent-service/test-postgres.sh tests/integration/test_core_service.py` |
| 完整验收 | `bash agent-service/test-postgres.sh` |

单元测试可直接在本地运行。集成测试脚本通过 Docker 启动独立的 PostgreSQL 和 pgvector，执行初始化脚本。双服务测试另行启动 Java 业务服务、MySQL 和 Redis，验证账号权限、版本冲突、写入结果与图片访问。脚本退出时清理临时环境。传入 pytest 路径或 `-k` 筛选表达式即可定向验证。

完整验收包含 Ruff 格式与静态检查、Pyright、单元和集成测试、Alembic 元数据比对。在 `agent-service/reports/` 中查看 `pytest.xml`、`coverage.xml` 和 `html/index.html`。覆盖率统计助手服务源码的行和分支，排除 OpenAPI 生成的客户端。

离线测试使用应用默认值和测试夹具提供的配置，模型和向量服务分别由脚本模型和本地向量替身代替。供应商 SDK 测试使用模拟 HTTP 响应，检查实际请求体和事件转换。脚本模型验证指定调用的参数、授权和回执。模型能否自行选择目标、切换任务和处理不确定结果，按[核心能力验收条件](../srs.md#48-核心能力验收条件)另行评测。

`CAMPUSBRIDGE_REAL_MODEL_SMOKE=1 bash agent-service/test-postgres.sh -k test_configured_main_model` 单独验证真实主模型的流式响应，需配置 `MAIN_AGENT`，并按模型供应商规则计费。

### 3.1 生成文件

- 修改助手 HTTP 接口后，运行 `uv run --locked python scripts/export_openapi.py` 导出[助手 OpenAPI](../openapi.yaml)，与接口实现一并提交。导出只读取 FastAPI 路由和模型，无需启动数据库或模型服务。
- [业务接口定义](../../openapi.yaml)、[业务工具目录](../../../agent-service/src/campusbridge_agent/tools/catalog.py)中的接口映射或[资源 URI 模板](../../../agent-service/scripts/generate_business_client.py)变化时，重新生成 Python 客户端和工具绑定。工具目录以 1.0 的 `operationId` 关联模型使用的工具名。
- 调整 A2UI 组件后重新导出客户端目录和[模型可读的组件说明](../../../agent-service/skills/a2ui/SKILL.md)。两份生成物共用[组件目录定义](../../../agent-service/src/campusbridge_agent/ui/catalog.py)。

```bash
cd agent-service
uv run --locked python scripts/generate_business_client.py
uv run --locked python scripts/generate_ui_catalog.py
uv run --locked python scripts/export_openapi.py
git diff -- ../docs/agent/openapi.yaml src/campusbridge_agent/clients/generated src/campusbridge_agent/ui/campus_catalog.json skills/a2ui
```

### 3.2 持续集成

推送到 `main` 时，[统一 CI](../../../.github/workflows/ci.yml) 按[变更路径](../../../.github/filters.yml)决定是否运行助手服务检查。检查范围包括助手服务和 Skills、助手与业务接口定义、双服务联调依赖的 1.0 服务、测试部署配置、演示数据及相关 CI 配置。

流水线核对生成文件，执行完整离线验收，并从空库启动助手镜像检查健康接口。类型检查范围见[类型与契约检查](#33-类型与契约检查)。运行摘要列出测试数量和行、分支覆盖率，`agent-service-reports` 提供 JUnit 和覆盖率报告。

### 3.3 类型与契约检查

本地完整验收与 `main` 分支 CI 应共用以下检查要求。Pyright 以 `typeCheckingMode = "strict"` 为基准，测试按下表划分检查范围。Ruff 在 `extend-select` 中启用 `ANN401`，设置 `allow-star-arg-any = true`，允许框架回调的可变参数接收动态值。

| 范围 | 检查要求 |
| --- | --- |
| 应用手写源码 | Pyright `strict` |
| 手写生成脚本、Alembic 环境和初始化脚本 | Pyright `strict` |
| 测试夹具、模拟模型、请求和断言等公共设施 | 至少 `standard`，按模块逐步纳入 `strict` |
| 测试用例 | 至少 `standard` |
| OpenAPI 自动生成的客户端和工具绑定 | 通过[重新生成](#31-生成文件)、差异检查与契约测试验证 |

- **固定结构。** 模块间传递固定结构时使用 Pydantic 模型、`TypedDict` 或 `dataclass`。例如提问卡在运行时沿用 `QuestionCard`，记忆检索条目保留编号、正文和时间的明确类型。到序列化边界再转换为 JSON。
- **有限取值。** 业务状态、角色、操作和执行结果使用 `StrEnum`，优先复用 OpenAPI 生成的枚举与响应模型。可辨识联合的标签沿用 `Literal`。工具回执与历史展示共用同一套结果类型。
- **动态数据。** A2UI 绑定值和开放的 JSON 载荷使用 `JsonValue` 等明确类型。动态工具注册、框架回调或第三方 SDK 声明不足时，将 `Any`、`cast()` 和检查豁免限定在相应适配处，注明具体依据。
- **接口边界。** 应用自有输入采用统一的 Pydantic 基类，使用 `camelCase` 字段名和 `extra="forbid"`。AG-UI 与 A2UI 的协议字段沿用 SDK 定义。契约测试覆盖非法字段、消息数量和触发条件互斥，核对流式回执与历史展示的一致性。

### 3.4 会话控制与消息交接验证

- **会话运行。** 用独立窗口发起请求，验证互斥、断线后继续执行及等待时跨窗口答复。并行中断只答一项后直接按会话停止。在终止事件送达而 SSE 尚未关闭时发起下一项操作，核对停止与中断交接期间的历史和继续执行结果。
- **追加与停止。** 在同一会话连续追加文字、图片和业务引用，穿插另一会话的输入。核对每个会话的消费顺序、消息编号与附件。覆盖同步提问、审批、Stop 和 Continue。并行工具中途停止时，检查已开始的工具都有实际结果，后续调用与推理未执行。
- **消费位点与恢复。** 分别在读取消息后但尚未保存检查点时、已保存检查点但尚未清理队列时终止进程。重启后核对消息历史和 `input_offset`。前一种情况应从旧位点重新读取，后一种情况应沿用已保存的消息。检查时间线和恢复后的模型输入中原始消息和每条补充消息都只出现一次。
- **工具执行中断。** 在业务请求发出、结果返回前终止执行进程，分别用新消息、Continue 和并行中断答复恢复。核对实际请求次数、授权决定、工具调用与结果的配对关系，确认已完成的结果和待答中断均保留，缺少结果的写入标为结果不明。
- **队列清理。** 在历史读取期间触发收尾清理，再模拟清理失败，分别验证历史完整性和后续消费顺序。下一次执行收尾时核对删除范围，仅清理当前会话已持久化位点及之前的行，保留未消费消息和其他会话的记录。
