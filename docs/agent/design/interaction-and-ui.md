# 交互协议、生成式 UI、审批防重与部署详细设计

**版本：** 1.1 · **更新日期：** 2026-12-11

**用途：** 依据 [2.0 需求规格](../srs.md) 与 [2.0 总体架构](../architecture.md)，冻结 Agent Service（`agent-service/`）对外 REST/AG-UI 1.0 线协议、统一响应与错误信封、确定性草稿直调通道、与 HarmonyOS AGenUI 对齐的 **A2UI v0.9** 载荷结构与组件目录、基于 `HumanInTheLoopMiddleware` 的审批锁定与防重机制、首阶段对话内混合主动规则，以及部署编排、Langfuse 观测与分级验证方案。

## 1. 会话端点、统一响应信封与双通道分离

Agent Service 统一使用 `/api/agent/v1` 前缀，全部业务接口均须携带有效 1.0 访问令牌（`Authorization: Bearer <accessToken>`），所有会话操作均校验 `agent_threads.user_id == AgentRuntimeContext.user_id`。

### 1.1 统一非流式响应与错误信封（对齐 1.0 契约）

所有非流式 JSON 接口沿用与 1.0 一致的外层响应格式，响应头统一回传 `X-Trace-Id`（与 `meta.requestId` 一致）：

- **成功响应**：`{ "code": "SUCCESS", "message": "ok", "data": <T>, "meta": { "requestId": "<trace_id>" } }`
- **错误响应**：`{ "code": "<ERROR_CODE>", "message": "<人类可读说明>", "errors": [{ "field": "...", "message": "..." }], "meta": { "requestId": "<trace_id>" } }`
- **典型错误码**：`AUTHENTICATION_REQUIRED`（401）、`ACCESS_DENIED`（403）、`RESOURCE_NOT_FOUND`（404）、`VALIDATION_FAILED`（400）、`DRAFT_VERSION_CONFLICT` / `APPROVAL_STALE` / `RUN_ALREADY_ACTIVE`（409）、`SERVICE_UNAVAILABLE` / `INTERNAL_ERROR`（503/500）。

### 1.2 HTTP 端点清单（明确分离确定性直调与 AG-UI 模型流）

