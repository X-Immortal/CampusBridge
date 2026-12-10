# Agent 运行时、认证衔接与业务工具详细设计

**版本：** 1.3 · **更新日期：** 2026-12-11

**用途：** 依据 [2.0 总体架构设计](../architecture.md) 与 [1.0 OpenAPI 契约](../../openapi.yaml)，定义 Python Agent Service（`agent-service/`）的代码组织、已验证依赖基线、1.0 原生客户端刷新认证精确契约、OpenAPI Python Client 生成与规范化规则、首阶段精选业务工具目录、Skills 渐进式披露机制以及 LangChain v1.5+ 运行时装配与上下文策略。

## 1. `agent-service/` 代码目录与已验证依赖基线

### 1.1 代码目录与单向依赖

Python Agent Service 存放于仓库根目录 `agent-service/`，采用 `uv` 管理依赖，源码置于 `src/campusbridge_agent/`，模块按六层架构保持单向依赖：

```text
agent-service/
├── Dockerfile                           # 多阶段构建（uv + Python 3.13），与 core-service/frontend 规范一致
├── .dockerignore
├── pyproject.toml                       # uv 项目配置、Python >=3.12,<3.14、依赖声明、Ruff 与 pytest 配置
├── uv.lock
├── test-postgres.sh                     # 临时启动 pgvector 容器运行集成测试的门禁脚本（对称 core-service/test-mysql.sh）
├── skills/                              # Git 管理的领域与操作知识（渐进式披露）
│   ├── task-publishing/
│   │   ├── SKILL.md
│   │   └── references/
│   ├── task-discovery-and-matching/
│   │   ├── SKILL.md
│   │   └── references/
│   ├── fulfillment-and-dispute/
│   │   ├── SKILL.md
│   │   └── references/
│   └── community-and-campus-guide/
│       ├── SKILL.md
│       └── references/
├── src/campusbridge_agent/
│   ├── main.py                          # FastAPI 应用入口与 lifespan（连接池、Checkpointer/Store 初始化）
│   ├── config/                          # Pydantic Settings：服务、数据库、JWT、模型槽位、Langfuse 配置
│   ├── auth/                            # 本地 JWT 验签与不可变 AgentRuntimeContext 构造
│   ├── api/                             # AG-UI 流式端点、确定性草稿直调端点、会话/记忆端点与统一错误响应
│   ├── ui/                              # A2UI v0.9 载荷构造、组件白名单校验与审批防重守卫
│   ├── harness/                         # create_agent() 装配、CampusBridgeAgentState 与 Middleware 栈
│   ├── models/                          # Model Registry（按功能槽位实例化 LangChain ChatModel / Embeddings）
│   ├── tools/                           # Tool Registry 与按业务域拆分的 26 个精选业务工具
│   ├── skills/                          # Skill 索引解析与按需读取工具（load_skill）
│   ├── memory/                          # Checkpointer/Store 封装、DraftSyncService、LangMem 记忆服务
│   ├── clients/
│   │   ├── generated/                   # openapi-python-client 自动生成代码（禁止手工修改）
│   │   └── business_api.py              # 薄封装：/api/v1 base_url、鉴权/追踪透传、响应解包、错误映射与 multipart
│   └── observability/                   # Langfuse CallbackHandler 装配与脱敏结构化日志
├── scripts/
│   └── generate_business_client.py      # 规范化 docs/openapi.yaml 并重新生成 clients/generated/
└── tests/
    ├── unit/                            # JWT 验签、错误转译、工具裁剪、草稿冲突合并、A2UI 校验、审批防重单测
    ├── integration/                     # 对接真实 PostgreSQL(pgvector) 与 core-service 的集成测试
    └── evals/                           # 面向核心校园互助场景的 Agent 行为评测集
```

**依赖约束**：`api` 与 `ui` 不直接绕过业务工具/同步服务写 1.0（其中 `PUT /api/agent/v1/threads/{threadId}/draft` 经共享 `DraftSyncService` 确定性同步草稿）；`tools` 与 `memory` 不反向依赖 `api`；`clients/generated/` 为自动生成产物，所有手写适配仅位于 `clients/business_api.py`。

