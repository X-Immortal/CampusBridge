# CampusBridge 2.0 总体架构设计

**版本：** 1.11 · **更新日期：** 2026-12-21

**用途：** 依据 [2.0 软件需求规格](srs.md) 与 [1.0 系统架构设计](../core/architecture.md)，定义 CampusBridge 2.0 的系统整体拓扑、三端职责边界、核心技术选型、模块分层、跨端核心契约与安全边界以及关键架构决策（ADR）。后端具体实现以 `agent-service/` 源码与 1.0 [OpenAPI 契约](../openapi.yaml) 为准。

**配套文档：** [鸿蒙客户端总体架构与技术选型](harmonyos-client.md)、[2.0 待决与后续演进事项](open-questions.md)。

## 1. 系统整体架构与三端职责

### 1.1 双后端服务拓扑（已确定）

CampusBridge 2.0 采用 **独立 Business Service（`core-service/`）+ 独立 Agent Service（`agent-service/`）** 的双后端架构，两者独立构建、独立存储、独立部署：

```mermaid
flowchart TB
    subgraph Clients["客户端"]
        HM["HarmonyOS 客户端<br/>ArkTS · ArkUI · MVVM · State V2<br/>@ag-ui/client · FluidMarkdown · AGenUI"]
        Web["Web 客户端（1.0 既有）<br/>Vue 3 · TypeScript · 管理端与业务端"]
    end

    Gateway["Nginx 网关"]

    subgraph Biz["Business Service（1.0，core-service/）"]
        Spring["Java 17 · Spring Boot 3 · Spring Security · MyBatis-Plus<br/>确定性业务 · 认证授权 · 事务一致性 · SSE/WS"]
        MySQL[("MySQL<br/>1.0 业务数据")]
        Redis[("Redis<br/>刷新会话 · 限流 · 验证码 · WS票据")]
        Uploads[("本地上传持久卷")]
        Spring --> MySQL
        Spring --> Redis
        Spring --> Uploads
    end

    subgraph Agent["Agent Service（2.0，agent-service/）"]
        FastAPI["Python · FastAPI · AG-UI 1.0 端点"]
        Harness["Agent Harness<br/>LangChain · LangGraph · Middleware<br/>Tools · Skills · Context · A2UI v0.9"]
        SDK["OpenAPI 生成的 Python Business Client"]
        PG[("PostgreSQL + pgvector<br/>Checkpointer · Store/长期记忆 · 向量检索")]
        FastAPI --> Harness
        Harness --> PG
        Harness --> SDK
    end

    LLM["模型供应商<br/>Main Agent · Summarization · Memory · Embedding"]

    HM -->|业务 API / 草稿表单 / 图片读写 / SSE / WS| Gateway
    HM -->|会话管理 / AG-UI 流式交互| Gateway
    Web -->|页面 / 业务 API / SSE / WS| Gateway
    Gateway -->|/api/v1/*（含 /api/v1/ws/chat）| Spring
    Gateway -->|/api/agent/v1/*| FastAPI
    SDK -->|受控 HTTP REST + 用户 Bearer 透传| Spring
    Harness -->|LangChain Model Integrations| LLM
```

### 1.2 三端职责边界（已确定）

| 组件 | 主要职责 | 职责边界 |
| --- | --- | --- |
| **Business Service（1.0 Java 后端）** | 负责身份与权限、任务、草稿、申请、交付、争议、托管积分、合作评价、社区治理、私聊、通知及文件读写。按请求实时校验资源归属和访问权限，在业务事务内校验状态、版本与目标记录 | 维持模块化单体，独立于 Agent Service 运行 |
| **Agent Service（2.0 Python 后端）** | 负责推理循环、模型适配、业务工具编排、领域知识、上下文与记忆、生成式 UI、流式输出、操作确认和执行防重 | 复用 1.0 身份和业务 API，不直连 MySQL 或 Redis。对图片仅保留业务引用 |
| **客户端（HarmonyOS 及既有 Web）** | HarmonyOS 的业务页面与对话共享身份及组件。草稿表单、材料核对和图片读写直连 1.0，向 Agent 反馈用户核对的业务引用及操作决定。Web 承担 1.0 业务与管理端能力 | 客户端决定展示位置，业务权限和状态由 1.0 裁决。仅渲染受控组件，不执行模型生成的代码 |

