# Agent 运行时、认证衔接与业务工具详细设计

**版本：** 1.1 · **更新日期：** 2026-12-09

**用途：** 依据 [2.0 总体架构设计](../architecture.md) 与 [1.0 OpenAPI 契约](../../openapi.yaml)，定义 Python Agent Service（`agent-service/`）的代码组织、1.0 原生客户端刷新认证扩展、OpenAPI Python Client 封装边界、首阶段精选业务工具目录、Skills 渐进式披露机制以及模型与上下文运行策略。

## 1. `agent-service/` 代码目录与模块依赖

Python Agent Service 存放于仓库根目录 `agent-service/`，采用 `uv` 管理依赖，源码置于 `src/campusbridge_agent/`，模块按六层架构保持单向依赖：

```text
agent-service/
├── pyproject.toml                       # uv 项目配置、依赖声明、Ruff 与 pytest 配置
├── uv.lock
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
│   ├── main.py                          # FastAPI 应用入口与生命周期（连接池、Checkpointer/Store 初始化）
│   ├── config/                          # Pydantic Settings：服务、数据库、JWT、模型槽位、Langfuse 配置
│   ├── auth/                            # 本地 JWT 验签与不可变 AgentRuntimeContext 构造
│   ├── api/                             # AG-UI 流式端点、会话查询、健康检查与统一异常映射
│   ├── ui/                              # A2UI 组件模型、交互原语与审批载荷校验
│   ├── harness/                         # LangChain Agent 装配、LangGraph State/Graph 与 Context Middleware
│   ├── models/                          # Model Registry（按功能槽位实例化 LangChain ChatModel / Embeddings）
│   ├── tools/                           # Tool Registry 与按业务域拆分的精选业务工具
│   ├── skills/                          # Skill 索引解析与按需读取工具（load_skill）
│   ├── memory/                          # Checkpointer/Store 封装、记忆模型、提取与召回服务
│   ├── clients/
│   │   ├── generated/                   # openapi-python-client 自动生成代码（禁止手工修改）
│   │   └── business_api.py              # 薄封装：鉴权/追踪透传、响应解包、错误映射与少量 multipart 上传
│   └── observability/                   # Langfuse 回调装配与结构化日志
├── scripts/
│   └── generate_business_client.sh      # 从 docs/openapi.yaml 重新生成 clients/generated/
└── tests/
    ├── unit/                            # 工具裁剪、JWT 验签、草稿合并、审批锁定、A2UI 校验单测
    ├── integration/                     # 对接真实 PostgreSQL(pgvector) 与 1.0 Business Service 的集成测试
    └── evals/                           # 面向核心校园互助场景的 Agent 行为评测集
```

**依赖约束**：`api` 与 `ui` 不直接调用 `clients` 绕过业务工具层；`tools` 与 `memory` 不反向依赖 `api`；`clients/generated/` 为自动生成产物，任何手写适配均落在 `clients/business_api.py`。

## 2. 跨服务认证与 1.0 原生客户端刷新扩展

### 2.1 1.0 原生客户端刷新接口扩展（`core-service/` 轻量补充）

1.0 现有 Web 登录与刷新入口（`/api/v1/auth/login`、`/refresh`、`/logout`）继续保持 `CB-REFRESH` Cookie + CSRF 双提交不变。为适配 HarmonyOS（及后续 Android）原生客户端，在 1.0 `account` 模块补充一组平行的原生客户端认证入口，**复用同一套账号校验、双维登录限流、Redis 7 天刷新会话存储、Lua 原子轮换、旧凭据重放撤销与 `SessionRevoked` 事件**：

| 端点 | 请求体 | 成功响应 `data` | 安全语义 |
| --- | --- | --- | --- |
| `POST /api/v1/auth/native/login` | `{ "email", "password" }` | `{ "accessToken", "expiresIn": 900, "refreshToken", "refreshExpiresIn": 604800 }` | 复用账号启用校验、BCrypt 与双维限流；建立 Redis 刷新会话，不写浏览器 Cookie |
| `POST /api/v1/auth/native/refresh` | `{ "refreshToken" }` | `{ "accessToken", "expiresIn": 900, "refreshToken", "refreshExpiresIn": 604800 }` | 校验账号启用状态与最新角色/实名资格，原子轮换 `refreshToken`；旧凭据重放时撤销整条会话并发布 `SessionRevoked` |
| `POST /api/v1/auth/native/logout` | `{ "refreshToken" }` | HTTP 200（幂等） | 撤销对应 Redis 刷新会话并发布 `SessionRevoked` 断开关联 SSE/WS |

