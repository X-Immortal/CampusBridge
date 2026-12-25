# CampusBridge 2.0 总体架构设计

**版本：** 1.13 · **更新日期：** 2026-12-26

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

| 组件 | 主要职责 | 显式禁止越界的行为 |
| --- | --- | --- |
| **Business Service（1.0 Java 后端）** | 以模块化单体承载业务规则、数据与事务。按请求校验身份、权限与资源归属，在写事务内裁决业务状态、版本及目标记录 | 不依赖 Agent Service 运行，不为 Agent 派生冗余业务提示字段 |
| **Agent Service（2.0 Python 后端）** | 编排模型、工具、领域知识、上下文与记忆，负责生成式 UI、流式交互、操作审批与防重 | 不直连 MySQL 或 Redis，不另建认证体系，不重复实现 1.0 业务校验，不维护草稿副本，不接收或转发图片内容 |
| **客户端（HarmonyOS 及既有 Web）** | HarmonyOS 的传统页面与对话共享身份及组件，业务表单和图片读写直连 1.0。Web 承担 1.0 用户与管理端业务 | 不在端侧实现 Agent Harness，不复制后端状态机或权限规则，不执行模型生成的代码 |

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

- **业务工具**按用户意图封装由 [1.0 OpenAPI](../openapi.yaml) 生成的 Python 客户端。工具负责参数格式、身份透传、结果筛选与错误转译。管理、登录认证与二进制传输接口不暴露给模型。
- **查询与分页**遵循 [1.0 接口使用说明](../core/api-guide.md)。任务待办与未读通知分开查询。分页列表按输出容量选定每页条数，保持筛选、排序和页大小一致。优先缩短每条记录的摘要，保留整页记录，不逐条回查详情。
- **领域知识**由 `agent-service/skills/` 按需加载。首阶段向模型提供精选的用户业务工具，保持工具定义前缀稳定，便于复用提示缓存。MCP 留待外部工具接入或对外开放时评估。

### 4.2 存储、记忆与上下文工程

