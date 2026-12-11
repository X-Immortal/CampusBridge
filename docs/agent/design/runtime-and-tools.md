# Agent 运行时、认证衔接与业务工具设计

**版本：** 2.0 · **更新日期：** 2026-12-12

**用途：** 依据 [2.0 总体架构设计](../architecture.md) 与 [1.0 OpenAPI 契约](../../openapi.yaml)，定义 Python Agent Service（`agent-service/`）的模块边界、1.0 原生令牌认证契约、OpenAPI Client 封装边界、精选业务工具目录、Skills 渐进加载与模型/上下文运行策略。

## 1. 模块组织与严格单向依赖

`agent-service/` 采用 `uv` 管理依赖（Python 3.12～3.13），源码位于 `src/campusbridge_agent/`，按分层保持严格单向依赖：

| 模块 | 职责 | 依赖约束 |
| --- | --- | --- |
| `schemas.py` / `auth/` / `errors.py` / `config/` | 公共基础层：共享 Pydantic 基类（`ApiModel`、`ApiInput`）、公共类型（如 `PositiveId`）、JWT 本地验签与 `AgentRuntimeContext`、统一错误码与配置 | 不依赖任何业务模块或 `api/` |
| `clients/` | OpenAPI 自动生成的异步 Business Client（`generated/`，禁止手改）与薄封装 `business_api.py` | 仅依赖公共基础层 |
| `models/` | 按功能槽位构造 LangChain ChatModel / Embeddings | 仅依赖公共基础层 |
| `memory/` | PostgreSQL 连接池、Checkpointer/Store、会话索引（`agent_threads`）、防重记录（`agent_write_executions`）与长期记忆服务 | 不依赖 `api/` 或 `tools/` |
| `tools/`、`skills/` | 按业务域拆分的精选 LangChain Tools 与 Git 管理的领域技能（`skills/*/SKILL.md`） | 依赖 `clients/`、`memory/` 与公共基础层，不反向依赖 `api/` |
| `ui/` | A2UI v0.9 组件目录白名单校验、UI 原语工具与 AG-UI 1.0 事件流适配 | 依赖 `harness/` 与公共基础层，不反向依赖 `api/` |
| `harness/` | `create_agent()` 装配、State 定义、上下文与审批中间件 | 依赖下层能力与公共基础层，不反向依赖 `api/` |
| `api/` | FastAPI 路由、进程内会话互斥（`active_threads`）、统一响应信封与 AG-UI SSE 流输出 | 最顶层入口，仅向下编排，不直接导入 `tools/` 内部实现细节 |

## 2. 跨服务认证与 1.0 原生令牌契约（已冻结）

### 2.1 1.0 原生客户端令牌接口（`core-service/`）

1.0 Web 端继续沿用 `CB-REFRESH` Cookie + CSRF 双提交链路；原生客户端（HarmonyOS 及后续 Android）对接 1.0 提供的平行令牌端点，复用同一套账号校验、双维登录限流、Redis 7 天刷新会话、原子轮换、重放撤销与 `SessionRevoked` 事件：

| 端点 | 请求 JSON | 成功响应 `ApiResponse<T>` | 安全与幂等语义 |
| --- | --- | --- | --- |
| `POST /api/v1/auth/token/login` | `email`、`password`、可选 `refreshToken`（同设备重登撤销旧会话） | `{ "accessToken", "expiresIn": 900, "refreshToken", "refreshExpiresIn" }` | `Cache-Control: no-store`；不写 Cookie；不影响其他设备会话 |
| `POST /api/v1/auth/token/refresh` | `refreshToken` | 同上 | 按账号最新 `role`/`verified` 签发新 JWT 并原子轮换 `refreshToken`；旧凭据重放返回 `401 AUTHENTICATION_REQUIRED` 并撤销整条会话 |
| `POST /api/v1/auth/token/logout` | 可选 `refreshToken` | `200`（幂等） | `Cache-Control: no-store`；有效时撤销会话并断开关联 SSE/WebSocket |

