# 交互协议、生成式 UI、审批防重与部署详细设计

**版本：** 1.0 · **更新日期：** 2026-12-09

**用途：** 依据 [2.0 需求规格](../srs.md) 与 [2.0 总体架构](../architecture.md)，定义 Agent Service 对外 HTTP 与 AG-UI 流式端点契约、A2UI 预定义组件目录、四类交互原语、高影响写操作的 LangGraph Interrupt 审批锁定与防重机制、首阶段对话内混合主动规则，以及部署编排、Langfuse 可观测性与分级验证方案。

## 1. 会话端点与 AG-UI 流式交互契约

Agent Service 统一使用 `/api/agent/v1` 前缀，全部业务接口均需携带有效 1.0 访问令牌（`Authorization: Bearer <accessToken>`），所有会话操作均校验 `agent_threads.user_id == AgentRuntimeContext.user_id`。

### 1.1 HTTP 端点清单

| 端点 | 方法 | 职责 |
| --- | --- | --- |
| `/api/agent/v1/threads` | `POST` | 创建新会话，写入 `agent_threads`；可选携带入口上下文（如从传统草稿页带入的 `draft_id` 或任务详情页带入的 `task_id`） |
| `/api/agent/v1/threads` | `GET` | 分页查询本人会话目录（按 `updated_at` 倒序） |
| `/api/agent/v1/threads/{threadId}` | `GET` | 读取会话当前全量快照（近期消息、最新 `active_draft` 与 `state_version`、活跃 `ui_surfaces`、当前 `pending_approval`），支撑客户端冷启动与断线恢复 |
| `/api/agent/v1/threads/{threadId}` | `DELETE` | 归档或删除本人会话记录 |
| `/api/agent/v1/threads/{threadId}/runs/stream` | `POST` | **AG-UI 主流式交互端点**（SSE `text/event-stream`），统一承载自然语言消息、生成式 UI 表单/按钮事件与 Interrupt 恢复输入 |
| `/api/agent/v1/threads/{threadId}/runs/{runId}/cancel` | `POST` | 取消指定运行中的 Run，中止当前模型生成与未提交工具调用 |
| `/api/agent/v1/memories` 等 | `GET` / `PATCH` / `DELETE` | 本人长期记忆查看与管理（详见 [记忆与草稿同步设计](memory-and-data.md#43-提取更新召回与用户自助管理)） |
| `/api/agent/v1/health` | `GET` | 进程、PostgreSQL（pgvector）及 1.0 Business Service 连通性健康检查 |

### 1.2 AG-UI 请求输入与流式事件映射

`POST /api/agent/v1/threads/{threadId}/runs/stream` 支持三类请求载荷（均携带可选 `client_state_version` 与 `X-Trace-Id`）：

1. **`user_message`**：用户自然语言输入（可选附带当前客户端聚焦的 `surface_id`）。
2. **`ui_action`**：用户在生成式 UI 上的结构化交互提交（`surface_id`、`action_id`、`payload`，例如在 `TaskDraftEditor` 中修改并保存字段、在 `TaskList` 中点选某个任务）。
3. **`interrupt_resume`**：对挂起中断的明确响应（回答 `ask_user` 表单，或提交 `approval_decision`：`APPROVE` / `REJECT` + `approval_id` + `state_version`）。

服务端以标准 **AG-UI SSE 事件流**（`Cache-Control: no-store`、`X-Accel-Buffering: no`）推送真实执行事件：

| 事件类别 | AG-UI 事件类型 | 语义与客户端处理 |
| --- | --- | --- |
| **执行生命周期** | `RUN_STARTED`、`RUN_FINISHED`、`RUN_ERROR` | 标识单次 Run 起止与结构化错误码（如 `AUTHENTICATION_REQUIRED` 触发客户端刷新令牌） |
| **真实流式文本** | `TEXT_MESSAGE_START` → `TEXT_MESSAGE_CONTENT` → `TEXT_MESSAGE_END` | 实时透传模型增量 Token，禁止使用预写文本片段模拟流式响应 |
| **工具执行进度** | `TOOL_CALL_START`、`TOOL_CALL_ARGS`、`TOOL_CALL_RESULT`、`TOOL_CALL_END` | 向客户端展示“正在查询任务大厅 / 正在同步草稿”等实时状态，不暴露敏感凭据 |
| **共享状态同步** | `STATE_SNAPSHOT`、`STATE_DELTA` | 同步 `active_draft`、`state_version`、`active_task_context` 等逻辑状态（支持 JSON Patch 增量更新） |
| **A2UI 界面事件** | 自定义事件 `a2ui.surface_render`、`a2ui.data_update`、`a2ui.surface_remove` | 驱动客户端 AGenUI 渲染新 Surface、局部刷新绑定数据模型或移除已结束界面 |
| **中断挂起事件** | 自定义事件 `agent.interrupt` | 通知客户端当前 Run 已暂停等待输入或审批，携带 `interrupt_type`（`ASK_USER` / `APPROVAL`）、`approval_id`、`state_version` 与锁定摘要 |

## 2. A2UI 受控组件目录与 AGenUI 渲染边界

所有生成式 UI 必须严格限定在预定义组件目录（Component Catalog）内。服务端在发出 A2UI 载荷前执行 Pydantic Schema 与组件白名单校验，HarmonyOS 客户端 AGenUI 渲染前执行二次白名单校验，彻底杜绝动态 HTML/JS 或未注册组件注入。

### 2.1 第一类：受控业务组件（7 个 CampusBridge 专属原生组件）

| 组件标识 | 业务语义 | 核心数据绑定字段 |
| --- | --- | --- |
| `TaskCard` | 单个互助任务卡片 | `taskId`、`title`、`category`、`matchingMode`、`rewardType`/`rewardAmount`/`rewardDescription`、`campus`、`location`、`deadline`、`status`、`publisherCreditLevel` |
| `TaskList` | 任务发现与推荐列表 | `items: TaskCard[]`、`matchReasons`、`total`、`hasMore`、分页与筛选快捷动作 |
| `TaskDraftEditor` | 任务发布交互草稿表单 | `draftId`、`persisted`（是否已同步 1.0 草稿箱）、`stateVersion`、14 个任务草稿字段、`missingRequiredFields`、保存修改与发起发布动作 |
| `ApplicantComparison` | 候选申请者横向对比视图 | `taskId`、`applicants[]`（昵称、头像、实名标记、信用分/档位、接单完成数与好评率、申请留言）、选定申请者动作 |
| `UserCreditBadge` | 用户公开信用与评价画像 | `userId`、`nickname`、`verified`、`creditScore`、`creditLevel`、`averageRating`、分角色完成数与好评率 |
| `FulfillmentTracker` | 单次履约状态与进度视图 | `fulfillmentId`、`taskId`、`status`、冷静期/24 小时超时提示、受权 `routeHint`、最新完成凭证与驳回说明、快捷下一步动作 |
| `ApprovalConfirmPanel` | 高影响写操作审批面板 | `approvalId`、`stateVersion`、`actionTitle`、`summaryRows`（锁定参数键值对）、`riskNotice`（资金冻结/扣分/不可修改等提示）、确认与取消按钮 |

### 2.2 第二类：声明式通用组合原语（AGenUI / A2UI 标准子集）

- **布局与容器**：`Column`、`Row`、`Card`、`Divider`。
- **文本与状态展示**：`Text`、`Badge`、`KeyValueRow`、`AlertBanner`。
- **受控输入控件**：`TextField`、`NumberField`、`DateTimePicker`、`Select`、`ChipGroup`、`Switch`。
- **动作绑定（`Button`）**：仅支持四种受控动作类型：
  1. `client_local`：纯客户端本地状态切换（展开/折叠、临时输入校验），不触发网络请求；
  2. `ui_action`：向 `/runs/stream` 回传结构化表单/选项动作，驱动服务端状态与草稿同步；
  3. `approval_decision`：向 `/runs/stream` 回传 `interrupt_resume` 审批决定；
  4. `navigate_native`：跳转 HarmonyOS 既有确定性页面（如实名认证上传页、全平台私聊窗口、传统草稿箱页、任务详情页）。

## 3. 四类交互原语与自然语言/UI 双向协同

主 Agent 通过四个内部交互原语工具控制生成式 UI，保持“非阻塞展示”与“阻塞中断”的清晰边界：

| 交互原语 | 是否触发 Interrupt | 适用场景与行为 |
| --- | --- | --- |
| `show_ui(surface_id, components, data_model)` | 否 | 展示任务搜索结果、履约进度、待办汇报或用户画像；发出 `a2ui.surface_render` 后继续推理或自然结束本轮 |
| `update_ui(surface_id, data_patch, component_patch?)` | 否 | 对当前活跃 Surface 做增量更新（如用户用自然语言修改了草稿报酬，仅更新 `TaskDraftEditor` 绑定数据与 `state_version`，保留界面上下文不整页闪烁） |
| `ask_user(surface_id, prompt, components, data_model)` | 是（`ASK_USER`） | 缺少推进所需的关键信息时渲染轻量澄清选项或表单并暂停，等待用户经表单或自然语言任一方式回复后恢复 |
| `request_approval(action_name, locked_params, risk_summary, ui_summary)` | 是（`APPROVAL`） | 任何高影响写操作执行前强制调用，生成 `PendingApprovalState`、渲染 `ApprovalConfirmPanel` 并暂停等待用户确认 |

**双向协同一致性规则**：用户在 `TaskDraftEditor` 中键入内容尚未提交时，仅保存在 ArkUI 本地临时态；一旦用户提交表单（`ui_action`）或在输入框用自然语言提出修改（`user_message`），均汇聚至服务端同一份 `active_draft` 并实时双向同步至 1.0 `task_drafts`，随后通过 `STATE_DELTA` 与 `a2ui.data_update` 同步刷新客户端视图。

## 4. 高影响写操作审批锁定与防重机制

凡是 [业务工具目录](runtime-and-tools.md#42-工具清单10-映射与权限分级) 中标记为**高影响写**的操作（发布任务、取消任务、删除草稿、直接抢单、提交/撤回申请、选定申请者、提交完成凭证、确认/驳回凭证、接单者退出、发起/补证争议、提交互评、发布社区帖/回复），一律遵循“**锁定参数 → 暂停审批 → 校验版本 → 防重执行**”闭环：

```mermaid
flowchart TB
    Call["Agent 拟执行高影响写操作"] --> Pre["前置业务检查<br/>实名 / 必填字段 / 积分余额 / 状态"]
    Pre -->|前置不满足| Explain["不挂起审批，直接向用户说明原因与引导"]
    Pre -->|前置通过| Lock["生成 approval_id 与规范化 param_digest<br/>写入 pending_approval（绑定 state_version）"]
    Lock --> Pause["LangGraph Interrupt 挂起<br/>下发 ApprovalConfirmPanel 与 agent.interrupt"]
    Pause --> Decision{"用户提交 interrupt_resume"}
    Decision -->|取消 / 拒绝| Clear["清空 pending_approval，不调 1.0 写接口"]
    Decision -->|修改草稿或超时导致版本变化| Stale["state_version 不匹配 → 拒绝旧确认<br/>要求基于最新状态重新生成审批"]
    Decision -->|确认（APPROVE）| Guard["写 agent_write_executions（PENDING）<br/>唯一键 (user_id, thread_id, approval_id)"]
    Guard -->|已存在 SUCCEEDED| Replay["直接返回首次结果，不重复调用 1.0"]
    Guard -->|首次执行| Exec["直接使用 locked_params 调用 1.0 Business API<br/>（不交由模型二次拼参）"]
    Exec -->|成功| Done["更新记录为 SUCCEEDED，清空 pending_approval<br/>推送最新业务结果卡片"]
    Exec -->|1.0 返回 401 令牌过期| Refresh["保留 pending_approval，通知客户端刷新令牌后重试"]
    Exec -->|1.0 返回业务冲突 409| Fail["标记记录为 FAILED，返回冲突事实供重新决策"]
```

**关键安全不变量**：

1. **参数锁定防漂移**：恢复执行时，服务端直接读取 `pending_approval.locked_params` 序列化后发给 1.0 Business API，模型无法在审批与执行之间篡改金额、对象 ID 或动作类型。
2. **版本校验防旧卡误触**：草稿或目标任务状态在审批挂起期间发生任何修改，`state_version` 递增且 `pending_approval` 作废；客户端误点旧确认卡片时直接拦截，不产生业务副作用。
3. **双层防重**：`agent_write_executions` 唯一约束拦截同一审批的并发双击或网络重试；任务发布优先调用 `POST /api/v1/task-drafts/{draftId}/publish`，依托 1.0 发布即删草稿的事务语义提供第二层数据库防重。

## 5. 首阶段对话内混合主动交互策略

首阶段聚焦**对话内混合主动**，遵循“明确触发条件、不打扰、不越权写操作”原则：

| 触发时机 | 触发条件 | Agent 主动行为 | 用户可控性 |
| --- | --- | --- | --- |
| **开场待办汇报** | 会话首次进入且 `briefing_done == False`，调用 `get_my_pending_briefing` 发现存在未读通知、待处理申请、待确认交付或即将到期招募任务 | 展示可折叠的轻量待办摘要卡片，附带“查看申请对比”“去验收”等快捷动作按钮；无待办时完全静默不打扰 | 可直接忽略、折叠或输入任意新诉求 |
| **起草缺项澄清与门槛提醒** | 识别到任务缺少必填字段、用户未实名、或 `ONLINE` 报酬超过实时积分可用余额 | 主动通过 `TaskDraftEditor` 高亮缺失项，或给出实名认证页跳转入口与调整报酬建议 | 用户可按任意顺序修改，或调整为 `FREE`/`OFFLINE` |
| **不可变与风险规则预提示** | 用户试图修改已发任务、取消执行中任务、超时退出履约（超过 5 分钟冷静期）或提交 1～2 星评价 | 主动说明 1.0 规则并给出合法替代方案（如一键取消并预填新草稿、提示 `-6` 信用分影响、引导填写差评原因） | 须经用户确认才执行后续动作 |
| **候选人与任务匹配建议** | 发布者查看多名申请者，或用户按模糊条件找任务 | 主动结合实时信用档位、分角色好评率及用户长期偏好生成对比说明与推荐理由，明确标出“根据你的历史偏好” | 推荐仅作参考，最终选择由用户确认 |

## 6. 部署拓扑扩展、可观测性与分级验证

### 6.1 容器编排与 Nginx 网关扩展

在现有 `deploy/` 体系中独立新增 Agent Service 编排配置（不改动 1.0 业务库与 Redis 数据卷）：

- **新增容器服务**：
  - `agent`：基于 `uv` 构建的 Python FastAPI/Uvicorn 服务，容器内监听 `8000`，连接 1.0 Business Service 与专属 PostgreSQL；
  - `agent-postgres`：官方 `pgvector/pgvector:pg16` 镜像，独立持久化数据卷 `agent_pg_data`；
  - `langfuse`（可选可观测 profile）：自托管 Langfuse 服务，供本地联调与演示链路观测。
- **Nginx 路由规则**：新增 `location /api/agent/` 反向代理至 `http://agent:8000`，对流式端点显式配置 `proxy_http_version 1.1`、`proxy_buffering off`、`chunked_transfer_encoding on` 与 `proxy_read_timeout 300s`，防止代理层缓冲导致流式输出与中断事件延迟。
- **配置与密钥边界**：`AGENT_DATABASE_URL`、`BUSINESS_API_BASE_URL`、`JWT_SECRET`（与 1.0 共享同一密钥值）、模型槽位密钥与 `LANGFUSE_*` 全部经外部 `.env` 或受保护环境配置注入，仓库仅保留 `.env.example` 模板。

### 6.2 可观测性（Langfuse）

通过 LangChain / LangGraph 的 Langfuse CallbackHandler 自动采集每次 Run 的完整观测数据：

- **统一关联键**：每次 Run 绑定 `trace_id`（与 1.0 `X-Trace-Id` 对齐）、`session_id`（对应 `thread_id`）与脱敏 `user_id`，支持跨 Agent Service 与 1.0 Business Service 串联排查；
- **关键观测维度**：各模型槽位（`main_agent` / `summarization` / `memory_extraction` / `embedding`）的输入/输出 Token、缓存命中 Token、耗时与错误率；每个业务工具的调用耗时与 1.0 错误码；Interrupt 触发与审批通过/拒绝率；
- **敏感脱敏**：在回调过滤层剥离 `Authorization` 令牌及用户隐私文本，避免凭据进入观测系统。

### 6.3 分级验证策略

| 验证层级 | 目录与方式 | 核心覆盖范围 |
| --- | --- | --- |
| **静态检查与单元测试** | `Ruff` + `pytest tests/unit/` | JWT 验签与过期拒绝、1.0 错误码转译、工具输出裁剪、草稿 `updatedAt` 冲突合并、A2UI 白名单校验、审批参数摘要与旧版本拒绝 |
| **真实双库集成测试** | `pytest tests/integration/`（真实 PostgreSQL+pgvector 与 1.0 测试实例） | Checkpointer 中断挂起与刷新令牌后恢复、Store 跨用户隔离与 `pgvector` 检索、`task_drafts` 全程实时双向同步、1.0 原生客户端刷新轮换与重放撤销、`agent_write_executions` 并发防重 |
| **核心业务行为评测** | `pytest tests/evals/`（配合 Langfuse 评测记录） | 口语澄清→双向草稿修改→确认发布、未实名拦截引导、已发任务取消重发、历史过时余额不替代实时查询、候选人对比选人、履约验收/冷静期退出提醒、提示注入防越权与隐私不泄露 |