### 1.2 已验证运行时与依赖版本基线

以下版本组合已在本地 Python 3.13 环境完成依赖解析与导入探针验证（避免 Python 3.14 生态尚未完全兼容的 C 扩展风险）：

| 类别 | 包与版本范围 | 实测可用版本 | 关键约束说明 |
| --- | --- | --- | --- |
| 运行时 | `Python >= 3.12, < 3.14` | `3.13.x` | `ag-ui-langgraph` 要求 `<3.15`，3.13 为首选版本 |
| Agent 框架 | `langchain >= 1.5.0, < 2.0.0` | `1.5.3` | 使用 `langchain.agents.create_agent` 与 `langchain.agents.middleware` |
| 图运行时 | `langgraph >= 1.3.0, < 2.0.0` | `1.3.1` | 承载 State、Checkpointer、Store 与 `Command(resume=...)` |
| Postgres 持久化 | `langgraph-checkpoint-postgres >= 3.2.0, < 4.0.0` + `psycopg[binary,pool] >= 3.2.0, < 4.0.0` | `3.2.1` / `3.3.10` | **必须安装 `psycopg[binary,pool]`**，避免运行环境缺少系统 `libpq` 导致启动失败 |
| 长期记忆 | `langmem >= 0.0.30, < 1.0.0` | `0.0.30` | 使用 `create_memory_store_manager` 异步提取与更新长期记忆 |
| AG-UI / A2UI | `ag-ui-protocol >= 1.0.0, < 2.0.0` + `ag-ui-langgraph >= 0.1.0, < 1.0.0` | `1.0.0` / `0.1.0` | 内含 `ag-ui-a2ui-toolkit`、`RunAgentInput`、`ActivitySnapshotEvent` 与 `LangGraphAgent` |
| Web 与配置 | `fastapi >= 0.115.0`、`pydantic >= 2.10.0`、`pydantic-settings >= 2.6.0`、`PyJWT >= 2.10.0`、`httpx >= 0.28.0` | `0.166.0` / `2.14.4` / `2.16.4` / `2.15.1` / `0.29.0` | `uvicorn[standard]` 作为 ASGI 服务器 |
| 观测与开发工具 | `langfuse >= 5.0.0, < 6.0.0`、`openapi-python-client >= 0.30.0`（dev）、`ruff`、`pytest`、`pytest-asyncio` | `5.3.0` / `0.30.0` | 注意 `openapi-python-client 0.30.0` 生成的客户端导入 `httpx2`，须在运行依赖中显式声明 `httpx2`（或按实际生成导入保持一致） |

## 2. 跨服务认证与 1.0 原生客户端刷新契约（已冻结）

### 2.1 1.0 原生客户端刷新接口契约（已在 `core-service/` 实现）

1.0 现有 Web 登录与刷新入口（`/auth/login`、`/auth/refresh`、`/auth/logout`，经 `ApiPaths` 对外为 `/api/v1/auth/*`）保持 `CB-REFRESH` Cookie + CSRF 双提交完全不变。

为支持 HarmonyOS（及后续 Android）原生客户端，在 `core-service/` `account` 模块新增三个平行端点，**直接复用 `AuthService` 现有的 `login(email, password, oldRaw)`、`refresh(raw)`、`logout(raw)` 与同一套 Redis 7 天刷新会话、Lua 原子轮换、重放撤销、双维限流、限时封禁到期自动恢复及 `SessionRevoked` 事件**：

