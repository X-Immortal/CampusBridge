# CampusBridge 2.0 总体架构设计

**版本：** 1.14 · **更新日期：** 2026-12-28

校园助手采用单主 Agent。模型根据用户目标决定如何查证、比较、表达和行动。Agent Harness 通过通用推理循环提供**消息与上下文、生成式 UI、工具执行**三类能力。1.0 业务服务管理校园互助记录并裁决业务请求。

业务与授权规则见 [2.0 需求规格](srs.md)，上下文管理见[上下文工程设计](design/context-engineering.md)。客户端交互与技术方案分别见[鸿蒙客户端产品设计](harmonyos-product-design.md)和[鸿蒙客户端架构](harmonyos-client.md)。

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

### 1.2 三端职责与数据归属

| 组件 | 职责 | 管理的数据 |
| --- | --- | --- |
| Business Service（1.0） | 提供业务 API，按账号、角色、资源归属及当前状态处理请求，在写事务内核对版本与目标记录 | MySQL 中的业务记录、Redis 中的会话与实时通道数据、受控文件 |
| Agent Service（2.0） | 向模型提供对话上下文、领域知识和工具，向客户端输出消息与界面，按用户设置检查授权 | PostgreSQL 中的会话与检查点、账号设置、长期记忆及写入记录 |
| 客户端 | 鸿蒙端共享登录身份和业务组件，传统页面、草稿编辑器和图片读写直连 1.0。Web 承担 1.0 用户业务与管理后台 | 页面导航、阅读位置、本地输入和渲染状态 |

### 1.3 部署范围

首阶段采用云端单实例 Agent Service 和单 PostgreSQL（`pgvector`）。两套后端通过 HTTP API 协作。1.0 业务页面在助手离线时仍可独立使用。

## 2. 核心技术选型

### 2.1 服务端核心技术栈

| 层次 | 选型 | 决策级别 | 职责定位 |
| --- | --- | --- | --- |
| 整体架构 | Business Service + Agent Service | 已确定 | 双独立后端服务，通过受控 HTTP API 协作 |
| 业务后端 | Java 17、Spring Boot 3、Spring Security、MyBatis-Plus、MySQL、Redis | 已确定 | 复用 1.0 确定性业务与存储体系 |
| Agent 语言与 Web 层 | Python（3.12～3.13）、FastAPI、Pydantic、`uv` | 已确定 | 承载 Agent HTTP/SSE 接入、依赖锁定与数据校验 |
| Agent 运行时 | LangChain（`create_agent()` + Middleware）、LangGraph | 已确定 | 推理循环、工具调用、State、Checkpointer、Store、Interrupt/Resume 与流式事件 |
| 业务客户端与工具 | OpenAPI → `openapi-python-client` + LangChain Tools | 已确定 | 基于 `docs/openapi.yaml` 自动生成底层客户端，封装语义化工具 |
| 领域知识 | Agent Skills（`SKILL.md`）+ Markdown References + 1.0 既有契约 | 已确定 | 按需提供业务概念、规则与工具用法 |
| Agent 数据与检索 | PostgreSQL + `pgvector`、`psycopg`（v3）、SQLAlchemy、Alembic | 已确定 | 承载框架表、应用记录与向量检索 |
| 长期记忆 | LangGraph Store + LangMem | 推荐方案 | 按用户命名空间存储结构化画像与开放式长期记忆 |
| 模型适配与观测 | LangChain Model Integrations、Langfuse（自托管）、Ruff、pytest | 已确定 | 多供应商按功能配置、链路追踪与分级自动化验证 |
| 交互协议与生成式 UI | AG-UI（1.0）+ A2UI（v0.9）+ AGenUI + FluidMarkdown | 已确定 | 事件流、声明式界面描述、鸿蒙原生渲染与流式富文本分层解耦 |

### 2.2 HarmonyOS 客户端选型概要

完整技术选型、决策分级与 PoC 验证项见 [鸿蒙客户端总体架构与技术选型](harmonyos-client.md)：

