# 记忆体系、数据存储与草稿实时同步详细设计

**版本：** 1.0 · **更新日期：** 2026-12-09

**用途：** 依据 [2.0 总体架构设计](../architecture.md) 与 [ADR-05 / ADR-08](../architecture.md#10-关键架构决策记录adr)，定义 Agent Service 的 PostgreSQL + pgvector 存储边界、LangGraph 短期 State 结构、交互草稿与 1.0 个人任务草稿箱（`task_drafts`）的全程实时双向同步机制，以及基于 LangGraph Store + LangMem 的跨会话长期记忆模型与检索策略。

## 1. PostgreSQL + pgvector 存储边界与表归属

Agent Service 独占单个 PostgreSQL（启用 `pgvector` 扩展）数据库实例（默认库名 `campusbridge_agent`），与 1.0 的 MySQL 和 Redis 完全隔离。数据库表严格分为**框架管理表**与**Agent 自有轻量业务表**两类：

| 归属类别 | 管理方式 | 核心表 / 职责 | 边界约定 |
| --- | --- | --- | --- |
| **LangGraph Checkpointer 表** | `AsyncPostgresSaver.setup()` 自动初始化与演进 | 存储每个 `thread_id` 的图执行检查点、消息历史、State 快照与 Interrupt 挂起态 | 不纳入 SQLAlchemy ORM 或 Alembic 迁移，完全遵循 LangGraph 版本升级机制 |
| **LangGraph Store 表** | `AsyncPostgresStore.setup()` 自动初始化与演进 | 按命名空间存储 JSONB 记忆文档及 `pgvector` 向量列 | 同上；通过 Store 命名空间强制按 `user_id` 隔离 |
| **`agent_threads`（自有表）** | SQLAlchemy + Alembic | 会话目录索引：`thread_id`（PK）、`user_id`（索引）、`title`、`active_draft_id`、`status`（`ACTIVE`/`ARCHIVED`）、`last_message_preview`、`created_at`、`updated_at` | 解决 Checkpointer 不适合按用户分页列举会话列表与快速校验会话归属的问题 |
| **`agent_write_executions`（自有表）** | SQLAlchemy + Alembic | 高影响写操作防重与执行记录：`execution_key`（PK）、`user_id`、`thread_id`、`approval_id`（唯一约束）、`action_name`、`param_digest`、`status`（`PENDING`/`SUCCEEDED`/`FAILED`）、`business_entity_id`、`result_summary`、`created_at`、`updated_at` | 保证 Interrupt Resume 重试或网络超时重放不重复触发 1.0 新建类写操作（详见 [交互与审批设计](interaction-and-ui.md)） |

**数据所有权红线**：Agent 库不镜像 1.0 的用户、任务、履约、积分或信用表；实时业务事实始终经 1.0 Business API 获取。

## 2. 短期记忆与 LangGraph State 结构

系统严格区分持久化在 Checkpointer 中的完整执行态与单次发给模型的上下文窗口。`CampusBridgeAgentState` 仅承载当前会话推进所必需的结构化状态：

| State 字段 | 类型 / 语义 | 持久化与生命周期 |
| --- | --- | --- |
| `messages` | 对话与工具消息序列（`add_messages` 归约） | Checkpointer 全量持久化；送入模型前经滑动窗口与摘要中间件裁剪 |
| `conversation_summary` | `str \| None`，较早对话的滚动摘要 | 仅当消息超阈值时由 `SummarizationMiddleware` 更新，不删除原始 `messages` |
| `active_draft` | `TaskDraftState \| None`，当前聚焦的任务交互草稿 | 含 `draft_id`、`draft_updated_at`、`persisted`（是否已同步 1.0）、14 个与 `SaveTaskDraftRequest` 对齐的草稿字段、`missing_required_fields`、`state_version`（单调递增整数） |
| `active_task_context` | `ActiveTaskContext \| None`，当前讨论的正式任务或履约引用 | 仅存轻量索引（`task_id`、`fulfillment_id`、`role_in_task`），具体状态与详情按需实时查 1.0 |
| `ui_surfaces` | `dict[str, SurfaceState]`，当前活跃 A2UI 界面索引 | 记录 `surface_id`、`template_type`、`data_model_version`，支撑 `update_ui` 增量更新 |
| `pending_approval` | `PendingApprovalState \| None`，等待用户确认的高影响写操作载荷 | 含 `approval_id`、`action_name`、`locked_params`、`param_digest`、`state_version`、`risk_summary`、`created_at`；确认、拒绝或草稿版本变化后立即失效清除 |
| `briefing_done` | `bool`，本会话是否已完成开场待办主动汇报 | 防止同一会话内重复触发开场待办拉取 |

**禁止入 State 的字段**：`bearer_token`（仅存于每次请求的 `AgentRuntimeContext`）、第三方用户的敏感信息（他人 `routeHint`、登录邮箱、实名原始证明）。发布者本人起草自己任务时填写的 `routeHint` 仅属于本人草稿字段，随本人 `task_drafts` 同步，绝不写入长期记忆。

## 3. 交互草稿与 1.0 `task_drafts` 全程实时双向同步（ADR-08）

1.0 已提供完整的个人任务草稿箱接口（`GET/POST /api/v1/task-drafts`、`GET/PUT/DELETE /api/v1/task-drafts/{draftId}`、`POST /api/v1/task-drafts/{draftId}/publish`），且 `SaveTaskDraftRequest` 与 `CreateTaskRequest` 共享完全相同的 14 个业务字段（草稿接口全部可空，发布接口校验 9 个必填项及条件项）。

### 3.1 同步流转与冲突防覆盖机制

```mermaid
sequenceDiagram
    participant User as 用户（自然语言 / 生成式表单）
    participant Agent as Agent Service（LangGraph State）
    participant Biz as Business Service（1.0 /task-drafts）

    alt 首次起草任务（已实名）
        User->>Agent: 描述需求或点击新建草稿
        Agent->>Biz: POST /api/v1/task-drafts（写入已提取字段）
        Biz-->>Agent: 返回 TaskDraftView（draftId, updatedAt）
        Agent->>Agent: 更新 active_draft（persisted=true, state_version+1）
    else 后续任意字段修改（对话修改或表单提交）
        User->>Agent: 修改报酬 / 截止时间 / 地点等
        Agent->>Biz: GET /api/v1/task-drafts/{draftId}（核对远端版本）
        alt 远端 updatedAt 与本地一致
            Agent->>Biz: PUT /api/v1/task-drafts/{draftId}（提交合并后全量字段）
            Biz-->>Agent: 返回最新 TaskDraftView（新 updatedAt）
            Agent->>Agent: 更新 active_draft、递增 state_version、作废旧审批
        else 远端 updatedAt 更新（用户在传统草稿页刚改过）
            Agent->>Agent: 以远端最新字段为基线合并本次改动（同字段冲突则提示用户确认）
            Agent->>Biz: PUT /api/v1/task-drafts/{draftId}
            Biz-->>Agent: 返回最新 TaskDraftView
        else 远端返回 404（草稿已在传统页发布或删除）
            Agent->>Agent: 清空 active_draft.draft_id，提示用户原草稿已结束
        end
    else 确认发布
        User->>Agent: 审批确认发布（携带 approval_id 与 state_version）
        Agent->>Biz: POST /api/v1/task-drafts/{draftId}/publish（锁定参数）
        Biz-->>Agent: 返回 TaskView（并原子删除该草稿）
        Agent->>Agent: 清空 active_draft，记录新 task_id 至 active_task_context
    end
```

### 3.2 关键边界场景处理

1. **未实名用户的起草保护**：1.0 要求已通过校园实名认证才可访问 `/api/v1/task-drafts`。当 `AgentRuntimeContext.verified == False` 时，Agent 不调用 1.0 草稿接口，直接告知实名门槛并提供认证引导；若用户希望先梳理需求，仅在 `active_draft` 中保存未持久化预览（`persisted = False`、`draft_id = None`），待用户通过实名并刷新令牌后再一键同步创建 1.0 草稿。
2. **传统草稿箱回流至 Agent**：用户在传统草稿页已存有草稿时，既可通过对话说“继续改我刚才的取快递草稿”（Agent 调用 `list_my_task_drafts` 定位），也可由客户端携带 `draft_id` 打开会话；Agent 读取 `GET /api/v1/task-drafts/{draftId}` 回填 `active_draft` 并立即渲染对应生成式表单。
3. **取消已发任务后重发**：1.0 正式任务发布后不可原地修改。用户确认取消 `PENDING_REVIEW` 或 `OPEN` 任务后，Agent 在同一流程中基于原任务字段自动调用 `POST /api/v1/task-drafts` 创建新草稿并应用用户希望调整的字段，再进入生成式表单与确认发布闭环。
4. **草稿变更自动使旧审批失效**：无论通过自然语言还是生成式表单修改了 `active_draft` 中任何字段，`state_version` 均单调递增并立即清空 `pending_approval`，确保已展示但未点击的旧确认面板无法按旧参数执行。

## 4. 跨会话长期记忆模型（LangGraph Store + LangMem）

### 4.1 命名空间隔离与数据结构

所有长期记忆均存于 PostgreSQL 的 LangGraph Store，顶层命名空间严格绑定当前认证用户的 `user_id`（取自 `AgentRuntimeContext`，模型不可指定或改写），杜绝跨用户读取或污染：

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

2. **开放式长期记忆（结构化过滤 + `pgvector` 语义检索）**
   - 命名空间：`("users", "{user_id}", "memories")`，键为 UUID。
   - 文档字段：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `category` | `PREFERENCE \| EXPERIENCE \| CONSTRAINT` | 长期偏好、非敏感互助经历摘要、或用户自定长期约束（如“不接 22 点后上门任务”） |
| `content` | `str`（≤ 200 字） | 规范化、可独立理解的单条中文事实表述（用于生成 Embedding） |
| `source` | `USER_DECLARED \| AGENT_INFERRED` | 区分用户明确声明与 Agent 归纳推测，便于提示与优先级覆盖 |
| `confidence` | `float`（0.0～1.0） | 声明类固定 `1.0`，推测类按提取置信度记录 |
| `created_at` / `updated_at` | `ISO-8601 datetime` | 创建与最近更新时间戳 |

### 4.2 严禁写入长期记忆的禁区

记忆提取 Prompt 与后置校验器双重拦截以下三类数据，绝不写入 Store：

1. **1.0 实时业务事实**：积分可用/冻结余额、信用分与信用档位、校园实名认证状态、具体任务/申请/履约/争议状态、未读通知数。
2. **敏感隐私与受限业务数据**：登录邮箱 `email`、真实姓名、学号、实名证明图片、任务 `routeHint`（取件码/宿舍门牌等交付提示）、履约凭证与争议举证内容、私聊原文及他人信息。
3. **一次性临时情境**：如“今天下雨不想出门”“明天上午有高数课”等仅对当前单次任务有效的情境，仅保留在当前 Thread 短期记忆中。

### 4.3 提取、更新、召回与用户自助管理

- **异步提取与冲突合并**：每轮对话响应完成后，在后台异步任务中通过 LangMem Memory Manager（使用 `memory_extraction` 轻量模型槽位）评估本轮是否出现值得长期保留的用户偏好、经历或约束；与同用户已有记忆比对后输出 `CREATE` / `UPDATE` / `DELETE` / `NOOP` 操作，避免无差别把每条聊天写入记忆。发生冲突时，较新的 `USER_DECLARED` 记忆无条件覆盖旧记忆或 `AGENT_INFERRED` 记忆。提取失败仅记录告警日志，不阻塞主对话。
- **首阶段检索与召回策略**：
  1. 结构化画像通过精确键读取（`store.aget`），单次请求成本极低；
  2. 开放式记忆以本轮用户表达为查询，在当前 `user_id` 命名空间内执行 `pgvector` **精确近邻相似度检索**（`limit = 5`，相似度阈值默认 `0.65`），首阶段不建 HNSW/IVFFlat 索引，不引入中文全文检索分词与 Reranking；
  3. 召回结果标注来源（声明 / 推测）后注入当轮动态上下文块，若与用户本轮原话冲突则以本轮原话为准，且推测类偏好不得替代高影响写操作的显式确认。
- **用户可查看与管理能力**：Agent Service 提供面向本人的轻量管理接口（鉴权严格绑定 `AgentRuntimeContext.user_id`）：
  - `GET /api/agent/v1/memories`：返回本人结构化画像与开放式长期记忆列表；
  - `PATCH /api/agent/v1/memories/profile`：允许用户直接修正或清空结构化画像字段；
  - `DELETE /api/agent/v1/memories/{memory_id}`：允许用户删除任意单条长期记忆。