| 外部路径（控制器映射） | 请求 JSON（`application/json`） | 成功响应 `ApiResponse<T>` | 响应头与幂等/安全行为 |
| --- | --- | --- | --- |
| `POST /api/v1/auth/token/login`（`/auth/token/login`） | `TokenLoginRequest`：`email`（必填）、`password`（必填）、`refreshToken`（选填，同设备重新登录时传入旧令牌用于撤销原会话） | `200` `TokenLoginView`：`{ "accessToken": string, "expiresIn": 900, "refreshToken": string, "refreshExpiresIn": int }` | `Cache-Control: no-store`；不写 `CB-REFRESH` Cookie；不撤销其他设备的独立会话；失败错误码同 Web（`INVALID_CREDENTIALS` / `LOGIN_RATE_LIMITED` / `AUTH_SERVICE_UNAVAILABLE`） |
| `POST /api/v1/auth/token/refresh`（`/auth/token/refresh`） | `TokenRefreshRequest`：`refreshToken`（必填，非空白） | `200` `TokenLoginView`：`{ "accessToken": string, "expiresIn": 900, "refreshToken": string, "refreshExpiresIn": int }` | `Cache-Control: no-store`；按账号最新 `role`/`verified` 签发新 JWT 并原子轮换 `refreshToken`；`refreshExpiresIn` 取剩余绝对有效秒数（与 7 天绝对上限一致）；无效/过期/被重放均返回 `401 AUTHENTICATION_REQUIRED`（重放时撤销整条会话） |
| `POST /api/v1/auth/token/logout`（`/auth/token/logout`） | `TokenLogoutRequest`（可选体）：`refreshToken`（选填） | `200` `ApiResponse<Void>` | `Cache-Control: no-store`；幂等：`refreshToken` 缺失、无效或已过期仍返回 `200`；有效时撤销该刷新会话并发布 `SessionRevoked` 断开关联 SSE/WebSocket |

**`core-service/` 改动精确落点**：

1. **`AuthController`（或同包 `TokenAuthController`）**：新增 `/auth/token/{login,refresh,logout}`，调用 `auth.login(...)` / `auth.refresh(...)` / `auth.logout(...)`，从 `AuthService.Session` 直接读取 `session.credential().cookie()` 与 `session.credential().remainingSeconds()` 组装 `TokenLoginView`。
2. **`SecurityConfig`**：将三个 `/auth/token/*` 路径加入 `PUBLIC_AUTH`（开放匿名访问且跳过 Bearer 解析），**严禁加入 `COOKIE_WRITES`**（不触发浏览器 Cookie CSRF 校验，因无 Cookie 自动携带风险）。
3. **`OpenApiConfig`**：因路径以 `/auth/` 开头且不在 `CSRF_WRITES`，自动不附加 `bearerAuth` 与 CSRF 安全要求；同步配置 `springdoc.default-produces-media-type=application/json`（或在 `OpenApiConfig` 将 2xx JSON 响应统一声明为 `application/json`）并重新运行 `OpenApiExportTest` 导出 `docs/openapi.yaml`。
4. **客户端存储要求**：HarmonyOS 端将 `refreshToken` 存于受系统保护的凭据存储（Asset Store / HUKS），`accessToken` 仅驻留内存。

### 2.2 Agent Service 本地验签与运行时上下文注入

客户端每次向 Agent Service 发起请求（含新建会话、AG-UI 流式 Run、确定性草稿同步、Interrupt Resume 与记忆管理）均须携带 `Authorization: Bearer <accessToken>` 与可选 `X-Trace-Id`。

1. **本地验签**：`auth/` 共享 1.0 的 `JWT_SECRET`，使用 `PyJWT` 按 `HS256` 校验签名与 `exp`（对应 `core-service` 的 `JwtTokenIssuer`，算法固定 `MacAlgorithm.HS256`），读取 `sub`（转为 `int` 作为 `user_id`）、`sid`（`session_id`）、`role`、`verified`。缺失、非法或过期令牌直接返回 HTTP `401` 与统一错误体（`code: "AUTHENTICATION_REQUIRED"`）。
2. **不可变运行时上下文（`AgentRuntimeContext`）**：通过 `create_agent(..., context_schema=AgentRuntimeContext)` 注入，工具函数通过 `ToolRuntime[AgentRuntimeContext]` 只读读取：

