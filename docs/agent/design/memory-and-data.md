# 记忆、存储与状态边界设计

**版本：** 2.0 · **更新日期：** 2026-12-12

**用途：** 依据 [2.0 总体架构设计](../architecture.md)，定义 Agent Service 的 PostgreSQL + `pgvector` 存储归属、单实例会话并发边界、短期会话与对话流状态结构、1.0 任务草稿引用协作模式以及跨会话长期记忆模型。

## 1. PostgreSQL + `pgvector` 存储边界与会话互斥

Agent Service 独占单个 PostgreSQL 16（启用 `pgvector` 扩展）实例，与 1.0 的 MySQL 和 Redis 严格隔离。表结构分为框架管理表与轻量自有表两类：

| 归属类别 | 管理方式 | 承载内容与职责 |
| --- | --- | --- |
| **LangGraph Checkpointer 表** | `AsyncPostgresSaver` 框架初始化 | 按 `thread_id` 持久化完整对话历史、会话状态快照与中断检查点；不纳入 Alembic 迁移 |
| **LangGraph Store 表** | `AsyncPostgresStore` 框架初始化 | 按 `user_id` 命名空间存储结构化用户画像（JSONB）与开放式长期记忆（含 `pgvector` 向量列）；不纳入 Alembic 迁移 |
| **`agent_threads`（自有表）** | SQLAlchemy + Alembic | 会话目录索引：`thread_id`（PK）、`user_id`（索引）、`title`、`active_draft_id`、`status`（`ACTIVE`/`ARCHIVED`）、`last_message_preview`、`created_at`、`updated_at` |
| **`agent_write_executions`（自有表）** | SQLAlchemy + Alembic | 高影响写操作防重表：`execution_key`（PK）、`user_id`、`thread_id`、`approval_id`（唯一约束）、`action_name`、`param_digest`、`status`（`PENDING`/`SUCCEEDED`/`FAILED`）、`business_entity_id`、`result_summary`、`created_at`、`updated_at` |

**单实例会话互斥（ADR-12）**：首阶段按单实例部署，使用进程内活跃会话集合 `active_threads: set[str]` 实现单事件循环原子互斥，不占用 PostgreSQL 连接维持会话锁：

- 进入独占写/流式请求时检查 `thread_id in active_threads`，已存在直接返回 `409 RUN_ALREADY_ACTIVE`，不存在则加入集合。
- 短请求（`DELETE /threads/{id}`）通过 `try / finally` 释放；流式请求（`POST /threads/{id}/runs/stream`）将释放显式绑定至 SSE 事件生成器的 `finally`（并在建流前异常路径释放），确保锁生命周期与流式传输严格对齐。

## 2. 短期会话状态与生成式 UI 生命周期

`CampusBridgeAgentState` 仅承载会话推进与冷启动恢复所必需的轻量状态，不镜像 1.0 业务实体全量字段：

| State 字段 | 语义与生命周期 |
| --- | --- |
| `messages` | 完整对话与工具消息序列。Checkpointer 永久保留原始历史；发给模型前的摘要或窗口裁剪仅作用于临时请求视图，不删除持久化消息 |
| `active_draft_id` | `int \| None`，当前会话关联的 1.0 任务草稿编号（仅存引用，具体字段以 1.0 `task_drafts` 实时状态为准） |
| `active_task_context` | `ActiveTaskContext \| None`，当前讨论的正式任务或履约轻量引用（`task_id`、可选 `fulfillment_id`、`role_in_task`） |
| `surface_snapshots` / 对话流顺序记录 | 记录各活跃 A2UI v0.9 Surface 的**最新完整快照**及其在对话流中的时序位置（用于 `GET /threads/{threadId}` 还原混排顺序） |
| `pending_approval` | `PendingApproval \| None`，当前等待用户确认的高影响写操作锁定记录（含 `approval_id`、`action_name`、`action_title`、`tool_call_id`、`locked_params`、`param_digest`、可选 `draft_id` / `draft_updated_at`、`summary`、`risk_summary`、`created_at`）；确认、拒绝或失效后清除 |

**禁止入 State 的数据**：`bearer_token`、用户登录邮箱、实名证明材料以及任务私有交付提示 `routeHint` 原文。

### Surface 快照覆盖与退场规则

为防止长会话中 Checkpointer 状态无限膨胀与冷启动恢复出现大量过期卡片：

1. **快照覆盖而非日志堆叠**：同一 `surfaceId` 通过 `update_ui` 更新数据时，在状态中**合并并覆盖保存最新完整快照**，不无限追加历史补丁数组。
2. **明确退场清理**：
   - `ask_user` 提问表单在用户回复恢复后标记完成并退出活跃卡片集合；
   - `ApprovalConfirmPanel` 在用户批准、拒绝或版本失效后立即清除；
   - 临时查询类展示卡片（如历史任务搜索列表、旧候选人对比）保留有限数量的近期活跃项（或被同类新查询替换），避免无限堆积。