### 1.3 部署范围

- **云端优先（已确定）**：首阶段建设云端单实例 Agent Service + 单 PostgreSQL（`pgvector`），不以端侧本地 Agent 或多实例分布式调度为当前架构驱动力。

## 2. 核心技术选型

### 2.1 服务端核心技术栈

| 层次 | 选型 | 决策级别 | 职责定位 |
| --- | --- | --- | --- |
| 整体架构 | Business Service + Agent Service | 已确定 | 双独立后端服务，通过受控 HTTP API 协作 |
| 业务后端 | Java 17、Spring Boot 3、Spring Security、MyBatis-Plus、MySQL、Redis | 已确定 | 复用 1.0 确定性业务与存储体系 |
| Agent 语言与 Web 层 | Python（3.12～3.13）、FastAPI、Pydantic、`uv` | 已确定 | 承载 Agent HTTP/SSE 接入、依赖锁定与数据校验 |
| Agent 运行时 | LangChain（`create_agent()` + Middleware）、LangGraph | 已确定 | 推理循环、工具调用、State、Checkpointer、Store、Interrupt/Resume 与流式事件 |
| 业务客户端与工具 | OpenAPI → `openapi-python-client` + LangChain Tools | 已确定 | 基于 `docs/openapi.yaml` 自动生成底层客户端，封装语义化工具 |
| 领域知识与本体 | Agent Skills（`SKILL.md`）+ Markdown References + 1.0 既有契约 | 已确定 | 渐进式披露领域语义与操作指引；不引入独立 Ontology Engine 与知识图谱 |
| Agent 数据与检索 | PostgreSQL + `pgvector`、`psycopg`（v3）、SQLAlchemy、Alembic | 已确定 | 统一承载框架表（Checkpointer/Store）与轻量自有表；不引入独立向量数据库 |
| 长期记忆 | LangGraph Store + LangMem | 推荐方案 | 按用户命名空间存储结构化画像与开放式长期记忆 |
| 模型适配与观测 | LangChain Model Integrations、Langfuse（自托管）、Ruff、pytest | 已确定 | 多供应商按功能槽位配置；链路追踪与分级自动化验证 |
| 交互协议与生成式 UI | AG-UI（1.0）+ A2UI（v0.9）+ AGenUI + FluidMarkdown | 已确定 | 事件流、声明式界面描述、鸿蒙原生渲染与流式富文本分层解耦 |

### 2.2 HarmonyOS 客户端选型概要

完整技术选型、决策分级与 PoC 验证项见 [鸿蒙客户端总体架构与技术选型](harmonyos-client.md)：

