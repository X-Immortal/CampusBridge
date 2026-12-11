# 记忆体系、数据存储与草稿实时同步详细设计

**版本：** 1.1 · **更新日期：** 2026-12-11

**用途：** 依据 [2.0 总体架构设计](../architecture.md) 与 [ADR-05 / ADR-08](../architecture.md#10-关键架构决策记录adr)，定义 Agent Service（`agent-service/`）的 PostgreSQL + pgvector 存储边界、LangGraph 短期 State 结构、交互草稿与 1.0 个人任务草稿箱（`task_drafts`）的全程实时双向同步服务（`DraftSyncService`），以及基于 LangGraph Store + LangMem 的跨会话长期记忆模型与检索策略。

## 1. PostgreSQL + pgvector 存储边界与表归属

Agent Service 独占单个 PostgreSQL 16（启用 `pgvector` 扩展）数据库实例（默认库名 `campusbridge_agent`），与 1.0 的 MySQL 和 Redis 完全隔离。异步连接统一通过 `psycopg[binary,pool]`（v3）提供。数据库表严格分为**框架管理表**与**Agent 自有轻量业务表**两类：

| 归属类别 | 管理方式与已验证初始化入口 | 核心表 / 职责 | 边界约定 |
| --- | --- | --- | --- |
| **LangGraph Checkpointer 表** | `AsyncPostgresSaver.from_conn_string(dsn)` + 启动时 `await checkpointer.setup()` | 存储每个 `thread_id` 的图执行检查点、消息历史、State 快照与 Interrupt 挂起态 | 不纳入 SQLAlchemy ORM 或 Alembic 迁移，完全遵循 `langgraph-checkpoint-postgres` 演进机制 |
| **LangGraph Store 表** | `AsyncPostgresStore.from_conn_string(dsn, index={"dims": D, "embed": embeddings})` + 启动时 `await store.setup()` | 按命名空间存储 JSONB 记忆文档及 `pgvector` 向量列 | 同上；通过 Store 命名空间强制按 `user_id` 隔离 |
| **`agent_threads`（自有表）** | SQLAlchemy + Alembic | 会话目录索引：`thread_id`（PK）、`user_id`（索引）、`title`、`active_draft_id`、`status`（`ACTIVE`/`ARCHIVED`）、`last_message_preview`、`created_at`、`updated_at` | 解决 Checkpointer 不适合按用户分页列举会话列表与快速校验会话归属的问题 |
| **`agent_write_executions`（自有表）** | SQLAlchemy + Alembic | 高影响写操作防重与执行记录：`execution_key`（PK）、`user_id`、`thread_id`、`approval_id`（唯一约束）、`action_name`、`param_digest`、`status`（`PENDING`/`SUCCEEDED`/`FAILED`）、`business_entity_id`、`result_summary`、`created_at`、`updated_at` | 保证 Interrupt Resume 重试或网络超时重放不重复触发 1.0 新建类写操作（详见 [交互与审批设计](interaction-and-ui.md)） |

**数据所有权红线**：Agent 库不镜像 1.0 的用户、任务、履约、积分或信用表；实时业务事实始终经 1.0 Business API 获取。

## 2. 短期记忆与 LangGraph State 结构

系统严格区分持久化在 Checkpointer 中的完整执行态与单次发给模型的上下文窗口。`CampusBridgeAgentState` 继承 LangChain `AgentState`，注册为 `create_agent(..., state_schema=CampusBridgeAgentState)`，仅承载当前会话推进所必需的结构化状态：

| State 字段 | 类型 / 语义 | 持久化与生命周期 |
| --- | --- | --- |
| `messages` | 对话与工具消息序列（继承 `AgentState` 默认归约） | Checkpointer 全量持久化；送入模型前经 `SummarizationMiddleware` 与 `ContextEditingMiddleware` 裁剪 |
| `active_draft` | `TaskDraftState \| None`，当前聚焦的任务交互草稿 | 含 `draft_id`、`draft_updated_at`、`persisted`（是否已同步 1.0）、14 个与 `SaveTaskDraftRequest` 对齐的草稿字段、`missing_required_fields`、`state_version`（单调递增整数） |
| `active_task_context` | `ActiveTaskContext \| None`，当前讨论的正式任务或履约引用 | 仅存轻量索引（`task_id`、`fulfillment_id`、`role_in_task`），具体状态与详情按需实时查 1.0 |
| `ui_surfaces` | `dict[str, SurfaceState]`，当前活跃 A2UI v0.9 Surface 索引 | 记录 `surface_id`、`catalog_id`、`root_id`、`data_model_version`，支撑 `updateDataModel` 增量更新 |
| `pending_approval` | `PendingApprovalState \| None`，等待用户确认的高影响写操作锁定记录 | 含 `approval_id`（与 LangGraph `Interrupt.id` 关联）、`action_name`、`locked_params`、`param_digest`、`state_version`、`risk_summary`、`created_at`；确认、拒绝或草稿版本变化后立即失效清除 |
| `briefing_done` | `bool`，本会话是否已完成开场待办主动汇报 | 防止同一会话内重复触发开场待办拉取 |

**禁止入 State 的字段**：`bearer_token`（仅存于每次请求的 `AgentRuntimeContext`）、第三方用户的敏感信息（他人 `routeHint`、登录邮箱、实名原始证明）。发布者本人起草自己任务时填写的 `routeHint` 仅属于本人草稿字段，随本人 `task_drafts` 同步，绝不写入长期记忆。

## 3. 交互草稿与 1.0 `task_drafts` 全程实时双向同步（ADR-08）

1.0 已提供完整的个人任务草稿箱接口（`GET/POST /api/v1/task-drafts`、`GET/PUT/DELETE /api/v1/task-drafts/{draftId}`、`POST /api/v1/task-drafts/{draftId}/publish`），且 `SaveTaskDraftRequest` 与 `CreateTaskRequest` 共享完全相同的 14 个业务字段（草稿接口全部可空，发布接口校验 9 个必填项及条件项）。

### 3.1 统一同步服务（`DraftSyncService`）与双入口收敛

自然语言修改（Agent 调用 `sync_task_draft` 工具）与生成式表单保存（客户端直接调用确定性接口 `PUT /api/agent/v1/threads/{threadId}/draft`，**不经 LLM 推理**）必须共用同一个 **`DraftSyncService`**，确保两条入口产生完全一致的状态版本与 1.0 草稿结果：

```mermaid
sequenceDiagram
    participant Form as 生成式表单（确定性直调）
    participant NL as 对话通道（sync_task_draft 工具）
    participant Sync as DraftSyncService
    participant State as LangGraph Checkpointer State
    participant Biz as core-service（1.0 /task-drafts）

    alt 表单点击保存（0 次 LLM 调用）
        Form->>Sync: PUT /api/agent/v1/threads/{id}/draft（fields, client_state_version）
    else 自然语言修改草稿
        NL->>Sync: sync_task_draft(fields)
    end

    alt 首次起草（已实名且无 draft_id）
        Sync->>Biz: POST /api/v1/task-drafts（写入已提取字段）
        Biz-->>Sync: TaskDraftView（draftId, updatedAt）
    else 已有 draft_id 的后续修改
        Sync->>Biz: GET /api/v1/task-drafts/{draftId}（核对远端 updatedAt）
        alt 远端 updatedAt 与本地一致
            Sync->>Biz: PUT /api/v1/task-drafts/{draftId}（合并后全量 14 字段）
            Biz-->>Sync: 最新 TaskDraftView（新 updatedAt）
        else 远端 updatedAt 更新（用户在传统草稿页刚改过）
            Sync->>Sync: 以远端最新字段为基线合并本次非冲突改动；同字段冲突则返回冲突详情由用户确认
            Sync->>Biz: PUT /api/v1/task-drafts/{draftId}
            Biz-->>Sync: 最新 TaskDraftView
        else 远端返回 404（草稿已在传统页发布或删除）
            Sync->>State: 清空 active_draft.draft_id，返回 DRAFT_NOT_FOUND 提示
        end
    end

    Sync->>State: 更新 active_draft、state_version + 1、清空旧 pending_approval
    Sync->>Sync: 更新 agent_threads.active_draft_id
    Sync-->>Form: 返回最新 TaskDraftState 与 A2UI updateDataModel 补丁
```

### 3.2 关键边界场景处理

1. **未实名用户的起草保护**：1.0 要求已通过校园实名认证才可访问 `/api/v1/task-drafts`。当 `AgentRuntimeContext.verified == False` 时，`DraftSyncService` 不调用 1.0 草稿接口，直接返回实名门槛提示；若用户希望先梳理需求，仅在 `active_draft` 中保存未持久化预览（`persisted = False`、`draft_id = None`），待用户通过实名并刷新令牌后再一键同步创建 1.0 草稿。
2. **传统草稿箱回流至 Agent**：用户在传统草稿页已存有草稿时，既可通过对话说“继续改我刚才的取快递草稿”（Agent 调用 `list_my_task_drafts` 定位），也可在 `POST /api/agent/v1/threads` 创建会话时直接传入 `draft_id`；服务端调用 `GET /api/v1/task-drafts/{draftId}` 回填 `active_draft` 并立即下发 `TaskDraftEditor` 的 A2UI Surface。
3. **取消已发任务后重发**：1.0 正式任务发布后不可原地修改。用户经审批取消 `PENDING_REVIEW` 或 `OPEN` 任务后，若设置了 `prefill_new_draft=True`，Agent 立即调用 `DraftSyncService` 基于原任务字段创建新 1.0 草稿并应用用户拟调整的字段，再进入生成式表单与确认发布闭环。
4. **草稿变更自动使旧审批失效**：无论通过确定性表单接口还是自然语言修改 `active_draft` 中任何字段，`state_version` 均单调递增并立即清空 `pending_approval`（表单直调路径通过 `graph.aupdate_state` 同步更新 Checkpointer State），确保旧确认面板无法按旧参数执行。

## 4. 跨会话长期记忆模型（LangGraph Store + LangMem）

### 4.1 命名空间隔离与数据结构

所有长期记忆均存于 PostgreSQL 的 `AsyncPostgresStore`，顶层命名空间严格绑定当前认证用户的 `user_id`（取自 `AgentRuntimeContext`，模型不可指定或改写），杜绝跨用户读取或污染：

1. **结构化用户画像（精确查询，不向量化）**
   - 命名空间：`("users", "{user_id}", "profile")`，固定键 `"default"`。
   - JSONB 结构：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `preferred_campuses` | `list[str]` | 用户常活动或偏好的校区 |
| `preferred_task_categories` | `list[ERRAND\|AGENCY\|TUTORING]` | 偏好发布或承接的任务品类 |
| `typical_available_windows` | `list[str]` | 习惯空闲时段（如“工作日晚间 19:00–22:00”） |
| `reward_preference` | `str \| None` | 常用报酬习惯（如“小件代取习惯 5～15 元线上结算”） |
| `communication_style` | `str \| None` | 对话交互风格偏好（如“回复简洁直接”） |
| `privacy_preferences` | `dict` | 隐私习惯（如 `avoid_precise_dorm_in_public_text: bool`） |
| `updated_at` | `ISO-8601 datetime` | 最近更新时间 |

2. **开放式长期记忆（结构化过滤 + `pgvector` 精确近邻检索）**
   - 命名空间：`("users", "{user_id}", "memories")`，键为 UUID。
   - Pydantic Schema（作为 `langmem.create_memory_store_manager(model=memory_model, schemas=[LongTermMemoryEntry], namespace=("users", "{user_id}", "memories"), store=store)` 的结构化模式）：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `category` | `PREFERENCE \| EXPERIENCE \| CONSTRAINT` | 长期偏好、非敏感互助经历摘要、或用户自定长期约束（如“不接 22 点后上门任务”） |
| `content` | `str`（≤ 200 字） | 规范化、可独立理解的单条中文事实表述（用于生成 Embedding） |
| `source` | `USER_DECLARED \| AGENT_INFERRED` | 区分用户明确声明与 Agent 归纳推测，便于提示与优先级覆盖 |
| `confidence` | `float`（0.0～1.0） | 声明类固定 `1.0`，推测类按提取置信度记录 |
| `created_at` / `updated_at` | `ISO-8601 datetime` | 创建与最近更新时间戳 |

### 4.2 严禁写入长期记忆的禁区

记忆提取指令约束候选内容。入库前逐条检查 LangMem 候选，画像 PATCH 逐字段检查用户文本，拒绝以下三类数据。

1. **1.0 实时业务事实**：积分可用/冻结余额、当日签到态、信用分与信用档位、校园实名认证状态、具体任务/申请/履约/争议状态、未读通知数。
2. **敏感隐私与受限业务数据**：登录邮箱 `email`、真实姓名、学号、实名证明图片、任务 `routeHint`（取件码/宿舍门牌等交付提示）、履约凭证与争议举证内容、私聊原文及他人信息。
3. **一次性临时情境**：如“今天下雨不想出门”“明天上午有高数课”等仅对当前单次任务有效的情境，仅保留在当前 Thread 短期记忆中。

### 4.3 提取、更新、召回与用户自助管理

- **异步提取与冲突合并**：每轮对话流结束后，通过后台异步任务调用 `langmem` 的 `MemoryStoreManager`（使用 `memory_extraction` 轻量模型槽位），评估本轮是否出现值得长期保留的用户偏好、经历或约束；与同用户已有记忆比对后执行插入/更新/删除，避免把普通闲聊写入长期记忆。发生冲突时，较新的 `USER_DECLARED` 记忆无条件覆盖旧记忆或 `AGENT_INFERRED` 记忆。提取失败仅记告警日志，不影响主对话返回。
- **首阶段检索与召回策略**：
  1. 结构化画像通过精确键读取（`await store.aget(("users", str(user_id), "profile"), "default")`）；
  2. 开放式记忆以脱敏后的本轮用户表达为查询，在当前 `user_id` 命名空间内执行 `await store.asearch(("users", str(user_id), "memories"), query=query, limit=5)`，采用 `pgvector` **精确近邻相似度检索**（相似度阈值默认 `0.65`），首阶段不建 HNSW/IVFFlat 索引，不引入中文全文检索分词与 Reranking；
  3. 召回结果标注来源（声明 / 推测）后注入当轮动态上下文块，若与用户本轮原话冲突则以本轮原话为准，且推测类偏好不得替代高影响写操作的显式确认。
- **用户自助管理接口**（鉴权严格绑定 `AgentRuntimeContext.user_id`，响应遵循统一外层信封）：
  - `GET /api/agent/v1/memories`：返回本人结构化画像与开放式长期记忆列表。画像使用 `preferredCampuses`、`updatedAt` 等 camelCase 字段，记忆条目使用 `memoryId`、`createdAt` 和 `updatedAt`。
  - `PATCH /api/agent/v1/memories/profile`：直接修正或清空结构化画像字段；
  - `DELETE /api/agent/v1/memories/{memoryId}`：删除指定单条长期记忆（不存在或非本人返回 `404 RESOURCE_NOT_FOUND`）。