**边界说明**：上述三个入口不接受浏览器 Cookie 自动携带，因此不依赖 Cookie CSRF 双提交；响应统一带 `Cache-Control: no-store`；客户端须将 `refreshToken` 存于鸿蒙安全凭据存储（Asset Store / HUKS），`accessToken` 仅存于内存。

### 2.2 Agent Service 本地验签与运行时上下文注入

客户端每次向 Agent Service 发起请求（含新建 Run、Interrupt Resume、会话查询与记忆管理）均携带 `Authorization: Bearer <accessToken>` 与可选 `X-Trace-Id`。

1. **本地验签**：`auth/` 共享 1.0 的 `JWT_SECRET`（HMAC-SHA256）在 FastAPI 依赖层完成验签，校验签名与 `exp`，读取载荷 `sub`（`user_id`）、`sid`（`session_id`）、`role`、`verified`。缺失、非法或过期令牌直接返回 HTTP `401`（`code: "AUTHENTICATION_REQUIRED"`），由客户端触发刷新后重试。
2. **不可变运行时上下文（`AgentRuntimeContext`）**：验签通过后构造只读上下文对象，通过 LangGraph/LangChain 的运行时配置注入工具与中间件：

| 字段 | 来源 | 可见范围 |
| --- | --- | --- |
| `user_id`、`session_id`、`role`、`verified` | JWT 载荷 | 中间件、工具、记忆命名空间隔离 |
| `bearer_token` | 当前 HTTP 请求头 | 仅 `clients/business_api.py` 透传给 1.0；**严禁写入 Checkpointer、Store、日志或模型 Prompt** |
| `trace_id` | 请求头 `X-Trace-Id` 或新生成追踪号 | 透传给 1.0 请求头、AG-UI 响应头与 Langfuse Trace |
| `thread_id`、`run_id` | 当前请求与会话路由 | Checkpointer、防重记录与日志关联 |

## 3. OpenAPI Python Client 与错误映射边界

- **生成方式**：使用 `openapi-python-client` 读取仓库单一权威契约 [docs/openapi.yaml](../../openapi.yaml)（OpenAPI 3.1.0），生成强类型异步客户端至 `clients/generated/`。1.0 契约更新并通过 `OpenApiExportTest` 后，运行 `scripts/generate_business_client.sh` 同步客户端并执行契约单测。
- **薄封装职责（`clients/business_api.py`）**：
  1. 维护全局复用的 `httpx.AsyncClient` 连接池与超时配置（连接超时 3s，普通业务读写超时 10s）；
  2. 自动注入当前 `AgentRuntimeContext` 的 `Authorization: Bearer` 与 `X-Trace-Id`；
  3. 统一解包 1.0 的 `ApiResponse` 外层（`code`、`message`、`data`、`meta`），对业务错误转换为结构化 `BusinessApiError(http_status, error_code, message, field_errors)`；
  4. 为少量带图片附件的混合 `multipart/form-data` 端点（提交图文完成凭证、图文争议举证、带图发帖）提供薄封装，常规 JSON 端点全部走自动生成客户端。
- **工具层错误转译**：工具捕获 `BusinessApiError` 后，按错误码向模型返回简洁、可行动的结构化结果（不直接抛出未处理堆栈）：
  - `401 AUTHENTICATION_REQUIRED`：向上抛出认证过期中断信号，通知客户端刷新 Token 后恢复执行；
  - `403 ACCESS_DENIED`（未实名或无归属权）：明确告知模型权限不足原因（如“当前账号尚未通过校园实名认证”），引导模型向用户解释或发起实名引导；
  - `409`（`TASK_STATE_CONFLICT`、`TASK_DEADLINE_EXPIRED`、余额不足等）：返回最新冲突事实，促使模型重新查询状态并向用户说明，严禁无条件重试；
  - `400 VALIDATION_FAILED`：返回逐字段校验错误列表，辅助模型修正草稿字段。

## 4. 首阶段精选业务工具目录（26 个核心工具）

首阶段面向普通校园用户精选 **26 个业务工具**并全量注册与暴露，同时内置 1 个只读技能加载工具（`load_skill`）与 4 个交互原语工具（定义见 [交互协议与生成式 UI 设计](interaction-and-ui.md)）。

### 4.1 明确排除在普通用户 Agent 工具之外的 1.0 接口