客户端须将 `refreshToken` 持久化于受保护凭据存储（鸿蒙 **Asset Store Kit**），`accessToken` 仅驻留内存，并以全局单飞刷新锁收敛并发 `401` 刷新请求。

### 2.2 Agent Service 本地验签与运行时上下文

客户端向 `/api/agent/v1/**` 发起请求均携带 `Authorization: Bearer <accessToken>` 与可选 `X-Trace-Id`：

- **本地验签**：共享 1.0 `JWT_SECRET` 以 `HS256` 校验签名与 `exp`，解析 `sub`（`user_id`）、`sid`、`role`、`verified`；缺失、非法或过期返回 `401 AUTHENTICATION_REQUIRED`。
- **不可变运行时上下文（`AgentRuntimeContext`）**：通过运行时配置注入工具与中间件，模型无法直接填写或篡改。`bearer_token` 仅在 `clients/business_api.py` 调用 1.0 时透传，**严禁写入 Checkpointer、Store、日志、Langfuse Trace 或模型 Prompt**。

## 3. OpenAPI Business Client 与错误边界

- **契约生成**：基于 [docs/openapi.yaml](../../openapi.yaml)（OpenAPI 3.1.0，127 个路径，统一前缀 `/api/v1`）通过 `openapi-python-client` 自动生成至 `clients/generated/`。1.0 契约更新后重新运行生成脚本同步，不手工修改生成产物。
- **薄封装职责（`clients/business_api.py`）**：维护复用异步连接池与超时控制；自动注入当前 `Authorization: Bearer` 与 `X-Trace-Id`；统一解包 1.0 `ApiResponse` 外层并将非 2xx 转换为结构化 `BusinessApiError`。
- **纯文字边界**：2.0 仅处理纯文字业务交互，不经 Agent Service 中转 `multipart/form-data` 图片上传；带图完成凭证、争议举证、带图发帖与实名材料上传由客户端跳转原生页面直传 1.0。
- **错误转译**：
  - `401 AUTHENTICATION_REQUIRED`：中断当前执行，通知客户端刷新令牌后重试或恢复；
  - `400 / 403 / 404 / 409`：直接将 1.0 返回的错误码、消息与字段错误明细以结构化结果返回模型，由模型向用户解释或修正，不隐藏也不重复实现 1.0 裁决逻辑。

## 4. 精选业务工具目录与职责精简

### 4.1 边界原则

- **不暴露为普通用户 Agent 工具的 1.0 接口**：管理端接口（`/admin/**`）、认证与账号安全接口（`/auth/**`、`/account/**`）、实名材料上传、私聊建连发消息、拉黑举报与二进制图片下载流。
- **1.0 为唯一业务规则裁决点**：Agent 工具层不做重复的 1.0 字段约束校验、状态机前置拦截或冷静期/扣分公式计算；高影响写操作在挂起审批时仅展示“操作动作 + 锁定参数 + 通用风险说明”，用户确认后直接调 1.0 执行，若被 1.0 拒绝则将 1.0 原话直接反馈用户。
- **避免跨服务 N+1 扇出**：列表类查询直接使用 1.0 列表接口返回的摘要数据（如 `list_my_fulfillments` 不逐条重查履约详情），仅在用户聚焦具体单据时按需查单条详情；待办查询优先直查 1.0 未读站内通知，不遍历招募任务逐个扫描申请列表。

### 4.2 精选工具与权限分级

操作分级：**只读**（直接执行）、**低风险写**（幂等或本人草稿编辑，不挂起审批）、**高影响写**（进入审批中断，锁定参数并受 `agent_write_executions` 防重保护）。下表 1.0 路径均省略 `/api/v1` 前缀：