| 端点 | 方法 | 通道类型 | 职责 |
| --- | --- | --- | --- |
| `/api/agent/v1/threads` | `POST` | 确定性 REST | 创建新会话，写入 `agent_threads`；可选携带入口上下文 `draftId` 或 `taskId`（带 `draftId` 时立即回填 `active_draft`） |
| `/api/agent/v1/threads` | `GET` | 确定性 REST | 分页查询本人会话目录（`page`、`size`，按 `updated_at` 倒序） |
| `/api/agent/v1/threads/{threadId}` | `GET` | 确定性 REST | 读取会话全量快照（近期消息、最新 `activeDraft` 与 `stateVersion`、活跃 A2UI Surface 快照、当前 `pendingApproval`），支撑冷启动与断线恢复 |
| `/api/agent/v1/threads/{threadId}` | `DELETE` | 确定性 REST | 归档或删除本人会话记录 |
| `/api/agent/v1/threads/{threadId}/draft` | `PUT` | **确定性直调（0 次 LLM 调用）** | 承接 `TaskDraftEditor` 表单直接修改保存：校验 `clientStateVersion`，调用 `DraftSyncService` 实时双向同步 1.0 `task_drafts` 并更新 Checkpointer State（`stateVersion + 1`、作废旧审批），返回最新 `TaskDraftState` 与对应 A2UI v0.9 `updateDataModel` 补丁 |
| `/api/agent/v1/threads/{threadId}/runs/stream` | `POST` | **AG-UI 1.0 SSE 流** | 主流式交互端点（`text/event-stream`、`Cache-Control: no-store`、`X-Accel-Buffering: no`），承载自然语言消息、需模型决策的 A2UI `userAction` 以及 `RunAgentInput.resume` 中断恢复 |
| `/api/agent/v1/threads/{threadId}/runs/{runId}/cancel` | `POST` | 确定性 REST | 取消运行中的 Run，中止当前模型流与未提交工具调用 |
| `/api/agent/v1/memories` 等 | `GET` / `PATCH` / `DELETE` | 确定性 REST | 本人长期记忆查看、画像修正与单条删除（见 [记忆与草稿同步设计](memory-and-data.md#43-提取更新召回与用户自助管理)） |
| `/api/agent/v1/health` | `GET` | 公开只读 | 进程、PostgreSQL（pgvector）及 1.0 Business Service 连通性健康检查 |

## 2. AG-UI 1.0 + A2UI v0.9 标准线协议（已冻结）

服务端直接基于 **`ag-ui-protocol >= 1.0.0`** 与 **`ag-ui-langgraph >= 0.1.0`** 构建流式交互链路，生成的界面描述严格遵循 **Google A2UI v0.9**（与 HarmonyOS 原生渲染器 **AGenUI** 直接对接），不再自定义私有流事件名或私有卡片协议。

### 2.1 AG-UI 请求载荷（`ag_ui.core.RunAgentInput`）

`POST /api/agent/v1/threads/{threadId}/runs/stream` 接收标准 `RunAgentInput` JSON（其中 `threadId` 须与路径 `{threadId}` 一致）：

- **自然语言对话**：填写 `threadId`、`runId`、`messages`（追加最新 `user` 消息）及可选 `forwardedProps.clientStateVersion`、`forwardedProps.activeSurfaceId`。
- **需模型决策的 A2UI 客户端交互（`userAction`）**：在 `forwardedProps.userAction` 中传递 AGenUI 上报的标准动作对象：
  ```json
  {
    "threadId": "th_01J...",
    "runId": "run_01J...",
    "messages": [],
    "forwardedProps": {
      "clientStateVersion": 3,
      "userAction": {
        "name": "compare_applicants",
        "surfaceId": "surface_task_42",
        "sourceComponentId": "btn_compare",
        "context": { "taskId": 42 }
      }
    }
  }
  ```
- **Interrupt 恢复（审批决策或 `ask_user` 表单提交）**：使用 AG-UI 1.0 标准 `resume` 数组，由 `ag-ui-langgraph` 自动映射为 LangGraph `Command(resume=...)`：
  ```json
  {
    "threadId": "th_01J...",
    "runId": "run_01J...",
    "messages": [],
    "forwardedProps": { "clientStateVersion": 3 },
    "resume": [
      {
        "interruptId": "<LangGraph Interrupt.id>",
        "status": "resolved",
        "payload": {
          "decisions": [{ "type": "approve" }],
          "approvalId": "appr_01J...",
          "stateVersion": 3
        }
      }
    ]
  }
  ```

### 2.2 AG-UI 服务端 SSE 事件流与 A2UI v0.9 封装

`LangGraphAgent` 显式配置 **`emit_interrupt_outcome=True`**（按 AG-UI 1.0 标准在中断时通过 `RUN_FINISHED` 报告 `outcome: "interrupt"`），并按以下事件映射推送：

| 语义 | 标准 AG-UI 事件类型 | 精确载荷约定 |
| --- | --- | --- |
| **执行起止与错误** | `RUN_STARTED`、`RUN_FINISHED`、`RUN_ERROR` | 正常完成时 `RUN_FINISHED.outcome = "success"`；遇到 `HumanInTheLoopMiddleware` 或 `ask_user` 暂停时，`RUN_FINISHED.outcome = "interrupt"` 且 `result` 包含标准 `AGUIInterrupt` 列表（`id`、`reason`、`message`、`toolCallId`、`responseSchema`、`metadata`） |
| **真实流式文本** | `TEXT_MESSAGE_START` → `TEXT_MESSAGE_CONTENT` → `TEXT_MESSAGE_END` | 实时透传主模型增量 Token，严禁预写文本模拟流式 |
| **工具执行可见性** | `TOOL_CALL_START` → `TOOL_CALL_ARGS` → `TOOL_CALL_END` → `TOOL_CALL_RESULT` | 展示正在执行的业务工具与脱敏结果，绝不透出 Bearer Token |
| **共享状态同步** | `STATE_SNAPSHOT`、`STATE_DELTA` | 同步 `activeDraft`、`stateVersion`、`activeTaskContext`、`pendingApproval` 摘要（RFC 6902 JSON Patch） |
| **A2UI v0.9 界面创建/组件更新/删除** | `ACTIVITY_SNAPSHOT`（`activityType: "a2ui-surface"`） | `content` 固定使用 `ag_ui_langgraph.A2UI_OPERATIONS_KEY`（`"a2ui_operations"`）承载 A2UI v0.9 操作数组：`createSurface`、`updateComponents`（扁平邻接表）、`updateDataModel`、`deleteSurface` |
| **A2UI v0.9 局部数据刷新** | `ACTIVITY_DELTA` 或 `ACTIVITY_SNAPSHOT`（含单条 `updateDataModel`） | 仅更新指定 `surfaceId` 下某个 JSON `path` 的数据模型，保持客户端表单输入焦点不整页重绘 |

会话详情与 AG-UI 状态使用 camelCase。`activeTaskContext` 包含 `taskId` 及已有的 `fulfillmentId`、`roleInTask`。`pendingApproval` 公开 `approvalId`、`actionName`、`stateVersion` 和 `riskSummary`，会话详情另含 `summary`。

**标准 A2UI v0.9 载荷示例（`ACTIVITY_SNAPSHOT`）**：

```json
{
  "type": "ACTIVITY_SNAPSHOT",
  "messageId": "msg_a2ui_01",
  "activityType": "a2ui-surface",
  "content": {
    "a2ui_operations": [
      {
        "version": "v0.9",
        "createSurface": {
          "surfaceId": "draft_editor_1",
          "catalogId": "https://campusbridge.local/a2ui/v0_9/campus_catalog.json"
        }
      },
      {
        "version": "v0.9",
        "updateComponents": {
          "surfaceId": "draft_editor_1",
          "components": [
            { "id": "root", "component": "Column", "children": ["editor"] },
            {
              "id": "editor",
              "component": "TaskDraftEditor",
              "draftId": { "path": "/draft/draftId" },
              "stateVersion": { "path": "/draft/stateVersion" },
              "fields": { "path": "/draft/fields" },
              "missingFields": { "path": "/draft/missingRequiredFields" }
            }
          ]
        }
      },
      {
        "version": "v0.9",
        "updateDataModel": {
          "surfaceId": "draft_editor_1",
          "path": "/draft",
          "value": { "draftId": 108, "stateVersion": 2, "fields": { "category": "ERRAND", "rewardType": "ONLINE", "rewardAmount": 15 } }
        }
      }
    ]
  }
}
```

## 3. A2UI v0.9 受控组件目录与交互原语

CampusBridge 定义扩展目录 `https://campusbridge.local/a2ui/v0_9/campus_catalog.json`，继承 A2UI v0.9 标准基础目录 `https://a2ui.org/specification/v0_9/basic_catalog.json`（与 `ag_ui_langgraph.BASIC_CATALOG_ID` 一致）。服务端发出前执行 Pydantic 白名单校验，HarmonyOS 客户端 AGenUI 渲染前执行二次白名单校验。

### 3.1 第一类：7 个 CampusBridge 专属业务组件

| 组件名 | 业务语义 | 绑定数据路径与关键属性 |
| --- | --- | --- |
| `TaskCard` | 单个互助任务卡片 | `taskId`、`title`、`category`、`matchingMode`、`rewardType`/`rewardAmount`/`rewardDescription`、`campus`、`location`、`deadline`、`status`、`publisherCreditLevel` |
| `TaskList` | 任务发现与推荐列表 | `items: TaskCard[]`、`matchReasons`、`total`、`hasMore`、分页与筛选快捷动作 |
| `TaskDraftEditor` | 任务发布交互草稿表单 | `draftId`、`persisted`（是否已同步 1.0 草稿箱）、`stateVersion`、14 个任务草稿字段、`missingRequiredFields`；点击“保存草稿”直接调确定性接口 `PUT /threads/{id}/draft`，点击“申请发布”派发 `userAction` |
| `ApplicantComparison` | 候选申请者横向对比视图 | `taskId`、`applicants[]`（昵称、头像、实名标记、信用分/档位、接单完成数与好评率、申请留言）、选定申请者动作 |
| `UserCreditBadge` | 用户公开信用与评价画像 | `userId`、`nickname`、`verified`、`creditScore`、`creditLevel`、`averageRating`、关注/互关状态、分角色完成数与好评率 |
| `FulfillmentTracker` | 单次履约状态与进度视图 | `fulfillmentId`、`taskId`、`status`、冷静期/24 小时超时提示、受权 `routeHint`、最新完成凭证与驳回说明、快捷下一步动作 |
| `ApprovalConfirmPanel` | 高影响写操作审批面板 | `interruptId`、`approvalId`、`stateVersion`、`actionTitle`、`summaryRows`（锁定参数键值对）、`riskNotice`（资金冻结/扣分/不可修改等提示）、确认与取消按钮（触发 `RunAgentInput.resume`） |

### 3.2 第二类：A2UI v0.9 基础通用原语（AGenUI 原生支持）

- **布局容器**：`Column`、`Row`、`Card`、`List`、`Tabs`、`Divider`。
- **信息展示**：`Text`、`Badge`、`Icon`、`Image`、`Markdown`、`AlertBanner`。
- **受控输入**：`TextField`、`CheckBox`、`ChoicePicker`、`DateTimeInput`、`Slider`。
- **动作按钮（`Button`）**：绑定四类明确路由语义——① 本地客户端状态切换（如展开/折叠）、② 确定性直调 `PUT /threads/{id}/draft`（表单草稿保存）、③ 回传 AG-UI `forwardedProps.userAction` 或 `resume`、④ 跳转鸿蒙既有原生页面（`navigateNative`：实名认证页、私聊窗口、传统草稿箱页、任务详情页）。

### 3.3 面向主 Agent 的 3 个 UI 原语工具

高影响写审批已由 `HumanInTheLoopMiddleware` 自动拦截，主 Agent 仅需绑定以下 3 个 UI 原语工具（均经过 A2UI v0.9 Schema 校验后再封装为 `ACTIVITY_SNAPSHOT`）：

| 原语工具 | 是否中断 | 职责 |
| --- | --- | --- |
| `show_ui(surface_id, components, data_model)` | 否 | 发出 `createSurface` + `updateComponents` + `updateDataModel`，非阻塞展示任务列表、草稿表单、候选人对比、履约进度或待办汇总 |
| `update_ui(surface_id, data_path, value, components?)` | 否 | 对已有 Surface 发出 `updateDataModel`（及可选 `updateComponents`），增量同步自然语言改动的草稿或任务数据，不整页重绘 |
| `ask_user(surface_id, prompt, components, data_model)` | 是（调用 LangGraph `interrupt(...)`） | 仅在缺失关键信息无法推进时渲染澄清表单/选项并挂起，等待用户通过表单或自然语言回复后恢复 |

## 4. 高影响写操作审批锁定与防重机制

[业务工具目录](runtime-and-tools.md#42-工具清单10-映射与权限分级) 中的全部 13 个**高影响写工具**均注册到 `HumanInTheLoopMiddleware(interrupt_on=..., interrupt_mode="batched")`，仅允许 `["approve", "reject"]`，并叠加版本锁定与数据库防重守卫：

```mermaid
flowchart TB
    Call["主 Agent 发起高影响写工具调用"] --> Pre["前置业务检查<br/>实名 / 必填字段 / 积分余额 / 状态"]
    Pre -->|前置不满足| Explain["工具直接返回业务原因，不触发审批中断"]
    Pre -->|前置通过| HITL["HumanInTheLoopMiddleware 拦截挂起<br/>生成 approval_id + param_digest + 绑定 state_version"]
    HITL --> Emit["下发 ApprovalConfirmPanel (A2UI v0.9)<br/>与 RUN_FINISHED(outcome=interrupt)"]
    Emit --> Resume{"客户端提交 RunAgentInput.resume"}
    Resume -->|reject / 取消| Clear["清空 pending_approval，不调 1.0 写接口"]
    Resume -->|草稿已变更导致 stateVersion 不匹配| Stale["返回 409 APPROVAL_STALE，拒绝旧确认"]
    Resume -->|approve 且版本/摘要匹配| Guard["向 agent_write_executions 写 PENDING<br/>唯一约束 (user_id, thread_id, approval_id)"]
    Guard -->|已存在 SUCCEEDED| Replay["直接返回首次结果摘要，绝不重复调 1.0"]
    Guard -->|首次执行| Exec["直接以锁定工具参数调用 1.0 Business API<br/>（不交由模型二次生成参数）"]
    Exec -->|成功| Done["更新记录为 SUCCEEDED，清空 pending_approval<br/>下发结果卡片"]
    Exec -->|1.0 返回 401 令牌过期| Refresh["保留 pending_approval 与挂起态<br/>通知客户端刷新令牌后重发 resume"]
    Exec -->|1.0 返回业务冲突 409| Fail["标记记录为 FAILED，返回冲突事实供重新决策"]
```

**三项核心安全不变量**：

1. **参数锁定防漂移**：`HumanInTheLoopMiddleware` 禁用 `"edit"`，恢复后 LangGraph 原样执行挂起时的工具调用参数；审批守卫二次比对 `param_digest`，杜绝参数被模型或中间链路篡改。
2. **版本校验防旧卡误触**：草稿或目标状态经表单直调或对话修改后，`state_version` 递增且 `pending_approval` 失效；客户端误提交旧卡片直接返回 `409 APPROVAL_STALE`。
3. **双层防重**：`agent_write_executions` 的 `(user_id, thread_id, approval_id)` 唯一约束拦截并发双击与网络重试；任务发布优先调用 `POST /api/v1/task-drafts/{draftId}/publish`，叠加 1.0 “发布即原子删除草稿”的数据库防重保护。

## 5. 首阶段对话内混合主动交互策略

| 触发时机 | 触发条件 | Agent 主动行为 | 用户可控性 |
| --- | --- | --- | --- |
| **开场待办汇报** | 会话首次进入且 `briefing_done == False`，调用 `get_my_pending_briefing` 发现存在未读通知、待处理申请、待确认交付、今日未签到（`checkedInToday == false`）或即将到期招募任务 | 通过 `show_ui` 展示可折叠的轻量待办摘要卡片，附带快捷操作按钮；无待办时完全静默 | 可直接忽略、折叠或输入任意新诉求 |
| **起草缺项澄清与门槛提醒** | 识别到任务缺少必填字段、用户未实名、或 `ONLINE` 报酬超过实时积分可用余额 | 主动通过 `TaskDraftEditor` 高亮缺失项，或给出实名认证页跳转入口与调整报酬建议 | 用户可按任意顺序修改，或调整为 `FREE`/`OFFLINE` |
| **不可变与风险规则预提示** | 用户试图修改已发任务、取消执行中任务、超时退出履约（超过 5 分钟冷静期）或提交 1～2 星评价 | 主动说明 1.0 规则并给出合法替代方案（如确认取消后自动预填新草稿、提示 `-6` 信用分影响、引导填写差评原因） | 须经用户确认才执行后续动作 |
| **候选人与任务匹配建议** | 发布者查看多名申请者，或用户按模糊条件找任务 | 主动结合实时信用档位、分角色好评率及用户长期偏好生成对比说明与推荐理由，明确标注偏好来源 | 推荐仅作参考，最终选择由用户确认 |

## 6. 部署拓扑扩展、可观测性与分级验证

### 6.1 容器编排、Nginx 网关与 CI 集成（对齐仓库现有规范）

沿用仓库 `deploy/{dev,test,database,prod}` 与 `.github/` 分层规范，首阶段同步建设 **Docker 容器化与 CI 门禁**，**生产部署与 CD（`deploy/prod/`、`.github/workflows/deploy.yml`）待 `agent-service` 主体完成后再接入**：

- **`agent-service/` 镜像构建**：提供多阶段 `agent-service/Dockerfile`（`uv` + Python 3.13，仅安装锁定运行依赖，非 root 用户运行）与 `agent-service/.dockerignore`，风格与 `core-service/Dockerfile`、`frontend/Dockerfile` 对齐。
- **开发环境（`deploy/dev/`）**：在 `deploy/dev/docker-compose.yml` 与 `.env.example` 中补充 `agent-postgres`（`pgvector/pgvector:pg16`，本机调试端口仅绑定 `127.0.0.1:5432`、独立数据卷 `agent_pg_data`）与可选 `langfuse` profile，供本机直接运行 `uv run uvicorn` 联调。
- **容器演示/集成环境（`deploy/test/`）**：在 `deploy/test/docker-compose.yml` 与 `.env.example` 中新增 `agent-service`（容器内监听 `8000`）与 `agent-postgres`（宿主机调试端口绑定 `127.0.0.1:5433`），同步在 `deploy/test/nginx/default.conf` 保留 1.0 的 `/api/v1/`（含 `/api/v1/ws/chat` 与 `/api/v1/notifications/stream`）并新增 `location /api/agent/` 反向代理至 `http://agent-service:8000`（显式配置 `proxy_http_version 1.1`、`proxy_buffering off`、`chunked_transfer_encoding on` 与 `proxy_read_timeout 300s`）。
- **CI 门禁（`.github/filters.yml` + `.github/workflows/ci.yml`）**：
  1. 在 `.github/filters.yml` 新增 `agent_service` 路径过滤器（监听 `agent-service/**`、`docs/openapi.yaml`、CI 配置文件，排除 `**/*.md`）；
  2. 在 `.github/workflows/ci.yml` 新增 `agent-service` job：安装 `uv` 与 Python 3.13，执行 `uv sync --locked`、`uv run ruff check`、`uv run pytest tests/unit` 及临时 `pgvector` 集成测试脚本 `bash agent-service/test-postgres.sh`（对称 `core-service/test-mysql.sh`）；
  3. 同步将 `agent-service/test-postgres.sh` 纳入 `config` job 的 `shellcheck` 检查，并确保 `deploy/dev` 与 `deploy/test` 的 `docker compose --env-file ... config --quiet` 校验持续通过。
- **配置与密钥边界**：`AGENT_DATABASE_URL`、`BUSINESS_API_BASE_URL`、`JWT_SECRET`（与 `core-service` 共享同一密钥）、四槽位模型配置与 `LANGFUSE_*` 全部经外部 `.env` 注入，仓库仅保留 `.env.example` 模板。

### 6.2 可观测性（Langfuse v5）

通过 `langfuse.langchain.CallbackHandler` 接入每次 Run：

- **统一关联键**：通过 `trace_context` / metadata 绑定 `trace_id`（与 1.0 `X-Trace-Id` 对齐）、`session_id`（对应 `thread_id`）与脱敏 `user_id`，实现 Agent Service 与 `core-service` 跨服务链路串联；
- **关键观测维度**：各模型槽位的输入/输出 Token、前缀缓存命中 Token、延迟与错误率；26 个业务工具的调用耗时与 1.0 错误码；`HumanInTheLoopMiddleware` 触发与审批通过/拒绝率；
- **敏感脱敏**：回调过滤层剥离 `Authorization` 令牌及用户隐私文本，避免凭据进入观测系统。

### 6.3 分级验证策略

| 验证层级 | 目录与方式 | 核心覆盖范围 |
| --- | --- | --- |
| **静态检查与单元测试** | `Ruff` + `pytest tests/unit/` | JWT 本地验签与过期拒绝、OpenAPI 客户端规范化与错误转译、工具输出裁剪、草稿 `updatedAt` 冲突合并、A2UI v0.9 白名单校验、审批参数锁定与旧 `stateVersion` 拒绝 |
| **真实双库集成测试** | `pytest tests/integration/`（真实 PostgreSQL+pgvector 与 `core-service` 测试实例） | Checkpointer 中断挂起与刷新令牌后 `RunAgentInput.resume` 恢复、`AsyncPostgresStore` 跨用户隔离与 `pgvector` 精确近邻检索、`PUT /threads/{id}/draft` 与对话双路径实时同步 `task_drafts`、`core-service` `/auth/token/*` 轮换与重放撤销、`agent_write_executions` 并发防重 |
| **核心业务行为评测** | `pytest tests/evals/`（配合 Langfuse 评测记录） | 口语澄清→表单/对话双向修改草稿→审批发布、未实名拦截引导、已发任务取消自动预填重发、历史过时余额不替代实时查询、候选人对比选人、履约验收/冷静期退出提醒、提示注入防越权与隐私不泄露 |