以下接口不封装为普通用户 Agent 工具：全部管理端接口（`/api/v1/admin/**`）、认证与密码/换绑邮箱接口（`/api/v1/auth/**`、`/api/v1/account/**`）、实名材料图片提交（`/api/v1/verifications` 的上传走原生实名页）、私聊实时建连与发消息（`chat` 建议通过 UI 跳转原生私聊页，避免 Agent 代发私聊引发社交误解）、举报与拉黑、以及所有原始二进制图片下载流。

### 4.2 工具清单、1.0 映射与权限分级

操作分级定义：**只读**（直接执行）、**低风险写**（幂等或仅影响本人私有草稿，无需 Interrupt 审批）、**高影响写**（涉及资金冻结/结算、公开状态变更、履约承诺或不可逆操作，**必须经 LangGraph Interrupt 用户确认并锁定参数**）。

| 领域 | 工具名 | 级别 | 映射的 1.0 端点 | 输出裁剪与关键约束 |
| --- | --- | --- | --- | --- |
| **账户与总览** | `get_my_account_overview` | 只读 | `GET /users/me/profile` + `GET /points` + `GET /verifications` | 复合只读：返回昵称、校区、信用分/档位、实名状态（及待审/驳回原因）、积分可用/冻结余额；不含登录邮箱与原始实名材料 |
| | `get_user_public_profile` | 只读 | `GET /users/{userId}/profile` + `/review-summary` + `/reviews?size=5` | 复合只读：返回目标用户公开资料、实名标记、信用档位、分角色完成数/好评率与最近 5 条评价摘要 |
| | `get_my_pending_briefing` | 只读 | `GET /notifications/unread-count` + `GET /notifications?unreadOnly=true&size=10` + `GET /users/me/tasks` + `GET /task-applications/mine` | 用于会话开启时的对话内主动待办汇总：返回未读通知摘要、本人进行中/待确认任务及待处理申请数 |
| | `daily_check_in` | 低风险写 | `POST /points/check-ins` | 按北京时间每日幂等签到 `+5` 积分，已签到返回明确提示 |
| **任务发现** | `search_open_tasks` | 只读 | `GET /tasks` | 仅返回未过 `deadline` 的 `OPEN` 任务；默认 `size=10`，每条裁剪为卡片核心字段（编号、标题、品类、接单模式、校区、地点、截止时间、报酬、发布者信用档位） |
| | `get_task_detail` | 只读 | `GET /tasks/{taskId}` | 返回任务完整需求字段、发布者/接单者公开画像及 1.0 按权限投影后的 `routeHint` |
| | `list_my_tasks` | 只读 | `GET /users/me/tasks` | 按状态/品类/关键词查询个人任务工作台（默认 `size=10`） |
| **草稿与发布** | `list_my_task_drafts` | 只读 | `GET /task-drafts` | 仅已实名用户可用；返回本人草稿摘要列表（含 `draftId`、`title`、`updatedAt`） |
| | `sync_task_draft` | 低风险写 | `GET /task-drafts/{id}` + `POST /task-drafts` / `PUT /task-drafts/{id}` | 已实名用户全程实时同步 1.0 草稿箱；更新前核对 `updatedAt` 防止静默覆盖传统页面改动（详见 [记忆与草稿同步设计](memory-and-data.md)） |
| | `delete_task_draft` | 高影响写 | `DELETE /task-drafts/{draftId}` | 删除本人草稿前请求确认，避免误删已填写内容 |
| | `publish_task` | 高影响写 | `POST /task-drafts/{draftId}/publish`（优先）或 `POST /tasks` | 审批前前置校验实名资格、完整必填字段及 `ONLINE` 积分余额；优先经草稿一步发布防重；明确反馈 `OPEN` / `PENDING_REVIEW`（冻结资金） / `REJECT` 结果 |
| | `cancel_task` | 高影响写 | `POST /tasks/{taskId}/cancel` | 仅允许取消 `PENDING_REVIEW` 或 `OPEN` 任务；支持“修改已发任务 → 确认取消并基于原字段创建新草稿”协作流程 |
| **招募与选人** | `accept_task_directly` | 高影响写 | `POST /tasks/{taskId}/accept` | 仅 `DIRECT_ACCEPT` 且未过 `deadline` 的 `OPEN` 任务；审批卡片提示接单后 5 分钟冷静期与超时退出 `-6` 信用分规则 |
| | `submit_task_application` | 高影响写 | `POST /tasks/{taskId}/applications` | 仅 `APPLICATION` 模式；审批卡片展示拟提交的申请留言（1～300 字） |
| | `withdraw_task_application` | 高影响写 | `DELETE /task-applications/{applicationId}` | 撤回本人处于 `PENDING` 的申请 |
| | `list_task_applications` | 只读 | `GET /tasks/{taskId}/applications` + 批量 `GET /users/{id}/profile` & `/review-summary` | 发布者专用复合查询：一次返回所有申请者留言、信用分/档位、接单完成数与好评率，支撑候选人对比 UI |
| | `select_task_applicant` | 高影响写 | `POST /tasks/{taskId}/applications/{applicationId}/accept` | 发布者选定申请者；审批卡片展示选中人姓名/昵称、信用画像与留言，确认后自动拒绝其余申请并进入 `IN_PROGRESS` |
| **履约、争议与评价** | `list_my_fulfillments` | 只读 | `GET /users/me/fulfillments` 或 `GET /tasks/{taskId}/fulfillments` | 查询本人参与的单次履约列表或特定任务下有权查看的履约列表 |
| | `get_fulfillment_detail` | 只读 | `GET /fulfillments/{fulfillmentId}` | 返回单次履约状态、权限投影 `routeHint`、最新凭证与驳回原因、流转历史摘要及争议状态 |
| | `submit_completion_proof` | 高影响写 | `POST /tasks/{taskId}/completion` | 接单者在 `IN_PROGRESS` 提交完成说明（必填）及可选图片附件引用 |
| | `handle_completion_proof` | 高影响写 | `POST /tasks/{taskId}/completion/confirm` 或 `/completion/reject` | 发布者在 `PENDING_CONFIRMATION` 确认完成结算（明确提示托管积分释放给接单者）或附原因驳回重交 |
| | `withdraw_from_fulfillment` | 高影响写 | `POST /tasks/{taskId}/provider-withdrawal` | 接单者在 `IN_PROGRESS` 退出；审批卡片按接单时长显式提示是否处于 5 分钟冷静期内或将扣除 `-6` 信用分 |
| | `manage_task_dispute` | 高影响写 | `POST /tasks/{taskId}/disputes` 或 `POST /disputes/{id}/evidence` | 履约参与者发起争议（提示暂停自动确认与结算）或补充文字举证；只读查看通过 `get_fulfillment_detail` / `GET /disputes/{id}` |
| | `submit_fulfillment_review` | 高影响写 | `POST /tasks/{taskId}/reviews` | 仅 `COMPLETED`/`DISPUTE_COMPLETED` 履约可用；1～2 星强制要求评语原因，审批卡片提示提交后不可修改或删除 |
| **社区辅助** | `search_community_posts` | 只读 | `GET /posts` / `GET /content` + `GET /posts/{postId}` + `GET /posts/{postId}/replies` | 按模式（列表搜索或帖子详情+前 10 条回复）检索校园求助问答与轻信息，裁剪正文超长部分 |
| | `publish_community_post` | 高影响写 | `POST /posts` 或 `POST /posts/{postId}/replies` | 辅助发布带 0～5 个 `tags` 的求助帖或回复；审批前提示 1.0 禁止站外联系方式规则 |