| 业务域 | 工具名 | 级别 | 映射 1.0 端点 | 核心用途与约束 |
| --- | --- | --- | --- | --- |
| **账户与待办** | `get_my_account_overview` | 只读 | `GET /users/me/profile` + `/points` + `/verifications` | 读取本人资料、实名状态、信用与积分签到概览（不含邮箱与原始实名材料） |
| | `get_user_public_profile` | 只读 | `GET /users/{id}/profile` + `/review-summary` + `/reviews` | 读取目标用户公开画像、关注关系与最近评价 |
| | `list_unread_notifications` | 只读 | `GET /notifications/unread-count` + `GET /notifications?unreadOnly=true` | 用户主动询问待办时查询未读站内通知及关联任务/履约事件 |
| | `daily_check_in` | 低风险写 | `POST /points/check-ins` | 对话中主动要求签到时调用（客户端页面/按钮签到直调 1.0） |
| **任务发现** | `search_open_tasks` | 只读 | `GET /tasks` | 按条件筛选公开招募中任务，返回裁剪后的卡片摘要 |
| | `get_task_detail` | 只读 | `GET /tasks/{taskId}` | 查询任务详情与双方公开画像；不向对话输出 `routeHint` 原文，仅标记 `routeHintAvailable` |
| | `list_my_tasks` | 只读 | `GET /users/me/tasks` | 查询本人发布或承接的任务列表 |
| **草稿与发布** | `list_my_task_drafts` | 只读 | `GET /task-drafts` | 列出本人 1.0 草稿箱摘要 |
| | `get_task_draft` | 只读 | `GET /task-drafts/{draftId}` | 实时读取 1.0 指定草稿最新字段与 `updatedAt` |
| | `save_task_draft` | 低风险写 | `POST /task-drafts` / `PUT /task-drafts/{draftId}` | 读写 1.0 草稿箱并将 `active_draft_id` 绑定到当前会话 |
| | `delete_task_draft` | 高影响写 | `DELETE /task-drafts/{draftId}` | 审批后删除本人指定草稿（锁定 `draftId` 与 `draftUpdatedAt`） |
| | `publish_task` | 高影响写 | `POST /task-drafts/{draftId}/publish` 或 `POST /tasks` | 审批后发布正式任务（优先经草稿一步发布，锁定 `draftId + draftUpdatedAt`） |
| | `cancel_task` | 高影响写 | `POST /tasks/{taskId}/cancel` | 审批后取消待审/招募中任务，可选基于原任务字段在 1.0 草稿箱新建预填草稿 |
| **招募与选人** | `accept_task_directly` | 高影响写 | `POST /tasks/{taskId}/accept` | 审批后直接抢单 |
| | `submit_task_application` | 高影响写 | `POST /tasks/{taskId}/applications` | 审批后提交接单申请留言 |
| | `withdraw_task_application` | 高影响写 | `DELETE /task-applications/{applicationId}` | 审批后撤回待处理申请 |
| | `list_task_applications` | 只读 | `GET /tasks/{taskId}/applications` + 候选人公开画像 | 为发布者聚合候选人留言与信用/好评率摘要 |
| | `select_task_applicant` | 高影响写 | `POST /tasks/{taskId}/applications/{applicationId}/accept` | 审批后选定申请者并进入履约 |
| **履约与评价** | `list_my_fulfillments` | 只读 | `GET /users/me/fulfillments` / `GET /tasks/{taskId}/fulfillments` | 直接返回 1.0 列表摘要，不逐条重查详情 |
| | `get_fulfillment_detail` | 只读 | `GET /fulfillments/{fulfillmentId}` | 查询单次履约状态、凭证与争议摘要；不输出 `routeHint` 原文，仅标记 `routeHintAvailable` 引导跳转原生详情页 |
| | `submit_completion_proof` | 高影响写 | `POST /tasks/{taskId}/completion` | 审批后提交纯文字完成说明（带图跳转原生页） |
| | `handle_completion_proof` | 高影响写 | `POST /tasks/{taskId}/completion/confirm` 或 `/reject` | 审批后确认完成结算或带原因驳回凭证 |
| | `withdraw_from_fulfillment` | 高影响写 | `POST /tasks/{taskId}/provider-withdrawal` | 审批后接单者退出履约（审批卡给出通用 5 分钟冷静期与 `-6` 信用分说明，最终由 1.0 判定） |
| | `manage_task_dispute` | 高影响写 | `POST /tasks/{taskId}/disputes` 或 `POST /disputes/{id}/evidence` | 审批后发起争议或补充纯文字举证（带图跳转原生页） |
| | `submit_fulfillment_review` | 高影响写 | `POST /tasks/{taskId}/reviews` | 审批后提交不可修改的履约互评 |
| **社区辅助** | `search_community_posts` | 只读 | `GET /posts` / `GET /posts/{id}` / `GET /posts/{id}/replies` | 搜索帖子、查看详情/置顶回复与楼中楼 |
| | `publish_community_post` | 高影响写 | `POST /posts` 或 `POST /posts/{id}/replies` | 审批后发布纯文字帖子或回复（带图跳转原生页） |