| 字段 | 类型与来源 | 可见与存储红线 |
| --- | --- | --- |
| `user_id: int`、`session_id: str`、`role: str`、`verified: bool` | JWT 载荷 | 中间件、工具、记忆命名空间与 `agent_threads` 归属校验 |
| `bearer_token: str` | 当前 HTTP 请求头原始 Bearer 值 | 仅 `clients/business_api.py` 透传给 1.0；**严禁写入 Checkpointer、Store、日志、Langfuse Trace 或模型 Prompt** |
| `trace_id: str` | 请求头 `X-Trace-Id` 或新生成追踪号 | 透传给 1.0 请求头、AG-UI/REST 响应头 `X-Trace-Id` 与 Langfuse Trace |
| `thread_id: str`、`run_id: str \| None` | 当前请求路由 | Checkpointer、防重记录与结构化日志关联 |

## 3. OpenAPI Python Client 生成与错误映射规范

实测针对最新 [docs/openapi.yaml](../../openapi.yaml)（OpenAPI 3.1.0，127 个路径，声明 `servers: [{ url: "/api/v1" }]`）运行 `openapi-python-client 0.30.0`，须在生成脚本中处理以下契约特性：

1. **媒体类型与 Tag 规范化（`scripts/generate_business_client.py`）**：
   - 1.0 `OpenApiConfig` 已将所有常规 JSON 2xx 响应直接导出为 `"application/json"`；8 个二进制图片端点保留 `"*/*"` 与 `format: binary`。生成脚本在调用生成器前将 `format: binary` 的 `"*/*"` 规范化为 `"application/octet-stream"`（并对意外出现的非二进制 `"*/*"` 防御性转为 `"application/json"`）。
   - 将 OpenAPI 的 20 个中文 Tag 映射为稳定 ASCII 子包名（如 `任务与履约 → tasks`、`任务申请 → task_applications`、`校园社区 → community`、`站内积分 → points`、`用户资料 → users`、`用户关注 → follows`、`内容发现 → discovery`、`站内通知 → notifications`、`校园实名认证 → verifications`、`履约争议 → disputes`、`履约评价 → reviews`、`公开评价 → public_reviews`），避免生成中文 Python 模块目录。
   - 该规范化流程已实测通过：**127 个端点零告警生成**完整强类型异步方法与 `ApiResponse*` / `TokenLoginView` / `ErrorResponse` 模型（321 个模型）。
2. **Base URL 约定**：生成客户端的路径相对于 OpenAPI `servers`（如 `/task-drafts/{draft_id}/publish`），因此 `clients/business_api.py` 构造客户端时**必须拼接前缀** `f"{settings.business_api_base_url.rstrip('/')}/api/v1"`。
3. **薄封装职责（`clients/business_api.py`）**：
   - 维护生命周期内复用的异步 HTTP 连接池（连接超时 3s，普通业务读写超时 10s）；
   - 自动注入当前 `AgentRuntimeContext` 的 `Authorization: Bearer` 与 `X-Trace-Id`；
   - 统一解包 1.0 `ApiResponse`（`code`、`message`、`data`、`meta`），非 2xx 统一抛出 `BusinessApiError(http_status, error_code, message, field_errors)`；
   - 为少量带图 `multipart/form-data` 端点（提交图文完成凭证、图文争议举证、带图发帖）提供薄封装，常规 JSON 端点一律走自动生成客户端。
4. **工具层错误转译**：
   - `401 AUTHENTICATION_REQUIRED`：抛出认证过期异常，终止当前执行并向客户端返回 `AUTHENTICATION_REQUIRED` 触发令牌刷新；
   - `403 ACCESS_DENIED`：返回结构化权限原因（如未实名或非参与者），禁止模型反复重试；
   - `409`（`TASK_STATE_CONFLICT`、`TASK_DEADLINE_EXPIRED`、`ALREADY_CHECKED_IN_TODAY` 等）：返回最新冲突事实，引导模型查询最新状态后向用户解释；
   - `400 VALIDATION_FAILED`：返回 `field_errors` 明细供修正草稿字段。