## 5. Skills 渐进式披露与知识维护

### 5.1 四个核心领域 Skill 规划

所有领域与操作知识以 Markdown 存放于 `agent-service/skills/` 并纳入 Git 版本管理：

| Skill 名称 | 摘要职责（`description`） | `references/` 核心参考内容 |
| --- | --- | --- |
| `task-publishing` | 协助用户澄清需求、同步草稿箱、发布任务以及处理已发任务的取消重发 | 1.0 任务 14 字段约束、三品类默认值、三档内容检查与托管冻结规则、正式任务不可变与取消重发操作指引 |
| `task-discovery-and-matching` | 协助用户按偏好筛选大厅任务、撰写申请留言、比较多位申请者并选定接单者 | 任务大厅可见性规则、信用五档位与分角色好评率解读、`DIRECT_ACCEPT` 与 `APPLICATION` 差异 |
| `fulfillment-and-dispute` | 协助跟踪单次履约进度、提交/验收/驳回完成凭证、处理退出冷静期、争议举证与互评 | 单次履约状态机、5 分钟冷静期与 `-6` 信用分规则、24 小时超时提醒与自动流转、四类争议裁决影响与互评频控 |
| `community-and-campus-guide` | 协助检索校园社区帖子、撰写带话题标签的求助帖、引导校园实名认证与积分签到 | 社区 0～5 话题标签规则、实名认证门槛与首次 `+100` 积分规则、隐私红线（禁止泄露联系方式与邮箱） |

