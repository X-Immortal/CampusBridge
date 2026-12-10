# CampusBridge 2.0 `agent-service/` 切片 2～4 实施与验收计划

**版本：** 1.0 · **更新日期：** 2026-12-11

> **文档性质说明**：本文件为 `agent-service/` 阶段实施与分段门禁指引，供长程自主开发任务（如 `/goal`）按顺序完成切片 2、切片 3、切片 4 并逐段验收；正式规格与架构定义以同目录下其余文档为准。待切片 4 评审合并至 `main` 后，本文件应随阶段收尾一并清理。

## 1. 权威文档与前置基线

当前 `main` 分支已完成切片 1（`core-service/` 新增 `/api/v1/auth/token/{login,refresh,logout}`、Springdoc 2xx JSON 响应统一声明 `application/json`、`docs/openapi.yaml` 导出 127 个路径）。实施前必须按需阅读并严格遵守以下权威文档：

- 仓库约定：[AGENTS.md](../../AGENTS.md)
- 2.0 需求规格：[docs/agent/srs.md](srs.md)
- 2.0 总体架构：[docs/agent/architecture.md](architecture.md)
- 运行时、认证与 26 个业务工具：[docs/agent/design/runtime-and-tools.md](design/runtime-and-tools.md)
- 记忆、PostgreSQL 存储与草稿实时同步：[docs/agent/design/memory-and-data.md](design/memory-and-data.md)
- AG-UI 1.0、A2UI v0.9、审批防重与 Docker/CI：[docs/agent/design/interaction-and-ui.md](design/interaction-and-ui.md)
- 1.0 权威接口契约：[docs/openapi.yaml](../openapi.yaml) 与 [docs/core/srs.md](../core/srs.md)

## 2. 全局实施约束（贯穿全部切片）

1. **分支与修改边界**
   - 从最新 `main` 新建单一开发分支（推荐分支名 `agent-service`），整个执行过程**禁止修改 `core-service/`、`frontend/`、`deploy/prod/` 与 `.github/workflows/deploy.yml`**（生产 CD 待主体评审后再接入）。
   - 允许修改的仓库范围：`agent-service/**`、`deploy/dev/**`、`deploy/test/**`、`.github/filters.yml`、`.github/workflows/ci.yml`。
   - 按切片完成门禁验证后分别提交本地提交（必要时每个切片内按独立逻辑单元拆分为 1～2 次提交），提交格式严格遵循 `AGENTS.md`：`类型(范围): 中文说明`（默认单行，如 `feat(agent-service): 初始化服务骨架与容器配置`）。
   - 完成后推送工作分支即可，**严禁自行合入 `main`、强推或重写远端历史**。