## 4. 首阶段精选业务工具目录（26 个核心工具）

首阶段面向普通校园用户精选 **26 个业务工具**并全量注册与暴露，另内置 1 个只读技能加载工具（`load_skill`）与 3 个非阻塞/提问交互原语（高影响写审批改由 LangChain 内置 `HumanInTheLoopMiddleware` 统一拦截，详见 [交互协议与生成式 UI 设计](interaction-and-ui.md)）。

### 4.1 明确排除在普通用户 Agent 工具之外的 1.0 接口

管理端全部接口（`/admin/**`）、认证与账号安全接口（`/auth/**`、`/account/**`）、实名证明图片上传（`/verifications` POST 走原生实名页）、私聊实时建连与发消息（通过 UI 跳转原生私聊页）、拉黑与举报提交、以及所有二进制图片流均不暴露为普通用户 Agent 工具。

### 4.2 工具清单、1.0 映射与权限分级

操作分级：**只读**（直接执行）、**低风险写**（幂等或本人私有草稿实时同步，不触发审批）、**高影响写**（统一注册进 `HumanInTheLoopMiddleware.interrupt_on`，**强制用户审批并锁定参数**）。下文 1.0 路径均省略统一前缀 `/api/v1`。

| 领域 | 工具名 | 级别 | 映射的 1.0 端点 | 核心入参、输出裁剪与 1.0 对齐约束 |
| --- | --- | --- | --- | --- |
| **账户与总览** | `get_my_account_overview` | 只读 | `GET /users/me/profile` + `GET /points` + `GET /verifications` | 无模型入参；复合返回昵称、校区、信用分/档位、实名状态（及待审/驳回原因）、积分可用/冻结余额与 **`checkedInToday`**（当日是否已签到），不含邮箱与原始实名材料 |
| | `get_user_public_profile` | 只读 | `GET /users/{userId}/profile` + `/review-summary` + `/reviews?size=5` | 入参 `user_id`；复合返回目标用户公开资料、实名标记、信用档位、关注/粉丝与互关标记、分角色完成数/好评率及最近 5 条评价摘要 |
| | `get_my_pending_briefing` | 只读 | `GET /notifications/unread-count` + `GET /notifications?unreadOnly=true&size=10` + `GET /users/me/tasks` + `GET /task-applications/mine` | 无模型入参；用于会话开场主动待办汇报，返回未读通知摘要、在途/待确认任务与待处理申请汇总 |
| | `daily_check_in` | 低风险写 | `POST /points/check-ins` | 无模型入参；按北京时间每日幂等签到 `+5` 积分，已签到返回明确提示 |
| **任务发现** | `search_open_tasks` | 只读 | `GET /tasks` | 入参 `keyword`/`category`/`campus`/`reward_type`/`requires_proof`/`sort_by`/`page`/`size`（默认 `size=10`）；仅返回未过 `deadline` 的 `OPEN` 任务并裁剪为卡片核心字段 |
| | `get_task_detail` | 只读 | `GET /tasks/{taskId}` | 入参 `task_id`；返回任务需求全字段、发布者/接单者姓名与画像及 1.0 权限投影后的 `routeHint` |
| | `list_my_tasks` | 只读 | `GET /users/me/tasks` | 入参 `role`（发布者/接单者）、`status`、`category`、`keyword`、`page`、`size`（默认 `size=10`） |
| **草稿与发布** | `list_my_task_drafts` | 只读 | `GET /task-drafts` | 无模型入参；仅已实名可用，返回本人草稿摘要列表（`draftId`、`title`、`category`、`updatedAt`） |
| | `sync_task_draft` | 低风险写 | `GET /task-drafts/{id}` + `POST /task-drafts` / `PUT /task-drafts/{id}` | 入参 `draft_id?` + 部分或全部 14 个草稿字段；经 `DraftSyncService` 核对远端 `updatedAt` 合并后实时同步 1.0 草稿箱并更新 `active_draft`（未实名时仅返实名提示与本地预览） |
| | `delete_task_draft` | 高影响写 | `DELETE /task-drafts/{draftId}` | 入参 `draft_id`；删除前请求审批确认 |
| | `publish_task` | 高影响写 | `POST /task-drafts/{draftId}/publish`（优先）或 `POST /tasks` | 入参 `draft_id?` + 完整 `CreateTaskRequest` 字段；前置校验实名、必填项与 `ONLINE` 余额；审批卡片展示锁定参数与冻结提示，明确反馈 `OPEN` / `PENDING_REVIEW` / `REJECT` |
| | `cancel_task` | 高影响写 | `POST /tasks/{taskId}/cancel` | 入参 `task_id`、`prefill_new_draft: bool = False`；仅允许取消 `PENDING_REVIEW`/`OPEN` 任务；`prefill_new_draft=True` 时取消成功后自动基于原任务字段建新草稿供修改重发 |
| **招募与选人** | `accept_task_directly` | 高影响写 | `POST /tasks/{taskId}/accept` | 入参 `task_id`；仅 `DIRECT_ACCEPT` 且未过 `deadline` 的 `OPEN` 任务；审批卡片提示 5 分钟冷静期与超时退出 `-6` 信用分规则 |
| | `submit_task_application` | 高影响写 | `POST /tasks/{taskId}/applications` | 入参 `task_id`、`message`（1～300 字）；仅 `APPLICATION` 模式 |
| | `withdraw_task_application` | 高影响写 | `DELETE /task-applications/{applicationId}` | 入参 `application_id`；仅撤回本人 `PENDING` 申请 |
| | `list_task_applications` | 只读 | `GET /tasks/{taskId}/applications` + 批量 `GET /users/{id}/profile` & `/review-summary` | 入参 `task_id`；发布者专用复合查询，一次汇总全部申请者留言、信用档位、接单完成数与好评率支撑候选人对比 UI |
| | `select_task_applicant` | 高影响写 | `POST /tasks/{taskId}/applications/{applicationId}/accept` | 入参 `task_id`、`application_id`；审批卡片展示选中人昵称、信用画像与留言，确认后自动拒绝其余申请并进入 `IN_PROGRESS` |
| **履约、争议与评价** | `list_my_fulfillments` | 只读 | `GET /users/me/fulfillments` 或 `GET /tasks/{taskId}/fulfillments` | 入参 `task_id?`、`role?`、`status?`（如 `IN_PROGRESS`/`PENDING_CONFIRMATION`/`DISPUTED`）、`page`、`size`；返回含 `requesterName`/`providerName` 的履约摘要 |
| | `get_fulfillment_detail` | 只读 | `GET /fulfillments/{fulfillmentId}`（按需补调 `GET /tasks/{taskId}`） | 入参 `fulfillment_id`、`include_full_task: bool = False`；因 1.0 履约详情返回精简 `PublicTaskSummary`，需核对报酬/完成标准时自动补查 `GET /tasks/{taskId}` |
| | `submit_completion_proof` | 高影响写 | `POST /tasks/{taskId}/completion` | 入参 `task_id`、`description`（1～1000 字）；纯文字走 JSON，带图场景由客户端走原生上传或受控附件引用 |
| | `handle_completion_proof` | 高影响写 | `POST /tasks/{taskId}/completion/confirm` 或 `/completion/reject` | 入参 `task_id`、`action: Literal["confirm", "reject"]`、`reason?`（驳回必填，≤ 300 字）；确认时审批卡片明确提示托管积分释放给接单者 |
| | `withdraw_from_fulfillment` | 高影响写 | `POST /tasks/{taskId}/provider-withdrawal` | 入参 `task_id`、`reason`（1～300 字）；审批卡片结合接单时间显式提示是否仍在 5 分钟冷静期或将扣 `-6` 信用分 |
| | `manage_task_dispute` | 高影响写 | `POST /tasks/{taskId}/disputes` 或 `POST /disputes/{id}/evidence` | 入参 `mode: Literal["open", "add_evidence"]`、`task_id?`、`dispute_id?`、`text`；发起争议时明确提示暂停自动确认与结算 |
| | `submit_fulfillment_review` | 高影响写 | `POST /tasks/{taskId}/reviews` | 入参 `task_id`、`rating`（1～5）、`fulfillment_id?`、`comment?`；1～2 星强制要求评语，审批卡片提示提交后不可修改或删除 |
| **社区辅助** | `search_community_posts` | 只读 | `GET /posts` / `GET /content` + `GET /posts/{postId}` + `GET /posts/{postId}/replies` + `GET /posts/{postId}/replies/{rootReplyId}/children` | 入参 `mode: Literal["search", "detail", "reply_children"]`、`keyword?`、`tag?`、`post_id?`、`root_reply_id?`；详情返回正文摘要、**置顶回复 `pinnedReply`** 及一级回复与子回复预览（正文截断 ≤ 400 字） |
| | `publish_community_post` | 高影响写 | `POST /posts` 或 `POST /posts/{postId}/replies` | 入参 `mode: Literal["post", "reply"]`、标题/正文/0～5 个 `tags` 或 `post_id`/`parent_reply_id`/`content`；审批前提示 1.0 禁止站外联系方式规则 |

