# 交互协议、生成式 UI 与部署设计

**版本：** 2.0 · **更新日期：** 2026-12-12

**用途：** 依据 [2.0 需求规格](../srs.md) 与 [2.0 总体架构](../architecture.md)，冻结 Agent Service（`/api/agent/v1`）对外 HTTP 与 AG-UI 1.0 线协议、冷启动统一时间线契约、A2UI v0.9 受控组件目录、高影响写操作审批防重边界、对话内主动交互原则以及部署与观测规范。

## 1. HTTP 端点与统一响应信封

Agent Service 统一使用 `/api/agent/v1` 前缀，除健康检查外全部接口须携带有效 1.0 JWT（`Authorization: Bearer <accessToken>`），会话操作严格校验 `agent_threads.user_id == AgentRuntimeContext.user_id`。

### 1.1 非流式响应与错误信封（对齐 1.0）

- **成功响应**：`{ "code": "SUCCESS", "message": "ok", "data": <T>, "meta": { "requestId": "<trace_id>" } }`
- **错误响应**：`{ "code": "<ERROR_CODE>", "message": "<说明>", "errors": [{ "field": "...", "message": "..." }], "meta": { "requestId": "<trace_id>" } }`
- **核心错误码**：`VALIDATION_FAILED`（400）、`AUTHENTICATION_REQUIRED`（401）、`ACCESS_DENIED`（403）、`RESOURCE_NOT_FOUND`（404）、`APPROVAL_STALE` / `RUN_ALREADY_ACTIVE` / `WRITE_ALREADY_ATTEMPTED`（409）、`SERVICE_UNAVAILABLE` / `INTERNAL_ERROR`（503/500）。

### 1.2 HTTP 端点清单