- **双库分离**：1.0 保留 MySQL + Redis；Agent Service 独占 PostgreSQL + `pgvector`，分别承载框架管理的 Checkpointer / Store 表与两张轻量自有表（`agent_threads`、`agent_write_executions`）。
- **草稿引用**仅用于定位 1.0 草稿和标识本次编辑或审批所依据的版本。表单直调 1.0，对话工具按该版本应用用户修改。版本冲突时停止写入，按 [FR-AGENT-06](srs.md#45-生成式-ui-与自然语言协同)处理。
- **压缩不破坏持久化历史**：Checkpointer 完整保留原始对话历史；上下文压缩采用高/低水位阶梯触发以保持 Prompt Cache 前缀稳定，仅作用于发往模型的临时视图（先清理压缩边界前的旧工具正文，仍超阈值且配置摘要模型时将已有滚动摘要与新溢出段滚为新摘要并独立保存摘要与游标，未配置摘要模型时退回无损窗口裁剪）。
- **单轮记忆召回复用**：长期记忆按 `user_id` 命名空间隔离（结构化画像精确查询 + 开放式记忆 `pgvector` 精确近邻检索），同一轮用户输入（单次 Run）内多次模型/工具循环仅召回一次并复用结果。
- **业务事实来源**：开放式长期记忆可以包含历史业务信息。涉及当前业务状态时，Agent 必须通过业务工具查询 1.0 业务 API，不得以历史消息或长期记忆作为当前业务事实的依据。
- **记忆隐私保护**：[FR-AGENT-03](srs.md#43-个性化与多层记忆) 规定的敏感隐私与受限业务数据不得写入长期记忆。
- **按功能配置单主 Agent**：采用单一主 Agent，搭配独立配置的 `summarization`、`memory_extraction`、`embedding` 轻量槽位，不提前引入复杂 Multi-Agent 编排。

### 4.3 跨端核心接口、生成式 UI 与审批防重

- **Agent Service 对外端点（`/api/agent/v1`）**：
  - 会话：`POST /threads`、`GET /threads`、`GET /threads/{threadId}`、`DELETE /threads/{threadId}`
  - 执行：`POST /threads/{threadId}/runs/stream`（AG-UI 1.0 SSE）、`POST /threads/{threadId}/runs/{runId}/cancel`
  - 长期记忆：`GET /memories`、`PATCH /memories/profile`、`DELETE /memories/{memoryId}`
  - 健康检查：`GET /health`
  - 非流式接口统一使用 1.0 风格外层信封（`code` / `message` / `data` / `meta.requestId`）。
- **冷启动统一时间线、中断恢复与 Surface 退场**：`GET /api/agent/v1/threads/{threadId}` 支持分页参数（`before` / `limit`），返回按时间正序排列的统一 `timeline`（每项标明 `kind`：`"message"` 纯文本对话消息且 `content` 恒为字符串，`"form_reply"` 用户结构化表单回复且含 `role: "user"` 与 `payload`，或 `"surface"` 生成式界面快照），以及 `hasMore`、`nextBefore`、`activeDraftId`、`activeTaskContext`、`pendingApproval` 与 `pendingInterrupt`（无中断为 `null`，有中断时包含 `interruptId`、`reason`、`message`、`surfaceId`，审批及重试中断附带 `approvalId`，供冷启动直接提交 `resume`）。非中断 `forwardedProps.userAction` 触发的内部消息不进入 `timeline` 且不覆盖会话列表 `lastMessagePreview`；同一 Surface 更新覆盖保存最新快照，已完成的临时表单与过期卡片执行退场清理。
- **AG-UI 1.0 交互**要求每次流式请求仅提交 `resume`、末尾新增的 `user` 消息或 `forwardedProps.userAction` 之一，缺省或多选返回 `400 VALIDATION_FAILED`。挂起中断时仅 `ask_user` 可直接接受自然语言回复，其他非 `resume` 请求返回 `409 INTERRUPT_PENDING`。Surface 经 `ACTIVITY_SNAPSHOT` 下发，`RUN_FINISHED.outcome` 为 `{ "type": "success" }` 或 `{ "type": "interrupt", "interrupts": [...] }`。
- **A2UI v0.9 组件**遵循[受控目录](../../agent-service/src/campusbridge_agent/ui/campus_catalog.json)，目录标识为 `https://campusbridge.local/a2ui/v0_9/campus_catalog.json`。`TaskDraftEditor` 使用 `missingRequiredFields`，`UserCreditBadge` 展示分角色合作记录，`FulfillmentTracker` 仅以 `routeHintAvailable` 提示用户到原生详情页查看私密交付提示。图片由客户端直连 1.0，Agent 只持有业务引用。
- **审批准备**遵循 [NFR-AGENT-SEC-01](srs.md#5-安全边界与非功能需求)。按操作需要读取当前业务记录，展示完整约定或拟提交内容及后果，锁定操作参数和相应的版本或记录编号。已知旧引用过期时提示更新，仍可操作时由用户重新确认。验收与退回仅绑定用户实际核对的凭证，不能自动换成最新一轮。
- **审批恢复**仅接受 `approve` 或 `reject`。恢复时核对当前用户、会话、审批编号和参数摘要。拒绝则结束操作，批准则按锁定参数提交，由 1.0 写事务做最终校验。若构造请求还需读取业务内容，只能使用已批准版本的数据。发生版本或状态冲突时，旧审批失效，重读后引导用户重新决定。
- **执行防重**通过 `agent_write_executions` 的 `(user_id, thread_id, approval_id)` 唯一约束实现。同一审批已成功时返回原结果。明确未发出的连接失败或 `401` 可释放占位并按原审批重试。其他 4xx 业务拒绝记录为 `FAILED` 并反馈原因。读超时或 5xx 等结果不明时保留占位，提示核对业务记录，禁止自动重发。

### 4.4 跨服务认证与并发控制（已确定）

- **原生刷新认证**：1.0 保留 Web 的 Cookie + CSRF 链路，并对外提供平行的 `/api/v1/auth/token/{login,refresh,logout}`（复用同一 Redis 7 天刷新会话、原子轮换与重放撤销）。HarmonyOS 端将 `refreshToken` 存于 **Asset Store Kit**，`accessToken` 仅驻留内存，通过全局**单飞刷新锁**避免双通道并发 `401` 触发重放撤销。
- **本地验签与透传**：Agent Service 共享 1.0 `JWT_SECRET` 本地验签 `HS256` JWT，将 `user_id`、`session_id`、`role`、`verified` 与原始 Bearer Token 注入不可变运行时上下文，调用 1.0 时原样透传，严禁将 Token 持久化写入 Checkpointer、记忆或日志。
- **单实例会话互斥**：首阶段单实例部署采用进程内会话活跃集合（`active_threads`）实现单事件循环原子互斥，释放时机与 SSE 生成器生命周期显式绑定，不长期占用 PostgreSQL 连接池。

## 5. 关键架构决策记录（ADR）

| 编号 | 决策主题 | 最终决定 | 核心理由与排除方案 |
| --- | --- | --- | --- |
| **ADR-01** | 服务拆分形态 | 保持 1.0 Java 业务后端为模块化单体，新建独立 Python Agent Service | 隔离确定性业务事务与 AI 编排生态，业务后端独立可用；排除拆分多业务微服务或在 Java 单体内手工编排 Agent |
| **ADR-02** | Agent 运行时框架 | 采用 LangChain（`create_agent()` + Middleware）+ LangGraph + FastAPI + Pydantic | 复用成熟模型适配、工具循环、Checkpointer、Store 与中断恢复；排除自研完整 Agent Loop |
| **ADR-03** | 内部业务工具接入 | 从 1.0 OpenAPI 生成 Python SDK，按用户意图组织 LangChain 工具 | 自动同步契约并限制模型可用能力，排除逐接口暴露、全量包装为 MCP 工具和在 Agent 重写业务校验 |
| **ADR-04** | 领域知识与本体方案 | Agent Skills（`SKILL.md`）+ Markdown References + 1.0 既有契约 | 渐进式披露领域规则与操作指引，避免规则双写漂移；排除引入独立 Ontology Engine 与知识图谱数据库 |
| **ADR-05** | Agent 数据与向量存储 | Agent Service 独占 PostgreSQL + `pgvector`；1.0 保留 MySQL + Redis | 统一承载 Checkpointer、Store 与向量检索，数据所有权清晰；排除独立向量数据库或跨服务直连业务库 |
| **ADR-06** | 生成式 UI 协议栈 | AG-UI 1.0 + A2UI v0.9 + AGenUI + FluidMarkdown | 清晰分离传输、声明式界面、原生渲染与流式文本；排除自研私有卡片协议与动态执行任意 HTML/JS |
| **ADR-07** | 单主 Agent 与多模型分工 | 单一主 Agent + 按功能配置的专用轻量模型槽位 | 兼顾成本、延迟与上下文隔离；避免为多模型调用引入复杂 Multi-Agent 编排 |
| **ADR-08** | 任务草稿与跨端编辑 | 1.0 草稿箱是唯一数据源，表单直连 1.0，Agent 按引用和版本操作 | 通过版本校验避免覆盖其他端的修改，排除在 Agent 维护第二份草稿、跨库合并和新增草稿代理接口 |
| **ADR-09** | 原生端刷新与跨服务验签 | 1.0 提供 `/api/v1/auth/token/*`；Agent Service 本地验签并透传 Bearer；客户端单飞刷新 | 避免鸿蒙端手工模拟 Cookie + CSRF；本地验签零额外跳数，单飞锁防止并发刷新触发重放撤销 |
| **ADR-10** | 鸿蒙客户端基础架构与双形态融合 | HarmonyOS NEXT 原生 Stage 模型、ArkUI、MVVM + State Management V2、`Navigation + NavPathStack`，双形态共用一端 | 依托官方体系控制复杂度，视觉与业务组件统一；排除第三方路由/状态框架、端侧本地 Agent 与旧 Demo 协议兼容约束 |
| **ADR-11** | 鸿蒙端双通道接入路线 | 普通 REST 走 OpenAPI（`typescript-axios`）+ `@ohos/axios`；AG-UI 流优先复用 `@ag-ui/client` 并扩展 `AbstractAgent` 建设 `HarmonyAgent` | 业务契约自动化并直连 Network Kit 流式能力，避免模拟完整浏览器 Fetch/ReadableStream；第三方依赖兼容性经小型 PoC 核实 |
| **ADR-12** | 单实例会话互斥与上下文无损压缩 | 首阶段采用进程内 `active_threads` 集合做会话互斥；上下文裁剪/摘要仅作用于模型请求视图不改写 Checkpointer 原始历史 | 避免 SSE 长连接耗尽 PG 连接池，保证持久化对话历史完整可回溯 |