## 5. Skills 渐进式披露与知识维护

### 5.1 四个核心领域 Skill 规划

所有领域与操作知识以 Markdown 存放于 `agent-service/skills/` 并纳入 Git 版本管理：

| Skill 名称 | 摘要职责（`description`） | `references/` 核心参考内容 |
| --- | --- | --- |
| `task-publishing` | 协助用户澄清需求、实时同步草稿箱、发布任务以及处理已发任务的取消重发 | 1.0 任务 14 字段约束、三品类默认值、三档内容检查与托管冻结规则、正式任务不可变与取消重发操作指引 |
| `task-discovery-and-matching` | 协助用户按偏好筛选大厅任务、撰写申请留言、比较多位申请者并选定接单者 | 任务大厅可见性规则、信用五档位与分角色好评率解读、`DIRECT_ACCEPT` 与 `APPLICATION` 差异 |
| `fulfillment-and-dispute` | 协助跟踪单次履约进度、提交/验收/驳回完成凭证、处理退出冷静期、争议举证与互评 | 单次履约状态机、5 分钟冷静期与 `-6` 信用分规则、24 小时超时提醒与自动流转、四类争议裁决影响与互评频控 |
| `community-and-campus-guide` | 协助检索校园社区帖子与置顶/楼中楼回复、撰写带话题标签的求助帖、引导校园实名认证与每日签到 | 社区 0～5 话题标签与两级楼中楼/置顶规则、实名认证门槛与首次 `+100` 积分、隐私红线（禁止泄露联系方式与邮箱） |