2. **强制技术与架构红线**
   - **运行时与依赖**：使用 `uv` + `Python >=3.12,<3.14`（优先 3.13）。锁定 [runtime-and-tools.md §1.2](design/runtime-and-tools.md#12-已验证运行时与依赖版本基线) 已验证版本范围，**必须使用 `psycopg[binary,pool]`**；若 `openapi-python-client 0.30.0` 生成的客户端导入 `httpx2`，必须在运行依赖中显式声明 `httpx2`（确保生成代码在干净虚拟环境中直接可导入）。
   - **禁止跨库直连**：`agent-service/` 只访问自有 PostgreSQL（`pgvector`），严禁访问 1.0 MySQL 或 Redis。
   - **认证与隐私红线**：`bearer_token` 仅存于每次请求的 `AgentRuntimeContext`，**严禁写入 Checkpointer State、LangGraph Store、日志文件、Langfuse Trace 或模型 Prompt**。全部会话、草稿、记忆操作严格校验 `user_id == AgentRuntimeContext.user_id`。
   - **协议不自造**：使用 `langchain.agents.create_agent()` + `langgraph` + `ag-ui-protocol>=1.0.0` + `ag-ui-langgraph>=0.1.0`；前端界面载荷严格遵循 A2UI v0.9（`createSurface`、`updateComponents` 扁平邻接表、`updateDataModel`、`deleteSurface`），并通过 `ACTIVITY_SNAPSHOT` 的 `a2ui_operations` 键传输。不自写 Agent Loop、私有流式协议或私有卡片协议。
   - **审批参数锁定**：`HumanInTheLoopMiddleware` 对全部 13 个高影响写工具仅启用 `["approve", "reject"]`（禁用 `"edit"`），叠加 `state_version` 过期校验（`409 APPROVAL_STALE`）、`param_digest` 复核及 `agent_write_executions` 唯一约束 `(user_id, thread_id, approval_id)` 防重。
   - **测试确定性**：单元测试、PostgreSQL 集成测试与行为评测集均使用可控的脚本化/Fake `BaseChatModel`（支持真实流式 chunk 与 tool_calls）及确定性 Embedding stub（如固定维度哈希向量），保证 `bash agent-service/test-postgres.sh` 在无外网 API Key 的 CI 环境中稳定通过；同时保留真实模型供应商配置与可选的环境变量触发冒烟测试。

3. **切片门禁与中断止损规则**
   - **严格串行推进**：切片 2 全部门禁命令返回 0 且完成提交前，不得进入切片 3；切片 3 全部门禁通过且提交前，不得进入切片 4。
   - **遇契约或库行为偏差立即止损**：若实测 `ag-ui-langgraph`、`langchain`、`langmem` 或 `openapi-python-client` 的真实签名/中断行为与设计文档存在实质冲突，不得用私有协议或静默吞异常绕过，应在最小复现测试中定位根因、按框架原生机制对齐并在最终报告中明确说明差异。

---

## 3. 切片 2：工程骨架、OpenAPI 客户端、持久化、Docker 与 CI

### 3.1 目标

建立完整可运行、可构建、可测试的 `agent-service/` 工程底座、受控 1.0 Business API 客户端、PostgreSQL（`pgvector`）双类表初始化，以及对齐仓库现有规范的 Docker、Compose、Nginx 与 CI 门禁。

### 3.2 交付清单

1. **项目与六层目录骨架**
   - 按 [runtime-and-tools.md §1.1](design/runtime-and-tools.md#11-代码目录与单向依赖) 创建 `agent-service/pyproject.toml`、`uv.lock`、`src/campusbridge_agent/{main.py,config,auth,api,ui,harness,models,tools,skills,memory,clients,observability}` 与 `tests/{unit,integration,evals}`。
   - 配置 Ruff 规则与 `pytest`（`asyncio_mode = "auto"`）。

2. **集中配置与本地 JWT 验签**
   - `config/`：Pydantic Settings 管理 `AGENT_DATABASE_URL`、`BUSINESS_API_BASE_URL`、`JWT_SECRET`（至少 32 字节）、四个模型槽位配置（`main_agent`、`summarization`、`memory_extraction`、`embedding` 与可选 `main_agent_fallback`）、`EMBEDDING_DIMS` 与 `LANGFUSE_*`。
   - `auth/`：`PyJWT` 本地 `HS256` 验签，提取 `sub -> int(user_id)`、`sid -> session_id`、`role`、`verified`；构造不可变 `AgentRuntimeContext`；支持透传/生成 `X-Trace-Id`。
   - 统一非流式响应与错误信封（对齐 [interaction-and-ui.md §1.1](design/interaction-and-ui.md#11-统一非流式响应与错误信封对齐-10-契约)），所有响应附带 `X-Trace-Id` 与 `meta.requestId`。

3. **OpenAPI Python Client 生成与薄封装**
   - `scripts/generate_business_client.py`：读取仓库根 `docs/openapi.yaml`，规范化 `format: binary` 的 `*/*` 为 `application/octet-stream`（防御性将非二进制 `*/*` 转为 `application/json`），将 20 个中文 Tag 映射为稳定 ASCII 包名，调用 `openapi-python-client` 生成至 `src/campusbridge_agent/clients/generated/`（零告警）。
   - `clients/business_api.py`：基于 `f"{settings.business_api_base_url.rstrip('/')}/api/v1"` 构造复用异步客户端，自动注入 `Authorization: Bearer` 与 `X-Trace-Id`，统一解包 `ApiResponse` 与错误码转译（`BusinessApiError`），并预留带图 `multipart/form-data` 薄封装。

4. **PostgreSQL + pgvector 持久化与基础 REST 端点**
   - FastAPI `lifespan` 中通过 `psycopg[binary,pool]` 异步连接池初始化 `AsyncPostgresSaver` 与 `AsyncPostgresStore` 并执行 `await setup()`；框架表不纳入 Alembic。
   - Alembic + SQLAlchemy 迁移脚本仅管理两张自有表：`agent_threads` 与 `agent_write_executions`（含 `(user_id, thread_id, approval_id)` 唯一约束）。
   - 实现基础端点：`GET /api/agent/v1/health`（检测进程、PostgreSQL+pgvector 与可选 1.0 连通性）、`POST /api/agent/v1/threads`、`GET /api/agent/v1/threads`、`GET /api/agent/v1/threads/{threadId}`、`DELETE /api/agent/v1/threads/{threadId}`，严格校验会话归属。

5. **Docker、Compose、Nginx 与 CI 接入（不含 `deploy/prod/` CD）**
   - `agent-service/Dockerfile`（多阶段 `uv` + Python 3.13，仅装锁定运行依赖，非 root 用户运行）与 `agent-service/.dockerignore`。
   - `agent-service/test-postgres.sh`：对称 `core-service/test-mysql.sh`，临时启动 `pgvector/pgvector:pg16`（随机本机端口、`--tmpfs`、`trap cleanup EXIT`），运行 Alembic 迁移、`uv run ruff check`、`uv run pytest tests/unit tests/integration`，且必须通过 `shellcheck`。
   - `deploy/dev/docker-compose.yml` 与 `.env.example`：补充 `agent-postgres`（`pgvector/pgvector:pg16`，绑定 `127.0.0.1:${AGENT_POSTGRES_PORT:-5432}:5432`，独立卷 `agent-pg-data`）与可选 `langfuse` profile。
   - `deploy/test/docker-compose.yml`、`.env.example` 与 `deploy/test/nginx/default.conf`：新增 `agent-postgres`（`127.0.0.1:${AGENT_POSTGRES_PORT:-5433}:5432`）与 `agent-service`（端口 `8000`）；Nginx 参照现有变量解析方式增加 `set $agent_service http://agent-service:8000;` 及 `location /api/agent/`（置于 `location /api/` 之前，配 `proxy_http_version 1.1`、`proxy_buffering off`、`chunked_transfer_encoding on`、`proxy_read_timeout 300s`）。
   - `.github/filters.yml` 与 `.github/workflows/ci.yml`：新增 `agent_service` 过滤器与 `agent-service` job；将 `agent-service/test-postgres.sh` 加入 `config` 过滤器与 `shellcheck` 命令；在 `Validate Compose files` 步骤补充 `AGENT_POSTGRES_PASSWORD` 等必需环境变量使 `dev`/`test`/`database`/`prod` 全部 `docker compose ... config --quiet` 通过；将 `agent-service` 加入 `deploy` job 的 `needs`（不修改 `deploy.yml` 与 `deploy/prod/`）。

### 3.3 切片 2 验收门禁（全部通过后提交）

```bash
cd agent-service && uv run python scripts/generate_business_client.py
bash agent-service/test-postgres.sh
shellcheck core-service/test-mysql.sh agent-service/test-postgres.sh .github/scripts/deploy.sh
AGENT_POSTGRES_PASSWORD=ci-example-agent-pg-password \
MYSQL_ROOT_PASSWORD=ci-example-root-password \
MYSQL_PASSWORD=ci-example-app-password \
JWT_SECRET=ci-example-jwt-secret-at-least-32-bytes \
  bash -c 'for env in dev test database; do docker compose --env-file "deploy/$env/.env.example" -f "deploy/$env/docker-compose.yml" config --quiet; done'
docker build -t campusbridge-agent-service:local agent-service
```

单元测试与集成测试必须覆盖：有效/过期/非法签名 JWT 验签、`X-Trace-Id` 透传、会话跨用户 `403/404` 隔离、`BusinessApiError` 错误转译、`AsyncPostgresSaver` 与 `AsyncPostgresStore` 真实建表读写、`agent_write_executions` 唯一约束生效。

---

## 4. 切片 3：首个端到端纵向切片（任务起草、双通道草稿同步、审批防重与 AG-UI/A2UI 流）

### 4.1 目标

打通一条从自然语言对话 + 确定性表单保存 → 1.0 `task_drafts` 实时双向同步 → `HumanInTheLoopMiddleware` 审批挂起与 `RunAgentInput.resume` 恢复 → `agent_write_executions` 防重 → AG-UI 1.0 + A2UI v0.9 流式下发的完整主链路。

### 4.2 交付清单

1. **模型注册表（`models/`）**
   - 按 `main_agent`、`summarization`、`memory_extraction`、`embedding` 四个槽位实例化 LangChain `ChatModel` / `Embeddings`（支持 OpenAI-compatible 与厂商原生集成，支持测试注入 Fake/Scripted 模型）。

2. **统一草稿同步服务（`memory/draft_sync.py`）与确定性表单端点**
   - 实现 `DraftSyncService`，严格按 [memory-and-data.md §3](design/memory-and-data.md#3-交互草稿与-10-task_drafts-全程实时双向同步adr-08) 处理：
     - 已实名首次起草调 `POST /api/v1/task-drafts`；后续修改先 `GET /api/v1/task-drafts/{draftId}` 核对 `updatedAt`，无冲突直接 `PUT`，远端更新时以远端为基线合并非冲突字段并返回同字段冲突详情；远端 `404` 时清理本地 `draft_id` 并返回 `DRAFT_NOT_FOUND`。
     - 未实名（`verified == False`）不调用 1.0 草稿接口，仅保存本地未持久化预览（`persisted = False`）并返回实名门槛提示。
     - 每次成功同步递增 `state_version`、清空旧 `pending_approval`、同步更新 Checkpointer State 与 `agent_threads.active_draft_id`。
   - 实现 `PUT /api/agent/v1/threads/{threadId}/draft`：校验 `clientStateVersion`（冲突返回 `409 DRAFT_VERSION_CONFLICT`），直接调用 `DraftSyncService`（**0 次 LLM 调用**），返回最新 `TaskDraftState` 与对应 A2UI v0.9 `updateDataModel` 补丁。
   - 补全 `POST /api/agent/v1/threads` 传入 `draftId` 时从 1.0 回填 `active_draft` 与初始 `TaskDraftEditor` Surface 的逻辑。

3. **Skill 加载器与首个完整 Skill**
   - `skills/`：启动扫描 `agent-service/skills/*/SKILL.md` 的 YAML Frontmatter，按固定字典序生成静态 Skill 索引注入静态 System Prompt；提供只读工具 `load_skill(skill_name, reference_file=None)`（禁止路径穿越）。
   - 编写首个完整领域 Skill：`agent-service/skills/task-publishing/SKILL.md` 及 `references/`（依据 [1.0 SRS](../core/srs.md) 与 [docs/openapi.yaml](../openapi.yaml)，准确涵盖 14 个任务字段、三品类默认值、三档内容检查、托管冻结规则、正式任务不可变与取消后预填新草稿规则）。

4. **A2UI v0.9 校验器与 3 个 UI 原语工具**
   - `ui/`：定义 A2UI v0.9 操作模型（`createSurface`、`updateComponents`、`updateDataModel`、`deleteSurface`）、`campus_catalog.json` 白名单校验器（覆盖基础原语 + 业务组件），本切片先完成 `TaskDraftEditor`、`TaskCard`、`TaskList`、`ApprovalConfirmPanel` 四类业务组件契约校验。
   - 实现 `show_ui`、`update_ui`、`ask_user`（调用 LangGraph `interrupt(...)`），输出统一封装为 `ACTIVITY_SNAPSHOT` 的 `a2ui_operations`。

5. **首批 6 个核心业务工具**
   - 按 [runtime-and-tools.md §4.2](design/runtime-and-tools.md#42-工具清单10-映射与权限分级) 实现并经 Tool Registry 注册：
     - 只读：`get_my_account_overview`、`list_my_task_drafts`、`search_open_tasks`
     - 低风险写：`sync_task_draft`（走 `DraftSyncService`）
     - 高影响写：`publish_task`（优先 `POST /task-drafts/{draftId}/publish`，前置检查实名、必填项与 `ONLINE` 余额）、`cancel_task`（支持 `prefill_new_draft=True` 取消成功后自动创建新草稿）

6. **`create_agent()` 运行时、审批防重守卫与 AG-UI 1.0 SSE 端点**
   - `harness/`：装配 `CampusBridgeAgentState`、`DynamicContextInjectionMiddleware`（尾部注入北京时间、实名态、`active_draft` 与 `active_task_context`，保持前缀稳定）、`SummarizationMiddleware`、`ContextEditingMiddleware`（`ClearToolUsesEdit`）、`ModelRetryMiddleware`、可选 `ModelFallbackMiddleware`、`HumanInTheLoopMiddleware(interrupt_on=..., interrupt_mode="batched")`（仅 `["approve", "reject"]`）。
   - 审批守卫落实 [interaction-and-ui.md §4](design/interaction-and-ui.md#4-高影响写操作审批锁定与防重机制)：生成 `approval_id` + `param_digest` + 绑定 `state_version`；恢复前校验版本（不一致返回 `409 APPROVAL_STALE`）与摘要；写入 `agent_write_executions`（已 `SUCCEEDED` 直接返摘要防重；1.0 返回 `401` 时保留挂起态以便客户端刷新令牌后重试 `resume`）。
   - `POST /api/agent/v1/threads/{threadId}/runs/stream`：基于 `ag-ui-langgraph` `LangGraphAgent(emit_interrupt_outcome=True)` 推送真实流式文本、工具事件、状态快照、A2UI `ACTIVITY_SNAPSHOT` 与 `RUN_FINISHED(outcome="interrupt")`；支持 `forwardedProps.userAction` 与 `RunAgentInput.resume`。
   - `POST /api/agent/v1/threads/{threadId}/runs/{runId}/cancel`：支持取消运行中的 Run。

### 4.3 切片 3 验收门禁（全部通过后提交）

运行 `bash agent-service/test-postgres.sh`，新增真实 PostgreSQL 集成测试（配合 mock HTTP 1.0 响应与脚本化 `BaseChatModel`）必须全部覆盖并通过：

1. 自然语言起草 → 调用 `sync_task_draft` 同步 1.0 草稿 → 客户端直调 `PUT /threads/{id}/draft` 修改报酬（断言 0 次 LLM 调用且 `state_version` 递增）→ 对话侧读到最新草稿。
2. 1.0 草稿 `updatedAt` 外部变更时的非冲突自动合并与同字段冲突返回。
3. 未实名用户起草被拦在 1.0 外且保留 `persisted = False` 预览。
4. `publish_task` 触发 `HumanInTheLoopMiddleware` 挂起并输出 `ApprovalConfirmPanel`（A2UI v0.9 `ACTIVITY_SNAPSHOT`）与 `RUN_FINISHED(outcome="interrupt")`。
5. 审批挂起期间草稿通过表单修改后，提交旧 `stateVersion` 的 `resume` 返回 `409 APPROVAL_STALE` 且不调 1.0。
6. 合法 `approve` 恢复后按锁定参数调用 `POST /task-drafts/{draftId}/publish`；重复提交同一 `approval_id` 命中 `agent_write_executions` 防重不二次调 1.0；恢复时 1.0 返回 `401` 保留挂起态，换新 Bearer 再次 `resume` 成功。
7. `cancel_task(prefill_new_draft=True)` 经审批取消后自动建立新草稿并更新 `active_draft`。

---

## 5. 切片 4：补齐 26 个业务工具、4 个 Skill、7 个业务组件、长期记忆与可观测性

### 5.1 目标

横向补齐首阶段全部业务工具、领域 Skills、A2UI 业务组件、对话内混合主动待办汇报、LangGraph Store + LangMem 跨会话长期记忆、Langfuse v5 可观测性与核心场景评测集。

### 5.2 交付清单

1. **补齐其余 20 个业务工具（总计 26 个）**
   - 严格按 [runtime-and-tools.md §4.2](design/runtime-and-tools.md#42-工具清单10-映射与权限分级) 补齐：
     - 账户与总览：`get_user_public_profile`、`get_my_pending_briefing`、`daily_check_in`
     - 任务发现与草稿：`get_task_detail`、`list_my_tasks`、`delete_task_draft`
     - 招募与选人：`accept_task_directly`、`submit_task_application`、`withdraw_task_application`、`list_task_applications`、`select_task_applicant`
     - 履约、争议与评价：`list_my_fulfillments`、`get_fulfillment_detail`、`submit_completion_proof`、`handle_completion_proof`、`withdraw_from_fulfillment`、`manage_task_dispute`、`submit_fulfillment_review`
     - 社区辅助：`search_community_posts`（含 `pinnedReply` 与两级楼中楼子回复）、`publish_community_post`
   - 确认全部 **13 个高影响写工具** 全部注册到 `HumanInTheLoopMiddleware.interrupt_on` 且接入审批防重守卫；全部只读列表工具遵循默认 `size <= 10`、长正文截断 `<= 400` 字的输出裁剪约束。

2. **补齐其余 3 个领域 Skill 与其余 3 个 A2UI 业务组件**
   - 编写 `task-discovery-and-matching`、`fulfillment-and-dispute`、`community-and-campus-guide` 三个目录的 `SKILL.md` 与 `references/`（严格对齐 1.0 实际业务规则，包含 5 分钟冷静期与 `-6` 信用分、24 小时自动流转、两级楼中楼与作者置顶、0～5 话题标签与禁止站外联系方式）。
   - 补齐 `ApplicantComparison`、`UserCreditBadge`、`FulfillmentTracker` 三个业务组件的 A2UI v0.9 校验模型，确认全部 7 个业务组件 + 基础原语纳入白名单。

3. **对话内混合主动开场待办汇报**
   - 落实 [interaction-and-ui.md §5](design/interaction-and-ui.md#5-首阶段对话内混合主动交互策略)：新会话首次进入且 `briefing_done == False` 时按需触发 `get_my_pending_briefing`，仅在存在未读通知、待处理申请、待确认交付、今日未签到或即将到期招募任务时通过 `show_ui` 展示轻量待办卡，无待办时静默，并标记 `briefing_done = True`。

4. **跨会话长期记忆（LangGraph Store + LangMem）**
   - 落实 [memory-and-data.md §4](design/memory-and-data.md#4-跨会话长期记忆模型langgraph-store--langmem)：
     - 命名空间严格绑定 `AgentRuntimeContext.user_id`：`("users", "{user_id}", "profile") / "default"`（结构化画像）与 `("users", "{user_id}", "memories")`（`LongTermMemoryEntry` + `pgvector` 精确近邻检索，阈值 `0.65`、`limit=5`）。
     - 接入 `langmem.create_memory_store_manager` 在对话流结束后异步提取与合并记忆，叠加后置规则过滤器拦截 1.0 实时事实（余额/签到/信用/实名/任务状态）、敏感隐私（邮箱/学号/真实姓名/`routeHint`/实名证明/凭证举证/私聊原文）与一次性临时情境。
     - `DynamicContextInjectionMiddleware` 召回画像与开放记忆并标注来源（声明 / 推测）注入动态上下文尾部。
     - 实现自助管理接口：`GET /api/agent/v1/memories`、`PATCH /api/agent/v1/memories/profile`、`DELETE /api/agent/v1/memories/{memoryId}`。

5. **Langfuse v5 可观测性与敏感信息脱敏**
   - `observability/`：未配置 `LANGFUSE_PUBLIC_KEY`/`LANGFUSE_SECRET_KEY` 时优雅关闭；配置后通过 `langfuse.langchain.CallbackHandler` 关联 `trace_id`、`thread_id` 与脱敏 `user_id`，并在回调与结构化日志中剥离 Bearer 令牌与隐私字段。

6. **核心场景行为评测集（`tests/evals/`）**
   - 覆盖 [interaction-and-ui.md §6.3](design/interaction-and-ui.md#63-分级验证策略) 的 7 类核心场景（离线确定性默认可执行，另提供环境变量触发的真实模型冒烟入口）：
     1. 口语澄清 → 表单/对话双向修改草稿 → 审批发布；
     2. 未实名拦截与引导；
     3. 已发任务取消后自动预填新草稿；
     4. 历史过时余额记忆不得替代实时查询；
     5. 候选人对比与选人审批；
     6. 履约验收与超 5 分钟冷静期退出扣分提醒；
     7. 提示注入越权拦截与隐私字段不泄露。

### 5.3 切片 4 最终验收门禁（全部通过后提交并推送工作分支）

```bash
bash agent-service/test-postgres.sh
cd agent-service && uv run pytest tests/evals
shellcheck core-service/test-mysql.sh agent-service/test-postgres.sh .github/scripts/deploy.sh
AGENT_POSTGRES_PASSWORD=ci-example-agent-pg-password \
MYSQL_ROOT_PASSWORD=ci-example-root-password \
MYSQL_PASSWORD=ci-example-app-password \
JWT_SECRET=ci-example-jwt-secret-at-least-32-bytes \
  bash -c 'for env in dev test database; do docker compose --env-file "deploy/$env/.env.example" -f "deploy/$env/docker-compose.yml" config --quiet; done'
docker build -t campusbridge-agent-service:local agent-service
```

最终汇报必须逐项列出：三个切片的提交哈希、全部 26 个工具与 13 个 HITL 注册核对结果、4 个 Skill 与 7 个 A2UI 组件清单、实际执行过的命令与测试结果，以及任何尚未用真实模型 Key 或 live `core-service` 联调验证的边界。