## 3. 任务草稿引用协作模式（ADR-08）

1.0 `task_drafts` 是任务草稿的**唯一持久化权威**，2.0 不维护草稿 14 字段双副本，也不对外暴露草稿代理保存端点：

- **表单直接编辑**：用户在 `TaskDraftEditor` 中修改并保存草稿时，客户端**直接调用 1.0 `POST /api/v1/task-drafts` 或 `PUT /api/v1/task-drafts/{draftId}`**；表单界面始终展示 1.0 最新草稿数据。
- **自然语言协作**：用户通过对话要求创建或修改草稿时，Agent 调用 `get_task_draft` / `save_task_draft` 实时读写 1.0 草稿箱，将 `draftId` 记入 `active_draft_id` 与 `agent_threads.active_draft_id`，并通过 A2UI 刷新 `TaskDraftEditor`。
- **传统页回流与冷启动**：从传统草稿页带入 `draftId` 创建会话，或冷启动恢复已有 `active_draft_id` 的会话时，以 1.0 `GET /api/v1/task-drafts/{draftId}` 返回的最新草稿为准，不存在双副本冲突或陈旧缓存问题。
- **发布/删除审批防漂移**：发起 `publish_task` 或 `delete_task_draft` 审批前读取 1.0 草稿，将 `draftId` 与 `draftUpdatedAt` 一并锁定进 `pending_approval`；用户确认恢复执行时核对 1.0 当前 `updatedAt`，若期间已被表单或传统页修改，直接返回 `409 APPROVAL_STALE` 要求按最新草稿重新确认。
- **未实名用户**：1.0 要求校园实名后才可使用草稿箱；未实名用户提出发单需求时，Agent 说明实名门槛并引导跳转原生实名认证页，不在 2.0 维护独立的未持久化草稿表单。

## 4. 跨会话长期记忆模型（LangGraph Store + LangMem）

### 4.1 命名空间隔离与数据结构

所有长期记忆存储于 PostgreSQL `AsyncPostgresStore`，顶层命名空间严格绑定当前认证用户的 `user_id`（取自 `AgentRuntimeContext`，模型不可改写）：

1. **结构化用户画像（精确查询，不向量化）**
   - 命名空间：`("users", "{user_id}", "profile")`，固定键 `"default"`。
   - 承载字段：`preferredCampuses`、`preferredTaskCategories`、`typicalAvailableWindows`、`rewardPreference`、`communicationStyle`、`privacyPreferences`、`updatedAt`。
2. **开放式长期记忆（`pgvector` 精确近邻检索）**
   - 命名空间：`("users", "{user_id}", "memories")`，键为 UUID。
   - 条目字段：`category`（`PREFERENCE | EXPERIENCE | CONSTRAINT`）、`content`（≤ 200 字规范化中文表述）、`source`（`USER_DECLARED | AGENT_INFERRED`）、`confidence`（0.0～1.0，声明类固定 `1.0`）、`createdAt`、`updatedAt`。

### 4.2 严禁写入长期记忆的数据红线

记忆提取前脱敏，入库与画像修改前逐条校验，拒绝三类数据：

1. **1.0 实时业务事实**：积分可用/冻结余额、签到态、信用分与档位、实名状态、具体任务/申请/履约/争议状态、未读通知数。
2. **敏感隐私与受限业务数据**：登录邮箱、真实姓名、学号、实名证明图片、任务 `routeHint`（取件码/宿舍门牌等）、履约凭证、争议举证、私聊原文及他人信息。
3. **一次性临时情境**：仅对单次任务有效的短期安排（如“今晚八点有课”“今天下雨”）。

### 4.3 提取、单轮召回复用与自助管理接口

- **异步提取与冲突覆盖**：每轮成功对话结束后异步触发 LangMem 提取，与同用户已有记忆去重合并；发生冲突时，较新的 `USER_DECLARED` 覆盖旧记录或 `AGENT_INFERRED` 记录；提取失败仅记告警日志，不阻断主对话。
- **单轮召回复用**：每轮用户输入（单次 Run）仅执行一次长期记忆召回（精确读取画像 + `pgvector` 精确近邻检索上限 5 条、默认相似度阈值 `0.65`），结果在当轮后续工具循环的模型调用中直接复用，避免重复计算 Embedding 与查库。
- **用户自助管理接口**（鉴权绑定 `AgentRuntimeContext.user_id`，遵循统一响应信封与 camelCase 字段）：
  - `GET /api/agent/v1/memories`：分页返回本人结构化画像与开放式长期记忆列表（`page`、`size`、`hasMore`）。
  - `PATCH /api/agent/v1/memories/profile`：修正或清空结构化画像字段（仍执行隐私与实时事实拦截）。
  - `DELETE /api/agent/v1/memories/{memoryId}`：删除本人指定单条长期记忆（不存在或非本人返回 `404 RESOURCE_NOT_FOUND`）。