### 5.2 渐进式加载与缓存保护机制

1. **System Prompt 仅注入轻量索引**：启动时扫描 `agent-service/skills/*/SKILL.md` 的 YAML Frontmatter（`name`、`description`），生成固定排序的简短技能目录（约 300 Token）写入 System Prompt。System Prompt 在整个会话期间保持静态不变。
2. **按需加载不破坏前缀缓存**：当模型识别当前意图命中某个 Skill 时，调用只读工具 `load_skill(skill_name, reference_file=None)`，将对应 `SKILL.md` 正文或指定 `references/*.md` 作为普通 ToolMessage 返回上下文。由于不动态改写 System Prompt 和工具定义列表，模型供应商的前缀缓存（Prompt Cache）得以完整保留。
3. **知识一致性维护**：1.0 业务规则或 `docs/openapi.yaml` 变更时，通过 Coding Agent 对照 [1.0 SRS](../../core/srs.md) 与新 OpenAPI 审查并同步更新 `agent-service/skills/`，保持单一业务真相源。

## 6. 模型配置与上下文工程运行策略

### 6.1 按功能槽位的模型配置模型

在 `config/` 中通过环境变量与配置文件集中声明四个模型槽位，各槽位均由 `models/` 统一经 LangChain Model Integrations 构造，支持任意 OpenAI-compatible 或原生 LangChain 供应商：

| 槽位键 | 绑定职责 | 首阶段配置策略 | 超时与容错 |
| --- | --- | --- | --- |
| `main_agent` | 主 Agent 推理、工具调用、流式回复与 A2UI 生成 | 强推理与强工具调用模型（支持流式与结构化工具参数），`temperature` 建议 `0.2～0.4` | 单次调用超时 60s，网络/429 自动指数退避重试 2 次；支持配置可选 `fallback_model` |
| `summarization` | 较早历史对话压缩摘要 | 轻量低延迟模型，`temperature = 0` | 超时 20s，重试 1 次；摘要失败时降级为按消息数滑动裁剪，不阻断主对话 |
| `memory_extraction` | 后台提取与更新长期记忆 | 轻量结构化输出模型，`temperature = 0` | 异步独立执行，超时 20s；提取失败仅记录告警日志，不影响主对话返回 |
| `embedding` | 开放式长期记忆向量化 | 固定维度文本向量模型（如 1024 或 1536 维，须与 pgvector 列维度一致） | 超时 15s，重试 1 次；更换 Embedding 模型须配套重算历史向量 |

### 6.2 单次模型请求的上下文组装顺序与预算

通过 LangChain Middleware 在每次模型调用前确定性地组装请求上下文，保持“**静态前缀在前、动态内容在后**”的结构以最大化前缀缓存命中率：

```text
[1. 静态 System Prompt：角色边界 + 安全红线 + 4 个 Skill 轻量索引]     ← 稳定前缀
[2. 静态工具定义：26 个业务工具 + load_skill + 4 个交互原语 Schema]       ← 稳定前缀
[3. 历史消息区：可选历史摘要（SummarizationMiddleware）+ 近期原文消息]   ← 增量增长
[4. 当轮动态上下文块（附加在最新用户输入前或注入尾部系统块）]            ← 每次动态生成
    - 当前时间（Asia/Shanghai）、用户实名状态与常驻校区
    - 本轮召回的长期记忆（上限 5 条，已脱敏且不含实时业务事实）
    - 当前活跃交互草稿 / 任务上下文摘要（结构化 JSON）
[5. 最新用户消息 / UI 交互操作事件]
```

**首阶段预算与裁剪规则**：

- **历史摘要触发阈值**：当会话历史消息估算超过约 `12,000` Token 或 `20` 条消息时，由 `SummarizationMiddleware` 压缩较早对话为结构化摘要，**始终保留最近 6～8 轮完整原文消息**；压缩绝不修改 Checkpointer 中持久化的原始消息与结构化草稿/审批状态。
- **大型工具结果控制**：每个只读列表工具在工具内部先做字段投影与分页截断（默认每页 ≤ 10 条、长正文截断至 400 字并提示可查详情）；单次工具输出上限约 `2,000` Token，且早期轮次的冗长只读工具结果可通过 `ContextEditingMiddleware` 替换为简短占位说明，保留关键 ID 与结论。
- **确定性状态保护**：当前绑定的 `draftId`、交互草稿字段、以及待确认审批载荷始终存于 LangGraph State 的独立结构化字段，不依赖对话摘要传递。