- **已确定**：HarmonyOS NEXT 原生 Stage 模型、ArkUI、ArkTS/TS 混编、MVVM + State Management V2、`Navigation + NavPathStack`；共享业务组件与 Design Tokens；复用 1.0 `/api/v1/auth/token/*` 与 Asset Store Kit；`@ohos/axios` + Network Kit 处理 REST 与实时通道，AG-UI 1.0 + A2UI v0.9 + AGenUI 承载生成式 UI。
- **推荐方案**：OpenAPI Generator（`typescript-axios`）自动生成业务 SDK 并接入 `@ohos/axios`；优先复用 `@ag-ui/client` + `@ag-ui/core`，扩展 `AbstractAgent` 建设 `HarmonyAgent`（Network Kit `requestInStream` + 增量 UTF-8 解码 + `eventsource-parser` + RxJS）；流式文本采用 FluidMarkdown；本地配置用 ArkData Preferences（RelationalStore 按需引入）。
- **待验证**：进入全量页面开发前通过小型 PoC 验证 `@ag-ui/client` 依赖树与 Polyfill 范围、`typescript-axios` 适配 `@ohos/axios`、`FluidMarkdown` / `AGenUI` 目标 SDK 兼容性与性能，以及 TS/RxJS 到 ArkUI State Management V2 的增量桥接（见 [待决与后续演进事项](open-questions.md#12-鸿蒙客户端第三方库兼容性验证事项)）。

## 3. Agent Service 模块划分与单向依赖

Agent Service 按职责分为六个逻辑层加独立公共契约基础模块，依赖严格单向（下层与核心层不反向依赖 `api`）：

```mermaid
flowchart TB
    API["接入与协议层（api/）<br/>FastAPI · AG-UI 1.0 流 · 会话/记忆 REST · 进程内会话互斥"]
    UI["生成式 UI 与交互协同层（ui/）<br/>A2UI v0.9 校验与目录 · UI 原语 · AG-UI 事件适配"]
    Core["Agent Harness 核心层（harness/）<br/>LangChain Agent · LangGraph Runtime · 审批锁定 · 上下文与模型路由"]
    Domain["工具与领域知识层（tools/ · skills/）<br/>精选业务 Tools · Git 管理的 Skills 与 References"]
    Memory["记忆与数据层（memory/）<br/>Checkpointer · Store/LangMem · 会话索引 · 写操作防重表"]
    Infra["外部集成层（clients/ · models/）<br/>OpenAPI Python Client · LangChain Model Integrations"]
    Common["公共基础层（schemas · auth · errors · config）<br/>ApiModel/ApiInput · 公共类型 · JWT 上下文 · 错误码"]

    API --> UI
    API --> Core
    API --> Memory
    UI --> Core
    Core --> Domain
    Core --> Memory
    Core --> Infra
    Domain --> Infra
    API -.-> Common
    UI -.-> Common
    Core -.-> Common
    Domain -.-> Common
    Memory -.-> Common
```

## 4. 关键架构机制概要

### 4.1 业务工具与领域知识

Agent Service 根据 1.0 的 [OpenAPI 契约](../openapi.yaml)生成 Python 客户端，按用户意图封装业务工具。1.0 统一校验字段、权限和状态。工具层负责参数格式、身份透传、业务引用核对、结果筛选和错误转译。管理、登录认证与二进制传输接口不暴露给模型。

| 用户意图 | 1.0 数据来源与工具职责 |
| --- | --- |
| 查待办与未读通知 | “待我处理”读取 `GET /users/me/tasks/pending` 的 `nextAction`、`dueAt` 及相关记录编号。汇总件数取同页 `total`，仅问数量时用 `GET /users/me/tasks/pending-count`。未读通知使用通知接口，不能据此推算待办 |
| 查任务、申请和草稿 | 按[我的任务](../core/api-guide.md#我的任务)选择发布、接单、本人申请与草稿分页。选人读取目标任务的有效候选人，撤回申请使用本人申请记录中的申请编号 |
| 查履约与评价 | 任务详情提供本人的角色、有效交付期限、自动处理时间、协商记录、交付与退回历史。任务与候选人摘要按对应角色展示完成数、评价数及好评率（0～1）。违约次数仅用于个人主页，按发布者和接单者分别展示 |
| 处理业务操作 | 按[从发布到验收](../core/api-guide.md#从发布到验收)及[争议与评价](../core/api-guide.md#争议与评价)编排操作。招募期编辑、延期、申请撤回、解除申请的发起、撤回和答复均经过第 4.3 节的确认流程 |

列表直接使用 1.0 的分页摘要。按输出容量选择页大小，同一查询保持排序和分页口径。优先缩短描述，保留每项的业务编号、状态、关键期限与可用操作。仍需分批展示时，先返回当前页剩余记录，再进入下一页。

领域规则与操作指引由 `agent-service/skills/` 按需加载。首阶段向模型提供精选的用户业务工具，保持工具定义前缀稳定，便于复用提示缓存。MCP 留待外部工具接入或对外开放时评估。

### 4.2 存储、记忆与上下文工程

- **双库分离**：1.0 保留 MySQL + Redis；Agent Service 独占 PostgreSQL + `pgvector`，分别承载框架管理的 Checkpointer / Store 表与两张轻量自有表（`agent_threads`、`agent_write_executions`）。
- **草稿与版本。** 1.0 的 `task_drafts` 保存唯一业务草稿。会话以 `active_draft_id` 定位草稿，编辑和审批同时保留用户所见的 `draftVersion`。表单直调 1.0，Agent 修改时基于同一版本合并本轮字段。若版本冲突，保留本轮输入，向用户展示差异，由用户选择重新应用或另存。冷启动重新读取草稿时，已有编辑与审批仍绑定原版本。
- **压缩不破坏持久化历史**：Checkpointer 完整保留原始对话历史；上下文压缩采用高/低水位阶梯触发以保持 Prompt Cache 前缀稳定，仅作用于发往模型的临时视图（先清理压缩边界前的旧工具正文，仍超阈值且配置摘要模型时将已有滚动摘要与新溢出段滚为新摘要并独立保存摘要与游标，未配置摘要模型时退回无损窗口裁剪）。
- **单轮记忆召回复用**：长期记忆按 `user_id` 命名空间隔离（结构化画像精确查询 + 开放式记忆 `pgvector` 精确近邻检索），同一轮用户输入（单次 Run）内多次模型/工具循环仅召回一次并复用结果；实时业务事实与隐私数据禁止入库。
- **按功能配置单主 Agent**：采用单一主 Agent，搭配独立配置的 `summarization`、`memory_extraction`、`embedding` 轻量槽位，不提前引入复杂 Multi-Agent 编排。

### 4.3 跨端核心接口、生成式 UI 与审批防重

- **Agent Service 对外端点（`/api/agent/v1`）**：
  - 会话：`POST /threads`、`GET /threads`、`GET /threads/{threadId}`、`DELETE /threads/{threadId}`
  - 执行：`POST /threads/{threadId}/runs/stream`（AG-UI 1.0 SSE）、`POST /threads/{threadId}/runs/{runId}/cancel`
  - 长期记忆：`GET /memories`、`PATCH /memories/profile`、`DELETE /memories/{memoryId}`
  - 健康检查：`GET /health`
  - 非流式接口统一使用 1.0 风格外层信封（`code` / `message` / `data` / `meta.requestId`）。
- **冷启动统一时间线、中断恢复与 Surface 退场**：`GET /api/agent/v1/threads/{threadId}` 支持分页参数（`before` / `limit`），返回按时间正序排列的统一 `timeline`（每项标明 `kind`：`"message"` 纯文本对话消息且 `content` 恒为字符串，`"form_reply"` 用户结构化表单回复且含 `role: "user"` 与 `payload`，或 `"surface"` 生成式界面快照），以及 `hasMore`、`nextBefore`、`activeDraftId`、`activeTaskContext`、`pendingApproval` 与 `pendingInterrupt`（无中断为 `null`，有中断时包含 `interruptId`、`reason`、`message`、`surfaceId`，审批及重试中断附带 `approvalId`，供冷启动直接提交 `resume`）。非中断 `forwardedProps.userAction` 触发的内部消息不进入 `timeline` 且不覆盖会话列表 `lastMessagePreview`；同一 Surface 更新覆盖保存最新快照，已完成的临时表单与过期卡片执行退场清理。
- **AG-UI 1.0 与 A2UI v0.9 线协议**：`POST /threads/{threadId}/runs/stream` 单次请求严格接受 `resume`、消息末尾新增 `user` 消息或 `forwardedProps.userAction` 三者之一（缺省或多选返回 `400 VALIDATION_FAILED`）；会话存在挂起中断时，除 `ask_user` 中断接受自然语言文本直接回复外，其余非 `resume` 请求返回 `409 INTERRUPT_PENDING`；流式事件遵循 AG-UI 1.0（Surface 统一经 `ACTIVITY_SNAPSHOT` 下发，`RUN_FINISHED.outcome` 为对象 `{ "type": "success" }` 或 `{ "type": "interrupt", "interrupts": [...] }`）；动态界面遵循受控目录 `https://campusbridge.local/a2ui/v0_9/campus_catalog.json`，包含 7 个专属业务组件（`TaskCard`、`TaskList`、`TaskDraftEditor` 统一使用 `missingRequiredFields`、`ApplicantComparison`、`UserCreditBadge`、`FulfillmentTracker` 仅含 `routeHintAvailable` 不传原文、`ApprovalConfirmPanel`）及基础原语；`routeHint` 均引导跳转原生详情页由 1.0 按实时权限展示。

#### 用户核对与操作确认

1. **确定用户所见的内容。** 客户端随交互返回实际展示的对象编号和版本。Agent 以受控组件反馈或已向用户展示的业务查询结果为依据，核对引用与当前用户、会话及目标记录的关系。模型给出的编号或版本不能单独作为确认依据。缺少可靠引用时，先展示当前内容供用户核对。
2. **准备审批。** Agent 按当前身份重读相关业务记录，比对用户所见的版本、目标记录和关键约定。发现变化时展示最新内容及差异，原操作失效。无法还原旧内容时，展示完整的当前约定。操作仍可执行时，基于重新核对的内容生成新的审批。
3. **提交与冲突处理。** 审批卡展示对象、动作、关键字段、变更及业务后果。Agent Service 锁定本次参数及其摘要，挂起后仅接受 `approve` 或 `reject`。恢复时核对当前用户、会话、审批编号和参数摘要。批准后复核原引用，仍有效时按锁定参数调用 1.0，由 1.0 在写入时校验权限、状态及对应的版本或记录编号。冲突时结束旧审批，重新读取并提示核对，禁止自动换用新编号重试。

| 操作 | 确认依据与提交约束 |
| --- | --- |
| 草稿发布、删除 | 绑定 `draftId` 与 `draftVersion`。发布时展示并核对该版本的需求、报酬和两项期限。更新、发布和删除均向 1.0 传递原 `draftVersion`，更新时间仅作展示 |
| 招募期编辑、直接接单、申请与选人 | 绑定 `taskId` 与所见的 `termsVersion`，展示地点、交付要求、报酬与两项期限。编辑另锁定拟提交的约定，申请锁定留言，选人锁定具体 `applicationId`。撤回申请只作用于所选申请编号 |
| 撤回或取消后另发 | 确认原任务及退款影响，成功后按需复制需求，清空 `deadline` 和 `deliveryDeadline`。如预填失败，单独说明取消结果。新任务须另行确认发布 |
| 延期与解除协商 | 延期绑定任务与拟提交的 `deliveryDeadline`，展示原期限与新期限。发起解除绑定任务与原因。撤回或答复绑定 `taskId`、`negotiationId`、动作及相关理由 |
| 验收与退回 | 绑定发布者实际核对的 `taskId` 和 `proofId`，退回另绑定原因。1.0 校验该凭证是否仍是该任务的最新待验凭证。缺少核对记录时，先请发布者查看对应凭证 |

**凭证与图片。** 客户端直接从 1.0 读取对应轮次的完成说明和附件，决定在对话组件内展示或打开详情页。每次读取由 1.0 按当前身份和资源归属鉴权。客户端向 Agent 返回用户核对的业务引用，Agent 不下载或转发图片。图片内容不进入模型上下文、流式事件、检查点或长期记忆。恢复历史卡片时，客户端按原引用重新请求材料，权限变化或凭证更换时停止沿用旧确认。

#### 同一次审批的重复提交

`agent_write_executions` 通过 `(user_id, thread_id, approval_id)` 唯一约束防止重复执行。相同审批已成功时返回原结果。明确未发出的连接失败或 `401` 可释放执行占位，恢复后仍须核对原审批。其他 4xx 业务拒绝记录为 `FAILED` 并反馈原因。读超时或 5xx 等结果不明时保留占位，提示用户查询业务记录，禁止自动重发。

### 4.4 跨服务认证与并发控制（已确定）

- **原生刷新认证**：1.0 保留 Web 的 Cookie + CSRF 链路，并对外提供平行的 `/api/v1/auth/token/{login,refresh,logout}`（复用同一 Redis 7 天刷新会话、原子轮换与重放撤销）。HarmonyOS 端将 `refreshToken` 存于 **Asset Store Kit**，`accessToken` 仅驻留内存，通过全局**单飞刷新锁**避免双通道并发 `401` 触发重放撤销。
- **本地验签与透传**：Agent Service 共享 1.0 `JWT_SECRET` 本地验签 `HS256` JWT，将 `user_id`、`session_id`、`role`、`verified` 与原始 Bearer Token 注入不可变运行时上下文，调用 1.0 时原样透传，严禁将 Token 持久化写入 Checkpointer、记忆或日志。
- **单实例会话互斥**：首阶段单实例部署采用进程内会话活跃集合（`active_threads`）实现单事件循环原子互斥，释放时机与 SSE 生成器生命周期显式绑定，不长期占用 PostgreSQL 连接池。

## 5. 关键架构决策记录（ADR）

| 编号 | 决策主题 | 最终决定 | 核心理由与排除方案 |
| --- | --- | --- | --- |
| **ADR-01** | 服务拆分形态 | 保持 1.0 Java 业务后端为模块化单体，新建独立 Python Agent Service | 隔离确定性业务事务与 AI 编排生态，业务后端独立可用；排除拆分多业务微服务或在 Java 单体内手工编排 Agent |
| **ADR-02** | Agent 运行时框架 | 采用 LangChain（`create_agent()` + Middleware）+ LangGraph + FastAPI + Pydantic | 复用成熟模型适配、工具循环、Checkpointer、Store 与中断恢复；排除自研完整 Agent Loop |
| **ADR-03** | 内部业务工具接入 | 从 1.0 OpenAPI 生成 Python SDK，按用户意图组织 LangChain 工具 | 1.0 统一裁决业务规则。工具按需选用接口，限制模型可访问的操作与数据 |
| **ADR-04** | 领域知识与本体方案 | Agent Skills（`SKILL.md`）+ Markdown References + 1.0 既有契约 | 渐进式披露领域规则与操作指引，避免规则双写漂移；排除引入独立 Ontology Engine 与知识图谱数据库 |
| **ADR-05** | Agent 数据与向量存储 | Agent Service 独占 PostgreSQL + `pgvector`；1.0 保留 MySQL + Redis | 统一承载 Checkpointer、Store 与向量检索，数据所有权清晰；排除独立向量数据库或跨服务直连业务库 |
| **ADR-06** | 生成式 UI 协议栈 | AG-UI 1.0 + A2UI v0.9 + AGenUI + FluidMarkdown | 清晰分离传输、声明式界面、原生渲染与流式文本；排除自研私有卡片协议与动态执行任意 HTML/JS |
| **ADR-07** | 单主 Agent 与多模型分工 | 单一主 Agent + 按功能配置的专用轻量模型槽位 | 兼顾成本、延迟与上下文隔离；避免为多模型调用引入复杂 Multi-Agent 编排 |
| **ADR-08** | 任务草稿与跨端编辑 | 草稿保存在 1.0，表单直连 1.0，Agent 按 `draftId` 和 `draftVersion` 编辑、发布或删除 | 以用户所见版本检测跨端冲突，避免覆盖其他端更新或误发新稿 |
| **ADR-09** | 原生端刷新与跨服务验签 | 1.0 提供 `/api/v1/auth/token/*`；Agent Service 本地验签并透传 Bearer；客户端单飞刷新 | 避免鸿蒙端手工模拟 Cookie + CSRF；本地验签零额外跳数，单飞锁防止并发刷新触发重放撤销 |
| **ADR-10** | 鸿蒙客户端基础架构与双形态融合 | HarmonyOS NEXT 原生 Stage 模型、ArkUI、MVVM + State Management V2、`Navigation + NavPathStack`，双形态共用一端 | 依托官方体系控制复杂度，视觉与业务组件统一；排除第三方路由/状态框架、端侧本地 Agent 与旧 Demo 协议兼容约束 |
| **ADR-11** | 鸿蒙端双通道接入路线 | 普通 REST 走 OpenAPI（`typescript-axios`）+ `@ohos/axios`；AG-UI 流优先复用 `@ag-ui/client` 并扩展 `AbstractAgent` 建设 `HarmonyAgent` | 业务契约自动化并直连 Network Kit 流式能力，避免模拟完整浏览器 Fetch/ReadableStream；第三方依赖兼容性经小型 PoC 核实 |
| **ADR-12** | 单实例会话互斥与上下文无损压缩 | 首阶段采用进程内 `active_threads` 集合做会话互斥；上下文裁剪/摘要仅作用于模型请求视图不改写 Checkpointer 原始历史 | 避免 SSE 长连接耗尽 PG 连接池，保证持久化对话历史完整可回溯 |