### 5.2 渐进式加载与缓存保护机制

1. **System Prompt 仅注入轻量索引**：启动时从源码项目目录或已安装包读取 `*/SKILL.md`。可通过 `SKILLS_DIR` 指定目录，缺少任一核心技能时启动失败。服务按文件名排序 YAML Frontmatter 中的 `name` 和 `description`，生成写入静态 System Prompt 的技能索引。
2. **按需加载不破坏前缀缓存**：模型识别当前意图命中某个 Skill 时，调用只读工具 `load_skill(skill_name, reference_file=None)`，将对应 `SKILL.md` 或 `references/*.md` 作为 ToolMessage 返回上下文，不修改静态 System Prompt 与工具定义列表，保留模型供应商前缀缓存（Prompt Cache）。
3. **知识一致性维护**：1.0 业务规则或 `docs/openapi.yaml` 更新时，对照 [1.0 SRS](../../core/srs.md) 与新契约同步更新 `agent-service/skills/`。

## 6. LangChain v1.5+ 运行时装配、模型与上下文策略

### 6.1 `create_agent()` 标准装配契约

主 Agent 统一通过 `langchain.agents.create_agent(...)` 构建，严格使用 LangChain v1.5 已验证参数与内置中间件栈：

```text
create_agent(
    model=main_agent_model,
    tools=[*26_business_tools, load_skill, *3_ui_tools],
    system_prompt=STATIC_SYSTEM_PROMPT_WITH_SKILL_INDEX,
    state_schema=CampusBridgeAgentState,
    context_schema=AgentRuntimeContext,
    checkpointer=async_postgres_saver,
    store=async_postgres_store,
    middleware=[
        DynamicContextInjectionMiddleware(...),           # 自定义：尾部注入时间、实名态、召回记忆、草稿快照
        SummarizationMiddleware(
            model=summarization_model,
            trigger=("tokens", 12000),
            keep=("messages", 12),
        ),
        ContextEditingMiddleware(edits=[ClearToolUsesEdit(...)]),
        ModelRetryMiddleware(...),
        ModelFallbackMiddleware(...) ,                    # 若配置了 fallback_model 时启用
        HumanInTheLoopMiddleware(
            interrupt_on={ <13 个高影响写工具>: {"allowed_decisions": ["approve", "reject"]} },
            interrupt_mode="batched",
        ),
    ],
)
```