- **已确定**：HarmonyOS NEXT 原生 Stage 模型、ArkUI、ArkTS/TS 混编、MVVM + State Management V2、`Navigation + NavPathStack`；共享业务组件与 Design Tokens；复用 1.0 `/api/v1/auth/token/*` 与 Asset Store Kit；`@ohos/axios` + Network Kit 处理 REST 与实时通道，AG-UI 1.0 + A2UI v0.9 + AGenUI 承载生成式 UI。
- **推荐方案**：OpenAPI Generator（`typescript-axios`）自动生成业务 SDK 并接入 `@ohos/axios`；优先复用 `@ag-ui/client` + `@ag-ui/core`，扩展 `AbstractAgent` 建设 `HarmonyAgent`（Network Kit `requestInStream` + 增量 UTF-8 解码 + `eventsource-parser` + RxJS）；流式文本采用 FluidMarkdown；本地配置用 ArkData Preferences（RelationalStore 按需引入）。
- **待验证**：进入全量页面开发前通过小型 PoC 验证 `@ag-ui/client` 依赖树与 Polyfill 范围、`typescript-axios` 适配 `@ohos/axios`、`FluidMarkdown` / `AGenUI` 目标 SDK 兼容性与性能，以及 TS/RxJS 到 ArkUI State Management V2 的增量桥接（见 [待决与后续演进事项](open-questions.md#12-鸿蒙客户端第三方库兼容性验证事项)）。

## 3. Agent 的协作方式

用户消息进入会话后，模型结合上下文决定下一步。一次执行可以直接答复，也可以多次调用工具，依据返回结果调整判断。业务任务在 1.0 中持续存在，用户可以从任意会话继续处理，也可以在同一会话里比较多项任务。

```mermaid
flowchart LR
    User["用户"] -->|文字、表单答复、页面引用| Input["消息与上下文"]
    Input --> Model["主模型"]
    Skills["领域知识与记忆"] --> Input
    Model -->|文字或界面描述| Output["流式消息与生成式 UI"]
    Output --> User
    Model -->|工具调用| Tools["工具执行与授权"]
    Tools -->|结果| Input
    Tools <-->|待确认的调用与用户决定| User
    Tools <-->|业务 API| Business["1.0 业务服务"]
```

用户从任务详情问“我六点下课，来得及吗？”时，任务引用说明用户指的是哪条记录。模型可以结合约定和个人待办判断时间冲突，选择用一句话说明原因或列出时间对比。用户接着说“那看看别的”，模型可以沿用空闲时间查找其他任务。

### 3.1 消息与上下文

会话按时间保存交流内容。运行时为本次模型调用组织消息、相关引用、工具结果、领域知识与记忆。

| 来源 | 表达的内容 |
| --- | --- |
| 自然语言输入、生成式表单提交 | 用户的请求、补充和修正。表单答复携带字段值及来源，作为一条结构化用户消息参与推理 |
| 业务页面、列表或卡片 | 附在输入上的记录标识和所见版本，用于理解“这条”“第二位”等指代 |
| Skills 与参考资料 | 业务概念、适用条件、操作后果及工具用法 |
| 历史消息与长期记忆 | 用户的偏好、经历和先前讨论过的内容 |
| 业务工具结果 | 1.0 当前可见的记录和实际办理结果 |

### 3.2 生成式 UI

模型可在回复中穿插文字、业务组件和组合表单。服务端按 [A2UI 组件目录](../../agent-service/src/campusbridge_agent/ui/campus_catalog.json)校验描述，客户端用原生组件渲染。表单可以像普通消息一样留在对话中，用户可以当场提交、改用文字或继续讨论其他问题。

客户端处理展开、输入和页面导航。草稿编辑器直接向 1.0 保存，用户发给助手的内容进入会话。涉及授权的面板由工具执行层根据拟提交内容生成。

### 3.3 工具执行

业务工具围绕用户可以办理的事项封装。模型选择工具并提供业务参数，运行时注入身份、检查授权、执行调用并返回结果。工具负责对接业务契约，1.0 负责业务状态迁移。一次调用的确认结果只决定这次调用是否执行。

### 3.4 模块依赖

```mermaid
flowchart TB
    API["接入与协议 api"] --> UI["界面校验与事件适配 ui"]
    API --> Core["推理循环与运行时 harness"]
    API --> Memory["会话、记忆与写入记录 memory"]
    UI --> Core
    Core --> Domain["业务工具与领域知识 tools / skills"]
    Core --> Memory
    Core --> Infra["业务客户端与模型适配 clients / models"]
    Domain --> Infra
```

接入层负责身份解析、请求校验和流式传输。界面层将模型输出与工具确认请求转换为客户端事件。各层共用类型、身份上下文、错误与配置定义。

## 4. 核心机制与跨端契约

### 4.1 业务工具与领域知识

- **工具与知识**。基于 [1.0 OpenAPI](../openapi.yaml) 生成 Python 客户端，封装用户侧业务工具，负责参数格式、身份透传、结果筛选与错误转译。认证、管理与二进制传输由对应业务端承担。模型按需加载 `agent-service/skills/` 中的知识与参考资料。
- **查询与分页**。待办与未读通知分别查询。列表按输出容量选择页大小，连续翻页保持筛选、排序与页大小一致。摘要保留整页条目，需要更细信息时按对象读取详情。
- **业务引用**。写入按 [1.0 版本回传约定](../core/api-guide.md#4-并发防冲突与版本回传约定)携带决策依据。保存已有草稿、删除或发布草稿使用 `draftVersion`，招募期编辑、接单、申请和选人使用 `termsVersion`，选人还绑定具体申请。验收与退回使用发布者账号和本轮 `proofId`。图片由客户端按当前权限读取，助手依据可见文字和业务引用判断。

### 4.2 存储、记忆与上下文工程

LangGraph Checkpointer 保存会话执行状态，Store 按账号保存长期记忆，应用维护会话索引、账号设置与写入记录。1.0 草稿箱是草稿的唯一数据源，表单和对话各自按所见版本保存。冲突时按 [FR-AGENT-06](srs.md#45-生成式-ui-与自然语言协同)保留双方内容。

上下文压缩仅影响模型本次收到的内容，会话保留完整历史。长期记忆可以包含历史业务信息，当前业务事实通过 1.0 工具获取。记忆的隐私边界见 [FR-AGENT-03](srs.md#43-个性化与多层记忆)。主模型、摘要、记忆提取和向量化可分别配置。压缩、缓存和检索策略见[上下文工程设计](design/context-engineering.md)。

### 4.3 会话交互与工具授权

#### 消息传输与恢复

Agent Service 的接口前缀为 `/api/agent/v1`。会话、助手设置与记忆管理使用 REST，执行使用 AG-UI 1.0 SSE。

| 用途 | 接口与语义 |
| --- | --- |
| 会话管理 | `POST /threads`、`GET /threads`、`GET /threads/{threadId}`、`DELETE /threads/{threadId}` |
| 会话输入 | `POST /threads/{threadId}/runs/stream`。每次请求携带新增用户消息、`forwardedProps.userAction` 或 `resume` 之一。文字与表单答复在进入模型前统一为用户消息。授权决定关联具体工具调用 |
| 停止 | `POST /threads/{threadId}/runs/{runId}/cancel`。停止当前生成及尚未发出的调用，已发出的写入按业务结果处理 |
| 助手设置 | 客户端按登录账号读取和保存确认开关。只有用户在原生设置页的操作可以更改授权 |
| 长期记忆 | `GET /memories`、`PATCH /memories/profile`、`DELETE /memories/{memoryId}` |
| 健康检查与响应 | `GET /health`。非流式接口沿用 1.0 的 `code`、`message`、`data`、`meta.requestId` 响应结构 |

模型文字随实际生成进度发送，界面经 `ACTIVITY_SNAPSHOT` 下发。会话详情以 `before`、`limit` 分页返回正序 `timeline`，包括文字消息（`message`）、结构化用户消息（`form_reply`）和界面快照（`surface`），以 `hasMore` 和 `nextBefore` 衔接历史。相同界面标识对应最新快照。恢复时按时间线还原对话，按服务端记录显示仍有效的待确认调用。

#### 授权与写入

运行时在调用业务工具前，依据[用户委托与操作确认](srs.md#51-用户委托与操作确认)中的操作范围和当前账号的“重要操作执行前确认”设置检查授权。开关默认开启，手动关闭后，助手可按委托直接执行重要操作。

需要确认时，服务端保存拟执行的调用及其依据，向用户展示对象、内容和后果。等待期间，用户发来的普通消息和表单答复照常参与推理。用户通过面板提交的 `approve` 或 `reject` 经 `resume` 定位具体调用。服务端核对账号、会话、调用标识与参数后，按原内容执行或返回拒绝结果。后续交流若改变该次调用的目标或参数，原提议失效。

直接执行与经确认执行共用以下写入规则。

- **版本校验**由 1.0 在写事务中完成。发生冲突时，原调用结束，助手依据最新业务记录重新判断。选人和验收的决定只适用于原申请或原凭证。
- **执行防重**按账号、会话和同一次写入的稳定标识记录结果。重试和恢复沿用原标识。已经成功时复用结果，明确未发出或收到认证拒绝时可在恢复后重试，业务拒绝时反馈原因。读超时或服务端错误导致结果不明时保留记录，暂停重发并提示核对业务结果。

### 4.4 跨服务认证与并发控制（已确定）

- **原生刷新认证**：1.0 保留 Web 的 Cookie + CSRF 链路，并对外提供平行的 `/api/v1/auth/token/{login,refresh,logout}`（复用同一 Redis 7 天刷新会话、原子轮换与重放撤销）。HarmonyOS 端将 `refreshToken` 存于 **Asset Store Kit**，`accessToken` 仅驻留内存，通过全局**单飞刷新锁**避免双通道并发 `401` 触发重放撤销。
- **本地验签与透传**：Agent Service 共享 1.0 `JWT_SECRET` 本地验签 `HS256` JWT，将 `user_id`、`session_id`、`role`、`verified` 与原始 Bearer Token 注入不可变运行时上下文，调用 1.0 时原样透传，严禁将 Token 持久化写入 Checkpointer、记忆或日志。
- **单实例下同一会话的生成请求串行执行**，流结束时释放占用。待确认的调用随会话保存，用户可继续发送消息。数据库连接按读写需要借用和归还。

## 5. 关键架构决策记录（ADR）

| 编号 | 决策 | 依据 |
| --- | --- | --- |
| **ADR-01** | 1.0 Java 模块化单体与 Python Agent Service 独立部署 | 业务事务与模型运行各自独立，助手故障时传统页面仍可用 |
| **ADR-02** | LangChain `create_agent()` 与 Middleware、LangGraph、FastAPI、Pydantic | 复用工具循环、模型适配、持久化与中断恢复，模型根据用户目标决定行动 |
| **ADR-03** | OpenAPI 生成 Python SDK，按用户可办理的事项封装工具 | 契约与业务服务同步，工具提供适合模型的参数和结果 |
| **ADR-04** | Skills、Markdown References 与 1.0 业务契约 | 领域知识按需加载，业务裁决集中在 1.0 |
| **ADR-05** | Agent Service 使用 PostgreSQL 与 `pgvector` | 会话、记忆与向量检索共用存储，业务数据经 1.0 接口读取 |
| **ADR-06** | AG-UI 1.0、A2UI v0.9、AGenUI 与 FluidMarkdown | 流式事件、原生组件渲染和富文本各自独立，表单答复与文字共用消息语义 |
| **ADR-07** | 单主 Agent 与按功能配置的模型 | 主模型统一决策，摘要、记忆提取和向量化按成本与时延选择模型 |
| **ADR-08** | 1.0 草稿箱统一保存，表单直连，助手按引用与版本编辑 | 对话和业务页面可交替编辑同一份草稿，冲突时保留双方输入 |
| **ADR-09** | 1.0 原生令牌认证，Agent Service 本地验签并透传，客户端单飞刷新 | 两种入口共用账号权限，避免并发轮换刷新令牌 |
| **ADR-10** | HarmonyOS NEXT、ArkUI、MVVM、State Management V2 与原生导航 | 传统业务与助手共享组件、身份与导航体系 |
| **ADR-11** | 业务 REST 走 OpenAPI SDK，AG-UI 流优先扩展 `AbstractAgent` | 分别复用业务契约和流式事件处理，适配鸿蒙网络能力 |
| **ADR-12** | 单实例按生成请求互斥，压缩仅作用于模型输入 | 保留完整对话，等待用户时可继续交流，长连接按需使用数据库资源 |