| 端点 | 方法 | 协议类型 | 职责 |
| --- | --- | --- | --- |
| `/api/agent/v1/threads` | `POST` | REST | 创建新会话，可选携带入口引用 `draftId` 或 `taskId`（仅记录引用，不复制 1.0 草稿全量字段） |
| `/api/agent/v1/threads` | `GET` | REST | 分页查询本人活跃会话目录（`page`、`size`，按 `updated_at` 倒序） |
| `/api/agent/v1/threads/{threadId}` | `GET` | REST | 冷启动与断线恢复：返回会话元数据、按时间顺序排列的统一对话流 `timeline`（支持分页）及当前状态摘要 |
| `/api/agent/v1/threads/{threadId}` | `DELETE` | REST | 归档删除本人会话（受进程内会话互斥保护） |
| `/api/agent/v1/threads/{threadId}/runs/stream` | `POST` | AG-UI 1.0 SSE | 主流式交互端点（`text/event-stream`、`Cache-Control: no-store`、`X-Accel-Buffering: no`） |
| `/api/agent/v1/threads/{threadId}/runs/{runId}/cancel` | `POST` | REST | 取消指定运行中的 Run，中止当前模型流与未提交工具调用 |
| `/api/agent/v1/memories` 等 | `GET` / `PATCH` / `DELETE` | REST | 本人长期记忆与偏好画像查看、修正和单条删除（见 [记忆与状态边界设计](memory-and-data.md#43-提取单轮召回复用与自助管理接口)） |
| `/api/agent/v1/health` | `GET` | 公开只读 | 进程、PostgreSQL（`pgvector`）与 1.0 Business Service 连通性健康检查 |

> 任务草稿表单的创建与保存直接调用 1.0 `/api/v1/task-drafts`，不经 Agent Service 代理；每日签到等纯确定性业务按钮同样由客户端直调 1.0。

### 1.3 冷启动会话详情统一时间线契约（`GET /api/agent/v1/threads/{threadId}`）

为确保客户端冷启动或切换会话后能够按原顺序完整还原文本消息与生成式 UI 的混排位置，并支持长会话向上翻页，`GET /api/agent/v1/threads/{threadId}` 支持查询参数 `before`（可选游标，用于向前加载更早条目）与 `limit`（默认 `30`，上限 `100`），返回结构约定如下（全 camelCase）：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| 会话基础字段 | 对象展开 | `threadId`、`title`、`activeDraftId`、`status`、`lastMessagePreview`、`createdAt`、`updatedAt` |
| `timeline` | `TimelineItem[]` | 按时间正序（旧 → 新）排列的统一对话流条目，每项包含 `itemId`、`kind`（`"message"` 或 `"surface"`）、`createdAt`，以及：<br>• `kind == "message"`：`role`（`"user"` / `"assistant"`）、`content`（Markdown 文本）<br>• `kind == "surface"`：`surfaceId`、`operations`（该 Surface 当前最新完整快照的 A2UI v0.9 操作数组） |
| `hasMore` / `nextBefore` | `boolean` / `string \| null` | 是否存在更早历史及下一页 `before` 游标 |
| `activeDraftId` | `int \| null` | 当前会话绑定的 1.0 草稿编号（前端渲染草稿表单时直拉 1.0 最新草稿） |
| `activeTaskContext` | `object \| null` | 当前讨论的正式任务/履约轻量引用（`taskId`、可选 `fulfillmentId`、`roleInTask`） |
| `pendingApproval` | `object \| null` | 当前挂起的审批摘要（含 `interruptId`、`approvalId`、`actionName`、`actionTitle`、`summary`、`riskSummary`、`draftId`、`draftUpdatedAt`）；无挂起审批时为 `null` |

## 2. AG-UI 1.0 + A2UI v0.9 线协议（已冻结）

服务端基于 `ag-ui-protocol`（1.0）与 `ag-ui-langgraph` 输出标准事件流，动态界面描述严格遵循 **A2UI v0.9**，与鸿蒙端 `@ag-ui/client` + `AGenUI` 直接对接。

### 2.1 流式请求载荷（`RunAgentInput`）

`POST /api/agent/v1/threads/{threadId}/runs/stream` 接收标准 AG-UI `RunAgentInput`（`threadId` 须与路径参数一致，`runId` 唯一标识本次执行）：

1. **自然语言输入**：携带最新 `user` 消息的 `messages` 列表。
2. **需模型决策的 A2UI 客户端交互**：在 `forwardedProps.userAction` 中传递标准动作对象（`name`、`surfaceId`、`sourceComponentId`、`context`）。
3. **中断恢复（审批决策或 `ask_user` 回复）**：在 `resume[]` 中提交单条 `ResumeEntry`（`interruptId`、`status`: `"resolved"` / `"cancelled"`、`payload`）。高影响写审批的 `payload` 携带 `approvalId`、`decisions: [{ "type": "approve" | "reject" }]` 及锁定版本校验字段（如草稿相关操作的 `draftUpdatedAt`）。

### 2.2 服务端 SSE 事件流

| 语义 | AG-UI 1.0 事件类型 | 关键载荷契约 |
| --- | --- | --- |
| **执行起止与中断** | `RUN_STARTED`、`RUN_FINISHED`、`RUN_ERROR` | `RUN_FINISHED.outcome` 为 AG-UI 1.0 **对象结构**：正常结束时 `outcome: { "type": "success" }`；因审批或 `ask_user` 暂停时 `outcome: { "type": "interrupt", "interrupts": [{ "id", "reason", "message", "toolCallId", "metadata", "responseSchema" }] }`。认证过期通过 `RUN_ERROR`（`code: "AUTHENTICATION_REQUIRED"`）或认证重试中断通知客户端刷新令牌 |
| **真实流式文本** | `TEXT_MESSAGE_START` → `TEXT_MESSAGE_CONTENT` → `TEXT_MESSAGE_END` | 实时透传主模型增量 Token，禁止预写文本模拟流式 |
| **工具执行进度** | `TOOL_CALL_START` → `TOOL_CALL_ARGS` → `TOOL_CALL_END` → `TOOL_CALL_RESULT` | 展示正在执行的业务工具与脱敏结果 |
| **共享状态同步** | `STATE_SNAPSHOT`、`STATE_DELTA` | 同步 `activeDraftId`、`activeTaskContext`、`pendingApproval` 等轻量共享状态（RFC 6902 JSON Patch） |
| **A2UI v0.9 界面事件** | `ACTIVITY_SNAPSHOT` / `ACTIVITY_DELTA`（`activityType: "a2ui-surface"`） | `content.a2ui_operations` 承载标准 A2UI v0.9 操作数组：`createSurface`、`updateComponents`（扁平邻接表，`root` 为根节点）、`updateDataModel`、`deleteSurface` |

## 3. A2UI v0.9 受控组件目录与交互原语

CampusBridge 扩展目录 `https://campusbridge.local/a2ui/v0_9/campus_catalog.json` 继承 A2UI v0.9 基础目录。服务端发出前执行白名单校验，鸿蒙端 AGenUI 渲染前执行二次白名单校验。

### 3.1 7 个 CampusBridge 专属业务组件

| 组件名 | 业务语义 | 核心绑定属性与动作边界 |
| --- | --- | --- |
| `TaskCard` | 单个互助任务卡片 | `taskId`、`title`、`category`、`matchingMode`、`rewardType`/`rewardAmount`/`rewardDescription`、`campus`、`location`、`deadline`、`status`、`publisherCreditLevel` |
| `TaskList` | 任务发现与推荐列表 | `items`、`matchReasons`、`total`、`hasMore`、`actions` |
| `TaskDraftEditor` | 任务发布交互草稿表单 | `draftId`、`fields`、**`missingRequiredFields`**（全端统一缺项字段名）；保存草稿由客户端直调 1.0 `/api/v1/task-drafts`，发起发布派发 `userAction` |
| `ApplicantComparison` | 候选申请者横向对比视图 | `taskId`、`applicants`（信用档位、分角色完成数与好评率、申请留言）、选定动作 |
| `UserCreditBadge` | 用户公开信用与评价画像 | `userId`、`nickname`、`verified`、`creditScore`、`creditLevel`、`averageRating`、关注/互关态与分角色统计 |
| `FulfillmentTracker` | 单次履约状态与进度视图 | `fulfillmentId`、`taskId`、`status`、`routeHintAvailable`（布尔标记，不携带 `routeHint` 原文）、`latestProof`、`rejectReason`、`actions`（含跳转原生履约详情页查看交付提示与带图上传） |
| `ApprovalConfirmPanel` | 高影响写操作审批面板 | `interruptId`、`approvalId`、`actionTitle`、`summaryRows`、`riskNotice`、确认/取消按钮（触发 `RunAgentInput.resume`） |

### 3.2 A2UI v0.9 基础通用原语与动作语义

- **基础原语**：容器（`Column`、`Row`、`Card`、`List`、`Tabs`、`Divider`）、展示（`Text`、`Badge`、`Icon`、`Image`、`Markdown`、`AlertBanner`）、受控输入（`TextField`、`CheckBox`、`ChoicePicker`、`DateTimeInput`、`Slider`）与 `Button`。
- **四类动作语义**：
  1. **本地界面切换**（`functionCall: toggle`）：纯客户端展开/折叠等交互；
  2. **客户端直调 1.0 业务接口**（如保存任务草稿、签到）：不经 Agent 推理；
  3. **回传 AG-UI 事件**（`event` → `forwardedProps.userAction` 或 `resume`）：触发 Agent 继续推理或恢复中断；
  4. **原生页面跳转**（`functionCall: navigateNative`）：跳转实名认证页（`verification`）、私聊（`privateChat`）、传统草稿箱（`taskDrafts`）、任务/履约详情与带图上传页（`taskDetail` / `fulfillmentDetail`）。

### 3.3 面向主 Agent 的 3 个 UI 原语工具

| 原语工具 | 是否中断 | 职责 |
| --- | --- | --- |
| `show_ui(surface_id, components, data_model)` | 否 | 渲染新 Surface 并记录到时间线快照 |
| `update_ui(surface_id, data_path, value, components?)` | 否 | 增量下发 `updateDataModel`（及可选 `updateComponents`），并在持久化状态中覆盖保存该 Surface 的最新完整快照 |
| `ask_user(surface_id, prompt, components, data_model)` | 是 | 缺关键信息无法推进时渲染澄清表单并挂起，用户经表单或自然语言任一方式回复后恢复并退场清理该临时表单 |

## 4. 高影响写操作审批锁定与防重边界

全部高影响写工具均受统一审批机制拦截，遵循“**锁定参数 → 暂停审批 → 防重执行**”闭环，仅开放 `approve` 与 `reject`（不开放模型层面 `edit`）：

1. **审批卡内容与单一裁决点**：确认卡仅展示“要做什么（`actionTitle`）+ 锁定参数摘要（`summaryRows`）+ 通用风险说明（`riskNotice`，如退出履约提示“接单 5 分钟内退出不扣分，超时扣 6 信用分，以提交时为准”）”，不在弹卡前重复计算 1.0 状态机或冷静期。
2. **参数与草稿版本锁定**：恢复执行时直接按挂起时锁定的参数（比对 `param_digest`）调用 1.0 API，不交由模型二次拼参；对草稿发布或删除，同步比对 1.0 当前 `draftUpdatedAt`，若挂起期间草稿已被修改则拒绝旧确认（`409 APPROVAL_STALE`）。
3. **防重与失败分流策略**（基于 `agent_write_executions` 唯一约束 `(user_id, thread_id, approval_id)`）：
   - **已执行成功（`SUCCEEDED`）的重放**：直接返回首次结果摘要，绝不重复调用 1.0；
   - **明确未发出（如无法连接 1.0）或 `401` 令牌过期**：撤回 `PENDING` 占位，允许客户端刷新令牌或重试；
   - **明确业务拒绝（1.0 返回 4xx）**：标记记录为 `FAILED`，将 1.0 拒绝原因直接反馈用户；
   - **请求已发出但读超时或 5xx（不确定 1.0 是否已生效）**：保留拦截记录防止重复扣款/发单，向用户明确提示“请求超时或服务异常，请先核对任务/订单是否已生效，未生效再重新发起”，不在 2.0 另建自动对账机制。

## 5. 首阶段对话内混合主动交互原则

首阶段聚焦**对话内主动协助**，不设新开空会话自动全量扫库生成待办卡片的机制（通知角标、待验收与签到总览由传统页面直接复用 1.0）：

- **缺项澄清与规则提醒**：起草任务或提出违规/受限操作（修改已发任务、取消履约中任务、未实名发单等）时，依托 Skills 主动解释 1.0 规则并给出合法替代路径（如取消后预填新草稿、跳转原生实名认证页）。
- **轻量待办响应**：用户主动询问“最近有什么要处理的”时，调用 `list_unread_notifications` 读取 1.0 未读站内通知并汇总建议动作。
- **对比与推荐参考**：发布者查看申请者或用户按偏好找任务时，结合信用画像与长期偏好给出可忽略的匹配理由与对比视图，所有写决策均交由用户确认。

## 6. 部署、观测与分级验证边界

- **容器与网关**：`agent-service`（监听 `8000`）与 `agent-postgres`（`pgvector/pgvector:pg16`，独立卷 `agent_pg_data`）纳入仓库既有 `deploy/` 编排，不改动 1.0 MySQL/Redis 卷。Nginx 新增 `location /api/agent/` 反向代理至 `agent-service:8000`，显式关闭代理缓冲（`proxy_buffering off`）并配置合理流式读超时（`300s`）。密钥与模型配置全部经外部环境变量注入。
- **可观测性（Langfuse）**：通过回调采集每次 Run 的 `trace_id`（对齐 1.0 `X-Trace-Id`）、`session_id`（`thread_id`）、脱敏 `user_id`、各模型槽位 Token/延迟/缓存命中与工具耗时，回调层剥离 `Authorization` 与隐私文本。
- **分级验证**：
  - **静态检查与单元测试**（`Ruff` + `pytest tests/unit/`）：JWT 验签、错误转译、进程内会话互斥、无损请求上下文裁剪、A2UI v0.9 白名单、Surface 快照覆盖/退场与审批防重分流；
  - **真实双库集成测试**（`pytest tests/integration/`，对接真实 PostgreSQL+`pgvector` 与 1.0 测试实例）：冷启动 `timeline` 混排还原与分页、Checkpointer 中断恢复、Store 跨用户隔离与单轮召回复用、1.0 `/auth/token/*` 轮换重放、`agent_write_executions` 防重；
  - **核心行为评测**（`pytest tests/evals/`）：覆盖起草发布、未实名引导、取消重发、过时记忆不替代实时查询、候选人对比、防提示注入与 `routeHint` 隐私边界。