> **审批决策模式锁定**：`HumanInTheLoopMiddleware` 对全部高影响写工具仅开放 `["approve", "reject"]`，**不开放模型层面的 `"edit"`**；若用户需要修改待确认参数（例如修改任务报酬或截止时间），先拒绝本次审批，通过生成式草稿表单（确定性直调）或自然语言更新草稿并递增 `state_version`，再以最新锁定参数重新发起审批，确保“用户看到的确认摘要”与“最终提交 1.0 的参数”严格一致。

### 6.2 按功能槽位的模型配置模型

| 槽位键 | 绑定职责 | 首阶段配置策略 | 超时与容错 |
| --- | --- | --- | --- |
| `main_agent` | 主 Agent 推理、工具调用、流式回复与 A2UI 构造 | 强推理与强工具调用模型，`temperature` 建议 `0.2～0.4` | 超时 60s，`ModelRetryMiddleware` 重试 2 次，可选 `ModelFallbackMiddleware` |
| `summarization` | `SummarizationMiddleware` 历史对话摘要 | 轻量低延迟模型，`temperature = 0` | 超时 20s，失败时降级为按消息数滑动裁剪，不阻断主对话 |
| `memory_extraction` | LangMem 后台提取与更新长期记忆 | 轻量结构化输出模型，`temperature = 0` | 异步独立执行，超时 20s，失败仅记告警日志 |
| `embedding` | 开放式长期记忆向量化（`AsyncPostgresStore` `index`） | 固定维度文本向量模型（须与 pgvector 列维度一致） | 超时 15s，更换 Embedding 模型须配套重算历史向量 |

### 6.3 单次模型请求上下文组装顺序（前缀缓存优先）

```text
[1. 静态 System Prompt：角色边界 + 安全红线 + 4 个 Skill 轻量索引]         ← 稳定前缀
[2. 静态工具定义：26 个业务工具 + load_skill + 3 个 UI 原语 Schema]          ← 稳定前缀
[3. 历史消息区：SummarizationMiddleware 滚动摘要 + 最近 12 条原文消息]       ← 增量增长
[4. 当轮动态上下文块（DynamicContextInjectionMiddleware 注入尾部）]          ← 每次动态生成
    - 当前时间（Asia/Shanghai）、用户实名状态（verified）与常驻校区
    - 本轮召回的长期记忆（结构化画像 + ≤ 5 条开放记忆，标注声明/推测来源）
    - 当前活跃交互草稿（active_draft + state_version）与聚焦任务轻量索引
[5. 最新用户消息 / 需模型决策的 A2UI userAction]
```

**工具输出上限**：每个只读列表工具默认每页 ≤ 10 条、长正文截断 ≤ 400 字、单次工具返回控制 ≤ 2,000 Token；较早轮次的冗长只读工具结果由 `ContextEditingMiddleware`（`ClearToolUsesEdit`）清理为简短占位，保留关键 ID 与结论。
