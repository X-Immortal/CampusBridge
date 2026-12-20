# CampusBridge 2.0 总体架构设计

**版本：** 1.10 · **更新日期：** 2026-12-12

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

    HM -->|业务 API / 草稿表单 / SSE / WS| Gateway
    HM -->|会话管理 / AG-UI 流式交互| Gateway
    Web -->|页面 / 业务 API / SSE / WS| Gateway
    Gateway -->|/api/v1/*（含 /api/v1/ws/chat）| Spring
    Gateway -->|/api/agent/v1/*| FastAPI
    SDK -->|受控 HTTP REST + 用户 Bearer 透传| Spring
    Harness -->|LangChain Model Integrations| LLM
```

### 1.2 三端职责边界（已确定）

| 组件 | 职责与权威边界 | 显式禁止越界的行为 |
| --- | --- | --- |
| **Business Service（1.0 Java 后端）** | 模块化单体；负责用户认证授权、任务/草稿/申请/履约/争议、托管积分与合作评价、社区治理、私聊与通知、文件上传及全部业务规则、字段校验与事务一致性，通过 `docs/openapi.yaml` 对外提供 REST 契约 | 不拆分为多业务微服务；不依赖 Agent Service 才能正常运行；不为 Agent 派生冗余业务提示字段 |
| **Agent Service（2.0 Python 后端）** | 负责 Agent 推理循环、多模型适配、精选业务工具编排、Skills 领域知识加载、会话历史与长期记忆、分类上下文工程、A2UI v0.9 界面描述、审批锁定防重及 AG-UI 1.0 流式事件输出 | **严禁直接访问 MySQL 或 Redis**；不在工具层重复硬编码 1.0 字段约束、状态机前置校验或冷静期/扣分公式；不维护 1.0 草稿双副本；不中转图片上传；不新建独立认证体系 |
| **客户端（HarmonyOS 及既有 Web）** | HarmonyOS 原生客户端在同一应用内承载传统业务页面与 Agent 交互，共享认证、业务组件与 Design Tokens；普通业务与草稿表单保存直调 1.0 REST，对话与流式交互接入 Agent Service。Web 客户端继续承担 1.0 业务与管理端能力 | 不在客户端实现 Agent Harness 或端侧本地 Agent；不复制服务端业务规则；不执行动态下发的任意 HTML/JS |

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

- **契约接入**：`core-service → docs/openapi.yaml → OpenAPI Python Client → 精选语义工具`。严禁将 1.0 全部 127 个端点 1:1 暴露给模型，管理端、认证与二进制流端点不作为普通用户 Agent 工具暴露。
- **规则单一真相源**：1.0 负责所有字段约束、权限与状态机裁决；2.0 工具层仅负责基本参数格式、上下文身份透传、结果裁剪与错误转译，不重复硬编码 1.0 业务校验。领域规则与操作指引由 Git 管理的 `agent-service/skills/` 渐进加载。
- **纯文字与低扇出边界**：2.0 仅处理纯文字交互，带图上传由原生页面直传 1.0；列表查询复用 1.0 摘要不逐条重查详情，待办询问优先查 1.0 未读站内通知。
- **首阶段全量暴露**：首阶段精选核心业务工具全量暴露以保持模型供应商 Prompt Cache 前缀稳定；MCP 仅留待外部工具接入或对外开放时按需引入。

### 4.2 存储、记忆与上下文工程

- **双库分离**：1.0 保留 MySQL + Redis；Agent Service 独占 PostgreSQL + `pgvector`，分别承载框架管理的 Checkpointer / Store 表与两张轻量自有表（`agent_threads`、`agent_write_executions`）。
- **草稿引用模式**：1.0 `task_drafts` 是任务草稿的唯一持久化权威，Agent State 仅保留轻量 `active_draft_id` 引用；生成式表单直接调用 1.0 草稿箱接口保存，对话工具实时读写 1.0，不维护草稿双副本。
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
- **高影响写操作审批防重**：高影响写工具经中断挂起审批（仅开放 `approve` / `reject`），确认卡展示“操作 + 锁定参数 + 通用风险说明”，草稿发布/删除锁定 `draftId + draftUpdatedAt`；`agent_write_executions` 唯一约束 `(user_id, thread_id, approval_id)` 防重——连接失败等明确未发出或 `401` 撤回占位允许重试，4xx 业务拒绝标记 `FAILED` 原样反馈，读超时/5xx 保留拦截并提示用户核对业务结果。

### 4.4 跨服务认证与并发控制（已确定）

- **原生刷新认证**：1.0 保留 Web 的 Cookie + CSRF 链路，并对外提供平行的 `/api/v1/auth/token/{login,refresh,logout}`（复用同一 Redis 7 天刷新会话、原子轮换与重放撤销）。HarmonyOS 端将 `refreshToken` 存于 **Asset Store Kit**，`accessToken` 仅驻留内存，通过全局**单飞刷新锁**避免双通道并发 `401` 触发重放撤销。
- **本地验签与透传**：Agent Service 共享 1.0 `JWT_SECRET` 本地验签 `HS256` JWT，将 `user_id`、`session_id`、`role`、`verified` 与原始 Bearer Token 注入不可变运行时上下文，调用 1.0 时原样透传，严禁将 Token 持久化写入 Checkpointer、记忆或日志。
- **单实例会话互斥**：首阶段单实例部署采用进程内会话活跃集合（`active_threads`）实现单事件循环原子互斥，释放时机与 SSE 生成器生命周期显式绑定，不长期占用 PostgreSQL 连接池。

## 5. 关键架构决策记录（ADR）

| 编号 | 决策主题 | 最终决定 | 核心理由与排除方案 |
| --- | --- | --- | --- |
| **ADR-01** | 服务拆分形态 | 保持 1.0 Java 业务后端为模块化单体，新建独立 Python Agent Service | 隔离确定性业务事务与 AI 编排生态，业务后端独立可用；排除拆分多业务微服务或在 Java 单体内手工编排 Agent |
| **ADR-02** | Agent 运行时框架 | 采用 LangChain（`create_agent()` + Middleware）+ LangGraph + FastAPI + Pydantic | 复用成熟模型适配、工具循环、Checkpointer、Store 与中断恢复；排除自研完整 Agent Loop |
| **ADR-03** | 内部业务工具接入 | `OpenAPI → Python SDK → 精选 LangChain Tools`；1.0 为唯一业务规则裁决点 | 自动化契约同步并保持面向模型的语义抽象；排除 127 端点 1:1 暴露、内部 API 全量包装 MCP，以及在 2.0 重复硬编码 1.0 校验规则 |
| **ADR-04** | 领域知识与本体方案 | Agent Skills（`SKILL.md`）+ Markdown References + 1.0 既有契约 | 渐进式披露领域规则与操作指引，避免规则双写漂移；排除引入独立 Ontology Engine 与知识图谱数据库 |
| **ADR-05** | Agent 数据与向量存储 | Agent Service 独占 PostgreSQL + `pgvector`；1.0 保留 MySQL + Redis | 统一承载 Checkpointer、Store 与向量检索，数据所有权清晰；排除独立向量数据库或跨服务直连业务库 |
| **ADR-06** | 生成式 UI 协议栈 | AG-UI 1.0 + A2UI v0.9 + AGenUI + FluidMarkdown | 清晰分离传输、声明式界面、原生渲染与流式文本；排除自研私有卡片协议与动态执行任意 HTML/JS |
| **ADR-07** | 单主 Agent 与多模型分工 | 单一主 Agent + 按功能配置的专用轻量模型槽位 | 兼顾成本、延迟与上下文隔离；避免为多模型调用引入复杂 Multi-Agent 编排 |
| **ADR-08** | 任务草稿单一权威与直调 | 1.0 `task_drafts` 为唯一草稿权威；Agent State 仅存 `active_draft_id` 引用，表单保存直调 1.0 接口 | 消除草稿双副本、三方冲突合并与 2.0 代理端点，冷启动天然读取 1.0 最新草稿；审批锁定 `draftId + draftUpdatedAt` 即可防旧确认误发 |
| **ADR-09** | 原生端刷新与跨服务验签 | 1.0 提供 `/api/v1/auth/token/*`；Agent Service 本地验签并透传 Bearer；客户端单飞刷新 | 避免鸿蒙端手工模拟 Cookie + CSRF；本地验签零额外跳数，单飞锁防止并发刷新触发重放撤销 |
| **ADR-10** | 鸿蒙客户端基础架构与双形态融合 | HarmonyOS NEXT 原生 Stage 模型、ArkUI、MVVM + State Management V2、`Navigation + NavPathStack`，双形态共用一端 | 依托官方体系控制复杂度，视觉与业务组件统一；排除第三方路由/状态框架、端侧本地 Agent 与旧 Demo 协议兼容约束 |
| **ADR-11** | 鸿蒙端双通道接入路线 | 普通 REST 走 OpenAPI（`typescript-axios`）+ `@ohos/axios`；AG-UI 流优先复用 `@ag-ui/client` 并扩展 `AbstractAgent` 建设 `HarmonyAgent` | 业务契约自动化并直连 Network Kit 流式能力，避免模拟完整浏览器 Fetch/ReadableStream；第三方依赖兼容性经小型 PoC 核实 |
| **ADR-12** | 单实例会话互斥与上下文无损压缩 | 首阶段采用进程内 `active_threads` 集合做会话互斥；上下文裁剪/摘要仅作用于模型请求视图不改写 Checkpointer 原始历史 | 避免 SSE 长连接耗尽 PG 连接池，保证持久化对话历史完整可回溯 |