除上述业务工具外，主 Agent 另挂载只读技能加载工具 `load_skill` 与 3 个 UI 原语工具（`show_ui`、`update_ui`、`ask_user`）。首阶段工具全量暴露以保持 Prompt Cache 前缀稳定。

## 5. Skills 渐进式披露

领域规则与对话引导知识以 Markdown 存放于 `agent-service/skills/`（按业务域划分为 `task-publishing`、`task-discovery-and-matching`、`fulfillment-and-dispute`、`community-and-campus-guide`），随包分发并纳入 Git 管理：

- **静态轻量索引**：服务启动时读取各 Skill 的 YAML Frontmatter（`name`、`description`），生成固定排序的简短索引写入静态 System Prompt，会话期间保持不变。
- **按需加载**：模型按意图调用 `load_skill(skill_name, reference_file=None)` 读取对应 `SKILL.md` 或 `references/*.md` 作为工具结果进入当轮上下文，不动态改写 System Prompt，避免破坏前缀缓存。

## 6. 模型配置与上下文工程策略

### 6.1 按功能槽位的模型配置

通过环境配置声明四个独立模型槽位，由 LangChain Model Integrations 统一适配（支持原生与 OpenAI-compatible 供应商）：

| 槽位 | 职责 | 容错要求 |
| --- | --- | --- |
| `main_agent` | 主推理、工具调用、流式回复与 A2UI 构造 | 强工具调用模型；支持重试与可选 `fallback_model` |
| `summarization` | 长对话超出预算时生成临时请求摘要 | 轻量快模型；摘要失败降级为临时窗口裁剪，不阻断主对话 |
| `memory_extraction` | 对话结束后异步提取与更新长期记忆 | 轻量结构化输出模型；失败仅记告警日志，不影响主对话 |
| `embedding` | 开放式长期记忆向量化 | 固定维度文本向量模型（须与 `pgvector` 列维度一致） |

### 6.2 无损持久化历史与请求上下文组装

**核心约束**：上下文压缩与裁剪**仅作用于单次发往模型的临时请求消息列表**，严禁向 Checkpointer State 写入删除指令或覆盖持久化原始对话历史。

单次模型请求保持“静态前缀在前、动态内容在后”的组装顺序：

1. **静态前缀**：System Prompt（角色边界、安全红线、Skills 轻量索引）+ 完整静态工具 Schema。
2. **对话历史视图**：近期完整原文消息 + 超出上下文预算时对较早历史生成的临时摘要（或窗口裁剪结果），较早轮次冗长只读工具输出可在请求视图中替换为简短占位。
3. **尾部动态上下文块**：当前时间（`Asia/Shanghai`）、用户实名状态、当前会话绑定的 `active_draft_id` / `active_task_context` 引用，以及**本轮 Run 首次召回并复用的长期记忆**（同一轮用户输入内的多步工具调用循环复用同一份召回结果，不重复计算 Embedding 或查询数据库）。
4. **最新用户输入或 A2UI `userAction`**。
