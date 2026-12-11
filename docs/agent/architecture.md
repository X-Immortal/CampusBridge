# CampusBridge 2.0 总体架构设计

**版本：** 1.5 · **更新日期：** 2026-12-11

**用途：** 依据 [2.0 软件需求规格](srs.md) 与 [1.0 系统架构设计](../core/architecture.md)，定义 CampusBridge 2.0 的系统整体拓扑、双服务与客户端职责边界、Agent Harness 核心技术选型、鸿蒙客户端总体选型、业务工具工程、领域知识与本体定位、记忆与数据存储、上下文工程、模型管理、生成式 UI 协议链路、服务集成安全边界与关键架构决策（ADR）。

**详细设计专题：** 总体架构下按模块拆分为四份专题设计文档——[运行时、认证与业务工具设计](design/runtime-and-tools.md)、[记忆、存储与草稿同步设计](design/memory-and-data.md)、[交互协议、生成式 UI 与部署设计](design/interaction-and-ui.md)、[鸿蒙客户端总体架构与技术选型](design/harmonyos-client.md)；远期演进、暂搁置外部核对与第三方库兼容性验证事项记录于 [待决与后续演进事项](open-questions.md)。

## 1. 系统整体架构与服务划分

### 1.1 双后端服务架构（已确定）

CampusBridge 2.0 采用 **独立 Business Service + 独立 Agent Service** 的双后端架构，两者在代码仓库中分目录存放、独立构建与独立部署：业务后端位于 `core-service/`，Python Agent 服务的工程目录为 `agent-service/`。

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
        FastAPI["Python · FastAPI · AG-UI 端点"]
        Harness["Agent Harness<br/>LangChain · LangGraph · Middleware<br/>Tools · Skills · Context · A2UI"]
        SDK["OpenAPI 生成的 Python Business Client"]
        PG[("PostgreSQL + pgvector<br/>Checkpointer · Store/长期记忆 · 向量检索")]
        FastAPI --> Harness
        Harness --> PG
        Harness --> SDK
    end

    LLM["模型供应商<br/>Main Agent · Summarization · Memory · Embedding"]

    HM -->|业务 API / SSE / WS| Gateway
    HM -->|AG-UI 流式事件与交互| Gateway
    Web -->|页面 / 业务 API / SSE / WS| Gateway
    Gateway -->|/api/v1/*（含 /api/v1/ws/chat）| Spring
    Gateway -->|/api/agent/v1/*| FastAPI
    SDK -->|受控 HTTP REST + 用户认证上下文| Spring
    Harness -->|LangChain Model Integrations| LLM
```

### 1.2 三端职责边界

| 组件 | 唯一职责与边界 | 显式禁止越界的行为 |
| --- | --- | --- |
| **Business Service（1.0 Java 后端）** | 维持模块化单体架构，负责用户认证与授权、1 对 1 任务/草稿/申请/履约/争议、托管支付与积分、平台信用与互评、社区与三档内容治理、私聊与站内通知、文件存储及全部核心业务事务一致性，通过 OpenAPI 契约对外提供 REST API | 不因引入 2.0 而拆分为多个业务微服务；不依赖 Agent Service 才能正常运行 |
| **Agent Service（2.0 Python 后端）** | 负责 Agent 推理与执行循环、多模型适配与配置、业务工具注册与调用、Skills 与领域知识管理、会话状态与跨会话长期记忆、上下文工程、A2UI 界面生成与状态协同、AG-UI 流式事件输出及混合主动交互策略 | **严禁直接访问 MySQL 业务库或 Redis 业务会话库**；不得复制维护与 Java 后端脱节的业务状态机或权限规则；不新建重复的用户登录认证体系 |
| **客户端（HarmonyOS 及既有 Web）** | HarmonyOS 原生客户端（ArkTS / ArkUI / MVVM / State Management V2）作为 2.0 主终端，在同一应用内承载传统确定性业务页面与 Agent 智能交互，共享认证、业务组件与 Design Tokens；经 OpenAPI TS SDK（`@ohos/axios`）接入 1.0 业务与 Agent 确定性 REST，经 `@ag-ui/client` + `HarmonyAgent` 接入 AG-UI 流，由 FluidMarkdown 与 AGenUI 承载流式文本与生成式 UI。1.0 Web 客户端（Vue 3）继续承担既有 Web 业务与管理端能力 | 不在客户端实现 Agent Harness 或端侧本地 Agent；不复制服务端业务状态机与权限裁决；前端界面隐藏操作不替代服务端校验；不承担任意动态 HTML/JS 脚本执行 |

### 1.3 当前部署范围与现有实现改造原则

- **云端优先（已确定）**：当前阶段优先建设云端 Agent Harness，不以端侧本地 Agent 或云端/本地混合执行作为主要架构驱动力。
- **独立建设 Agent Service**。1.0 业务服务通过现有接口向 Agent Service 提供业务能力。模型调用、会话与记忆、交互协议由 Agent Service 负责。

## 2. 工程技术栈与框架选型

### 2.1 已基本确定的核心技术栈

| 层次 | 选型 | 职责定位 |
| --- | --- | --- |
| 整体架构 | Business Service + Agent Service | 双独立后端服务，通过受控 HTTP API 协作 |
| 业务后端 | Java 17、Spring Boot 3、Spring Security、MyBatis-Plus、MySQL、Redis | 复用 1.0 确定性业务与存储体系 |
| Agent 语言与 Web 层 | Python、FastAPI、Pydantic | 承载 Agent HTTP/流式接入与数据契约校验 |
| Agent 框架与运行时 | LangChain（`create_agent()` + Middleware）、LangGraph | 模型调用、工具执行循环、结构化输出、State、Checkpointer、Store、Interrupt/Resume 与流式事件 |
| 上层 Harness 组件来源 | Deep Agents（按需复用） | 仅评估复用 Skills、上下文压缩/卸载、任务规划、子 Agent 等独立能力，不采用 `create_deep_agent()` 作为整体架构基础，不 Fork |
| 业务客户端与工具 | OpenAPI → Python SDK + LangChain Tools | 基于 1.0 `docs/openapi.yaml` 生成底层客户端，再封装面向模型的语义工具 |
| 领域知识与本体 | Agent Skills + Markdown References + 既有业务契约 + 必要结构化元数据 | 渐进式披露领域语义与操作知识；当前不引入独立 Ontology Engine 与知识图谱 |
| Agent 数据存储与检索 | PostgreSQL + pgvector | 统一存储会话检查点、长期记忆、用户画像与向量检索；不引入独立向量数据库 |
| 长期记忆管理 | LangGraph Store + LangMem（倾向方案） | Store 负责命名空间与持久化，LangMem 辅助记忆提取、更新与召回 |
| 上下文管理与模型适配 | LangChain Middleware + LangChain Model Integrations | 分类管理上下文；统一接入多家模型供应商并按功能分配模型 |
| 交互协议与生成式 UI | AG-UI（1.0）+ A2UI（v0.9）+ AGenUI + FluidMarkdown | 交互事件协议、声明式 UI 协议、HarmonyOS 原生渲染器与流式富文本分层解耦 |
| 2.0 鸿蒙客户端 | HarmonyOS NEXT、ArkTS/TS 混编、ArkUI、Stage 模型、MVVM、State Management V2、Navigation + NavPathStack | 统一承载传统业务页面与 Agent 交互；OpenAPI (`typescript-axios`) + `@ohos/axios` 接入普通 REST，`@ag-ui/client` + `HarmonyAgent`（扩展 `AbstractAgent`）接入 AG-UI 流；Asset Store Kit 保存刷新凭据 |

### 2.2 配套工程工具与运行时基线（已确定）

首阶段 Agent Service（`agent-service/`）采用 **Python 3.12～3.13**（推荐 3.13）及以下已验证兼容的工程配套工具（精确版本约束见 [运行时、认证与业务工具设计](design/runtime-and-tools.md#12-已验证运行时与依赖版本基线)）：

- `uv`：Python 环境、虚拟环境与依赖锁管理。
- `httpx`：异步 HTTP 客户端与跨服务调用传输层。
- `openapi-python-client`：面向 OpenAPI 3.1.0 自动生成强类型异步 Python Business Client（生成前执行轻量媒体类型与 ASCII Tag 规范化，常规 JSON 端点自动生成，少量带图 `multipart/form-data` 端点手写薄封装）。
- `psycopg[binary,pool]`（v3）：PostgreSQL 异步连接与连接池驱动，适配 LangGraph Checkpointer / Store。
- `SQLAlchemy`、`Alembic`：仅用于管理 Agent Service 自有的业务表与迁移；LangGraph Checkpointer / Store 等由框架管理的表遵循对应框架自身的初始化与演进机制，不强行并入自建 ORM。
- `ag-ui-protocol` + `ag-ui-langgraph`：AG-UI 1.0 事件流、中断恢复与 A2UI v0.9 载荷传输集成。
- `Ruff`、`pytest`：代码检查、格式化与自动化测试。
- `Langfuse`：自托管（Docker Compose）运行链路追踪、Token 成本观测与行为评测，与 LangChain/LangGraph 回调原生集成。

### 2.3 HarmonyOS 客户端核心技术栈与决策状态概要

HarmonyOS 客户端完整技术选型、模块分层、适配链路及 PoC 兼容性验证清单见 [鸿蒙客户端总体架构与技术选型](design/harmonyos-client.md)，此处汇总核心结论：

- **已确定的架构决策**：HarmonyOS NEXT 原生 Stage 模型、ArkUI、MVVM + State Management V2、`Navigation + NavPathStack`；统一双形态客户端与共享组件/Design Tokens；复用 1.0 `/api/v1/auth/token/*` 认证与 Asset Store Kit；采用 `@ohos/axios` + Network Kit 处理普通 REST 与实时通道，采用 AG-UI 1.0 + A2UI v0.9 + AGenUI 承载生成式交互；云端优先且不以旧教学 Demo 的自研协议与手工渲染器为兼容约束。
- **推荐采用的实现方案**：业务侧通过 OpenAPI Generator（`typescript-axios`）自动生成 TS SDK 并经配置/模板接入 `@ohos/axios`；Agent 侧优先复用 `@ag-ui/client` + `@ag-ui/core`，通过扩展 `AbstractAgent` 建设 `HarmonyAgent`（Network Kit `requestInStream` + 增量 UTF-8 解码 + `eventsource-parser` + RxJS）；流式文本优先采用 FluidMarkdown；本地配置使用 ArkData Preferences（RelationalStore 按需引入）；测试采用 Hypium、UiTest 与平台无关 TS 单测。
- **待验证的第三方库兼容性问题**：进入全量页面开发前须通过小型 PoC 验证 `@ag-ui/client` 依赖树及 Polyfill 范围、`typescript-axios` 与 `@ohos/axios`（含 OpenAPI 3.1.0 与 `multipart/form-data`）适配、`FluidMarkdown` / `AGenUI` 在目标 SDK 下的集成与滚动性能，以及 TS/RxJS 到 ArkUI State Management V2 的增量状态桥接（详见 [待决与后续演进事项](open-questions.md#12-鸿蒙客户端第三方库兼容性验证事项)）。

## 3. Agent Service 逻辑模块划分与单向依赖

Agent Service 内部按职责分为六个逻辑层，依赖自上而下保持单向，避免协议层、模型运行时与业务工具耦合：

```mermaid
flowchart TB
    API["接入与协议层<br/>FastAPI · AG-UI 端点 · 认证与请求上下文注入"]
    UI["生成式 UI 与交互协同层<br/>A2UI 构造与更新 · 交互原语 · Interrupt/Resume 协调"]
    Core["Agent Harness 核心层<br/>LangChain Agent · LangGraph Runtime<br/>Context Middleware · Model Registry"]
    Domain["工具与领域知识层<br/>Tool Registry · 精选业务 Tools<br/>Skills (SKILL.md) · Markdown References · 结构化元数据"]
    Memory["记忆与检索层<br/>Checkpointer (PostgresSaver) · Store (LangMem)<br/>结构化/全文/pgvector 检索"]
    Infra["外部集成层<br/>OpenAPI Python Business Client · LangChain Model Integrations"]

    API --> UI
    API --> Core
    UI --> Core
    Core --> Domain
    Core --> Memory
    Core --> Infra
    Domain --> Infra
```

各层核心边界如下：

- **接入与协议层**：校验客户端传入的认证凭据，解析当前用户身份并构造不可由模型改写的运行时上下文；将客户端请求与用户操作映射为 AG-UI 会话/执行事件流。
- **生成式 UI 与交互协同层**：封装面向 Agent 的界面呈现、更新、信息询问与操作确认能力，负责 Agent State、A2UI 数据模型与客户端操作回传之间的映射。
- **Agent Harness 核心层**：以 LangChain `create_agent()` 与 LangGraph 为基础运行主循环，通过 Middleware 编排上下文构造、工具可见集控制、摘要压缩与模型调用策略。
- **工具与领域知识层**：集中注册按业务域拆分的 LangChain Tools，管理纳入 Git 的 Skills 与参考文档，按需向核心层提供领域语义、操作知识与工具集合。
- **记忆与检索层**：独占 PostgreSQL + pgvector 读写权，分别管理短期会话检查点与跨会话长期记忆，提供按用户严格隔离的查询与语义召回。
- **外部集成层**：封装由 1.0 OpenAPI 生成的 Python 业务客户端（负责请求序列化、错误映射、鉴权头透传与追踪透传）及多家 LLM 供应商模型实例。

## 4. 业务工具工程与 1.0 契约接入

### 4.1 从 1.0 OpenAPI 到 Agent Tools 的接入链路（推荐方案）

1.0 业务后端通过 `OpenApiExportTest` 自动维护单一权威契约 [docs/openapi.yaml](../openapi.yaml)（当前为 OpenAPI 3.1.0，共 127 个路径端点，统一前缀声明于 `servers: [{ url: "/api/v1" }]`）。2.0 采用如下分层接入链路：

```text
Java 业务实现（core-service/） → OpenAPI 契约（docs/openapi.yaml） → 自动生成 Python API Client → 语义化 Agent Tools
```

- **底层传输自动化**：利用 `openapi-python-client` 产出强类型 Python API Client，减少手写 HTTP 请求、路径拼接与请求/响应模型带来的重复工作与契约漂移风险。
- **上层工具语义化（已确定）**：严禁将全部 127 个 HTTP 端点机械地 1:1 暴露给模型。管理端接口（`/admin/**`）、认证与账号安全接口（`/auth/**`、`/account/**`）及底层二进制流接口不应作为普通用户 Agent Tool 暴露。Agent Tool 是面向模型推理的业务能力抽象，应具备清晰的名称、描述、参数约束、结果语义与合理粒度——单个 Tool 可封装一个接口，也可按高频复合查询场景编排多个只读接口。
- **工具实现与集中注册**：工具代码按业务领域（任务发现与详情、草稿与发布、招募申请与接单、履约与争议、积分/信用/评价、社区与通知等）分模块组织，通过统一的 Tool Registry 完成注册、元数据管理与运行时调度。工具可被多个 Skills 共享，不在单个 Skill 内重复实现。
- **上下文注入与结果裁剪**：当前用户 ID、角色、实名标记、Bearer Token 与请求追踪号一律通过程序运行时上下文（如 LangChain/LangGraph Runtime Context）注入工具执行函数，绝不定义为模型可自行生成的入参。工具返回结果应面向模型上下文进行摘要或字段裁剪，避免将大型原始 API 响应或无关元数据完整注入对话上下文。

### 4.2 工具与 Skills 关联及动态暴露策略

- **工具注册与暴露分离**：Tool Registry 持有完整业务工具集，单次模型请求可仅暴露当前阶段相关子集。LangChain Middleware 支持动态调整模型请求中的工具定义，也支持模型辅助筛选机制。
- **技能与工具的两种关联**：
  1. 在 `SKILL.md` 中通过工具名称说明用途、调用前置条件与组合用法；
  2. 可通过集中配置或 Skill 元数据声明 Skill 与工具集合的程序映射，实现知识与工具协同加载（该机制属于 CampusBridge 自身 Harness 策略，不假定为 Agent Skills 标准强制能力）。
- **首阶段全量暴露与缓存优先（已确定）**：首阶段面向普通用户精选 26 个核心业务工具并**全量暴露**给主 Agent，既保证工具选择准确率，又维持模型供应商 Prompt Cache 前缀稳定，避免每轮动态重筛带来额外延迟与缓存失效。待后续业务扩展使工具总数超过约 30 个或出现明显选择退化时，再开启按领域动态加载。完整工具清单见 [运行时、认证与业务工具设计](design/runtime-and-tools.md)。

### 4.3 MCP 的定位（已确定）

MCP 是面向外部工具与资源接入的标准化协议，不是内部 Agent 调用自身业务后端的必要前提。CampusBridge Agent Service 与 1.0 Business Service 同属本项目体系，内部业务能力直接通过 Python Business Client 与 LangChain Tools 对接，不强制将全部 1.0 内部 API 包装为 MCP Server。当后续需要接入外部第三方 MCP 工具，或需要将 CampusBridge 能力标准化开放给外部 Agent 时，再按需引入 MCP 集成。

## 5. Ontology 与领域知识工程

### 5.1 对 Ontology 的务实定位（已确定）

在 CampusBridge 2.0 中，Ontology 指对校园互助领域概念、属性、实体关系、操作前置条件与业务规则的显式表达，不等同于独立的本体数据库、知识图谱或通用推理引擎。

1.0 已有的 Java 领域模型、枚举、数据库约束、任务/履约状态机、OpenAPI 契约与 Tool Pydantic Schema 已经承载了绝大多数结构化领域语义与执行约束。因此，2.0 倾向采用：

> **Agent Skills（`SKILL.md`）+ Markdown References + 1.0 既有结构化业务契约 + 必要的轻量结构化元数据**

明确**不将独立 Ontology Engine 作为默认架构组件**，且**当前不引入专用知识图谱数据库（如 Neo4j）或图推理系统**——现有校园业务实体关系已由 1.0 关系型数据库与业务 API 完整表达，暂无大规模多跳图推理需求。

### 5.2 领域语义知识与操作知识的组织方式

在内容上明确区分两类知识，但统一收纳于同一套由 Git 版本管理的 Agent Skills 文件体系中，不分别建设两套知识库：

- **领域语义知识**：业务概念定义（如任务与单次履约分离、`ONLINE` 报酬与积分托管关系、信用五档位与频控）、状态迁移含义、权限与隐私可见性规则。
- **操作知识**：Agent 如何引导特定校园互助需求、如何组合业务工具、何时调用交互草稿与确认面板、如何处理三档审核或不可变任务的取消重发。

目录组织借鉴既有 Agent Skills 渐进式披露模式：`SKILL.md` 承担摘要路由与核心操作指引，详细规则、状态流转与工具使用示例置于 `references/`，由 Agent 按需读取，避免将全部领域文档一次性加载进模型上下文。

### 5.3 结构化元数据的使用边界与知识生成

- **边界原则**：仅面向 LLM 理解的领域知识以 Markdown 维护即可；仅在程序需要直接消费领域语义（例如按对象元数据构造受控 UI、校验 Action 前置条件或满足明确的课程结构化本体交付要求）时，才补充轻量的 YAML/JSON 结构化元数据。严禁在 Agent 侧复制维护一套与 Java 业务后端重复、易发生状态漂移的业务规则副本。
- **从 1.0 业务实现提取知识（推荐方案）**：OpenAPI 只能覆盖接口与类型，无法完整表达状态约束与业务规则。初版 Skills 与领域参考可由 Coding Agent 综合 OpenAPI 契约、Java 实体/枚举/Service、数据库 Schema、业务测试及 1.0 SRS 提取整理，并在 1.0 业务演进时协助核对一致性。

## 6. 记忆体系、知识检索与数据存储

### 6.1 双库分离与数据所有权（已确定）

| 存储引擎 | 唯一写入归属 | 承载数据 |
| --- | --- | --- |
| **MySQL + Redis**（1.0 延续） | Business Service | 全部 1.0 校园互助业务数据、认证刷新会话、登录限流、验证码与 WS 票据 |
| **PostgreSQL + pgvector**（2.0 新建） | Agent Service | Agent 会话检查点、执行状态、结构化用户画像、开放式长期记忆、Embedding 向量及按需引入的校园文档知识库 |

Agent Service 统一使用 PostgreSQL 搭配 `pgvector` 扩展完成关系存储、JSONB 结构化存储、全文检索与向量相似度检索，不额外引入独立向量数据库；1.0 业务数据维持在 MySQL 与 Redis，不因 2.0 建设而迁移。

### 6.2 短期记忆与跨会话长期记忆

- **短期记忆与会话持久化（已确定）**：采用 **LangGraph State + Checkpointer**（PostgreSQL 实现，如 `PostgresSaver`），管理会话消息、当前任务交互状态、暂停中断检查点与恢复过程。系统在设计上严格区分五个概念：**会话（Thread）**、**单次执行（Run）**、**持久化历史记录**、**当前执行状态**、**单次模型请求上下文**，不将其混为一谈。
- **跨会话长期记忆（推荐方案）**：采用 **LangGraph Store** 并倾向结合 **LangMem**。Store 负责基于用户命名空间的跨会话持久化与检索，LangMem 辅助记忆的提取、归纳、冲突更新与召回。所有长期记忆直接存入 PostgreSQL，不为每个用户维护独立 JSON/Markdown 文件：
  - 结构化偏好与画像使用普通列或 `JSONB`，通过精确查询读取；
  - 开放式自然语言记忆结合 `pgvector` 提供语义召回；
  - 记忆写入前须经过筛选与去重，并非所有历史消息都需转化为长期记忆，也并非所有记忆都需向量化；实时业务事实与敏感隐私数据不得作为长期事实固化。

### 6.3 知识与记忆的统一检索定位

2.0 将直接读取、摘要路由、结构化查询、字面文本搜索、全文检索、向量检索与混合检索视为互补的获取手段，而非割裂的子系统。RAG 的本质是按需获取外部相关信息并组织进模型上下文，因此直接复用 LangChain 检索生态与 PostgreSQL 原生能力，不额外引入独立 RAG 框架，也不默认将全部 Skills、领域参考文档或业务数据库全量向量化。

对于向量检索与长文本切分：首阶段用户级记忆规模较小，PostgreSQL + `pgvector` 直接采用**结构化过滤（`user_id`、记忆类别）+ 精确近邻查询**，暂不建立 HNSW/IVFFlat 向量索引，暂不引入中文全文检索分词扩展与 Reranking。后续引入大规模校园文档知识库或记忆规模显著增长后，再按需启用 LangChain 文档切分器、HNSW 索引、中文分词与混合重排，并保持原文与派生索引的单一更新链路。具体存储与记忆模型见 [记忆、存储与草稿同步设计](design/memory-and-data.md)。

### 6.4 各类知识与数据的默认组织方式

| 内容类别 | 存储载体 | 默认获取机制 |
| --- | --- | --- |
| Agent Skills | Git 管理的 Markdown（`SKILL.md`） | 摘要路由、渐进式披露 |
| 领域语义知识 | Git 管理的 Markdown References | 按需直接读取 |
| 必要结构化元数据 | JSON/YAML 或强类型代码定义 | 程序解析、精确查询 |
| 业务工具 | Python、OpenAPI Client、Tool Schema | 集中注册、按需暴露 |
| 会话及执行状态 | PostgreSQL | LangGraph Checkpointer |
| 结构化用户记忆与画像 | PostgreSQL（关系字段 / JSONB） | 按 `user_id` 精确查询 |
| 开放式长期记忆 | PostgreSQL + pgvector | 结构化过滤 + 语义相似度检索 |
| 大规模校园文档知识库（按需） | PostgreSQL + pgvector | 全文、向量或混合检索 |
| 实时业务事实 | 1.0 MySQL / Redis（经 Business Service） | 实时调用 1.0 Business API |

## 7. 上下文工程与模型管理

### 7.1 分类上下文工程

持久化状态保留完整会话与任务演进历史，单次模型请求上下文则按当前任务阶段动态构造；上下文压缩不得等价于删除用户历史记录或破坏关键任务状态。系统按信息类型采用差异化上下文策略：

| 上下文类型 | 管理策略 |
| --- | --- |
| 系统指令 | 保留核心约束，尽量维持前缀稳定以利于缓存复用 |
| 工具定义 | 按需暴露完整 Schema，不得用有损摘要替代参数契约 |
| Skills 与领域知识 | 渐进式披露，按任务阶段加载并在阶段结束后卸载 |
| 长期记忆 | 按当前用户意图与任务上下文动态召回，不常驻全量记忆 |
| 较早历史消息 | 滑动窗口、摘要压缩与关键节点选择性保留 |
| 大型工具返回结果 | 字段裁剪、摘要提炼或外部暂存，避免撑爆上下文窗口 |
| 近期消息 | 尽量原样保留，维持对话连贯性 |
| 当前任务状态与交互草稿 | 结构化保存于 State，按需清晰注入模型请求 |
| 用户授权与关键操作参数 | 确定性结构化保存，严禁依赖有损文本摘要传递 |

实现上直接复用 LangChain v1.5+ 内置中间件（`SummarizationMiddleware`、`ContextEditingMiddleware` + `ClearToolUsesEdit`、`ModelRetryMiddleware`、`ModelFallbackMiddleware`）及可按需复用的 Deep Agents 上下文卸载组件，CampusBridge 侧聚焦信息分类、预算协调与缓存稳定性控制。具体组装顺序、触发阈值与前缀缓存保护规则见 [运行时、认证与业务工具设计第 6 节](design/runtime-and-tools.md#6-模型配置与上下文工程运行策略)。

### 7.2 统一模型适配与按功能配置

- **统一接口（已确定）**：全部模型调用通过 LangChain Model Integrations 统一适配，核心逻辑不直接耦合单一供应商原始 HTTP 协议。集中管理模型名称、供应商、端点地址、认证凭据、推理参数及能力元数据（如是否支持工具调用、结构化输出、前缀缓存），兼顾 OpenAI-compatible 渠道与各供应商实际能力差异。
- **按功能独立配置（已确定）**：允许不同内部功能绑定独立模型配置（可指向同一模型或按成本/延迟选用不同模型），每个功能拥有独立的 Prompt 与最小必要上下文，不无条件共享主 Agent 的完整对话历史：

| 功能角色 | 核心职责 | 是否必选 |
| --- | --- | --- |
| Main Agent | 意图理解、多步推理、工具调用、交互组织（可直接承担生成式 UI 生成） | 必选 |
| Summarization | 历史消息与上下文摘要压缩 | 推荐 |
| Memory Extraction | 跨会话长期记忆提取、归纳与更新 | 推荐 |
| Embedding | 开放式记忆与可选文档的文本向量化 | 推荐 |
| Tool Selection | 候选工具预筛选 | 可选 |
| UI Generation | 专用声明式界面结构生成 | 可选 |
| Reranking | 混合检索结果重排序 | 可选 |

- **单主 Agent + 专用模型组件优先（已确定）**：多个模型调用不等同于 Multi-Agent 架构。首阶段以单一主 Agent 为核心（直接承担声明式生成式 UI 构造），摘要（`summarization`）与记忆提取（`memory_extraction`）配置独立轻量快模型槽位，向量化（`embedding`）使用独立 Embedding 模型槽位，不提前拆分独立的 `ui_generation` 或 `tool_selection` 模型。仅当未来出现需要独立上下文、并行多步工具探索或明确任务委派的复杂场景时，再按需引入子 Agent。重试、故障切换、限流与调用统计优先复用 LangChain 既有机制，当前不另建独立的通用模型网关微服务。

## 8. 生成式 UI 与客户端交互架构

### 8.1 协议与渲染分层（已确定）

CampusBridge 2.0 全面采用标准交互与生成式 UI 协议组合，替代旧有的手工卡片与自研流式协议：

| 层次 | 技术选型 | 职责 |
| --- | --- | --- |
| 交互事件传输层 | **AG-UI（1.0）** | 承载 Agent 运行状态、真实流式文本、工具调用进度、共享状态同步及客户端操作回传事件 |
| 客户端协议适配层 | **`@ag-ui/client` + `HarmonyAgent`（扩展 `AbstractAgent`）** | 复用官方 SDK 的消息拼接、状态补丁与订阅能力，经 Network Kit `requestInStream`、`eventsource-parser` 与 RxJS 完成鸿蒙 SSE 传输适配（待 PoC 兼容性验证） |
| 声明式界面描述层 | **A2UI（v0.9）** | 描述预定义组件树结构、组件属性、数据绑定、增量局部更新与可触发交互动作 |
| 客户端流式文本与原生渲染层 | **FluidMarkdown + AGenUI + ArkUI** | FluidMarkdown 负责增量流式 Markdown 渲染；AGenUI 将 A2UI v0.9 映射为 ArkUI 原生组件与已注册的 7 个 CampusBridge 业务组件 |

```mermaid
sequenceDiagram
    participant User as 用户（HarmonyOS）
    participant UI as ArkUI / AGenUI
    participant Agent as Agent Service（FastAPI / LangGraph）
    participant Biz as Business Service（1.0 REST API）

    User->>UI: 自然语言输入（如“帮我发一个取快递任务”）
    UI->>Agent: AG-UI Run 请求（携带认证凭据与当前草稿状态）
    Agent-->>UI: AG-UI 流式事件（执行状态 / 文本流）
    Agent->>Biz: 实时查询实名状态与积分余额（透传用户身份）
    Biz-->>Agent: 返回实时业务事实
    Agent-->>UI: AG-UI + A2UI 事件（展示/更新任务发布交互草稿界面）
    Note over UI: 用户在表单修改地点（本地临时态）<br/>或发消息要求调整报酬
    User->>UI: 提交修改或点击确认发布
    UI->>Agent: AG-UI Resume / 新交互事件（同步逻辑状态与确认意图）
    Agent->>Biz: 调用 1.0 创建正式任务 API（参数与确认内容一致）
    Biz-->>Agent: 返回正式任务结果（OPEN / PENDING_REVIEW / REJECT）
    Agent-->>UI: AG-UI + A2UI 更新（展示任务结果卡片）
```

### 8.2 Agent 与界面的交互语义及 MVC 状态协同

- **四类核心交互语义**：将生成式 UI 能力封装为 Agent 可调用的交互原语或工具，在语义上区分四类动作——**非阻塞展示信息**、**增量更新已有界面**、**请求用户输入（触发中断）**、**请求用户确认或批准高影响写操作（基于 `HumanInTheLoopMiddleware` 触发中断）**。
- **双通道分离与克制中断**：纯客户端本地交互由客户端直接处理；用户在生成式表单中直接修改并保存任务草稿走**确定性直调接口**（`PUT /api/agent/v1/threads/{threadId}/draft`）直接同步 1.0 `task_drafts` 与 LangGraph State，不经过模型推理；仅自然语言交互、需模型决策的 A2UI `userAction` 以及 `RunAgentInput.resume[]` 中断恢复走 AG-UI SSE 流。
- **MVC 职责分离与四层状态映射**：
  - **Model（状态层）**：严格区分四类状态——① 1.0 业务事实（MySQL 唯一权威）、② Agent 任务状态与已同步交互草稿（LangGraph State / Checkpointer 统一管理）、③ A2UI v0.9 数据模型（`updateDataModel` 绑定投影）、④ 客户端未提交的临时输入态（ArkUI 本地维护）。
  - **View（视图层）**：A2UI v0.9 扁平邻接表组件描述（`createSurface` / `updateComponents` / `updateDataModel` / `deleteSurface`，经 AG-UI `ACTIVITY_SNAPSHOT` / `ACTIVITY_DELTA` 传输）与 AGenUI/ArkUI 原生渲染结果，业务组件与通用 UI 原语均通过受控组件目录组织。
  - **Controller（控制层）**：Agent 动态推理决策、确定性业务工具执行以及客户端确定性事件处理逻辑。
  - 自然语言指令与生成式 UI 表单提交最终均汇聚并修改同一份逻辑任务状态。对于已实名用户的任务起草场景，交互草稿与 1.0 个人任务草稿箱（`task_drafts`）保持**全程实时双向同步**，每次字段修改同步写入 1.0 草稿箱，传统草稿页面与 Agent 会话随时保持一致。对于需要用户确认的高影响写操作，采用 `HumanInTheLoopMiddleware` + 审批防重守卫锁定结构化的 `action`、`state_version` 与待提交参数，恢复执行时直接使用已锁定参数调用 1.0 API，不依赖模型二次拼参。详细线协议与组件目录见 [交互协议、生成式 UI 与部署设计](design/interaction-and-ui.md)。

## 9. 跨服务认证、授权与一致性边界

### 9.1 复用 1.0 认证体系与身份透传

1.0 业务后端采用 Spring Security + 15 分钟 JWT 访问令牌（`Authorization: Bearer <accessToken>`，载荷含 `sub`、`sid`、`role`、`verified`、`exp`）与 7 天 Redis 刷新会话（`CB-REFRESH` Cookie 轮换 + CSRF 双提交）。

2.0 复用 1.0 现有认证体系，不新建独立认证服务，并在 1.0 认证边界补充轻量的原生客户端刷新适配：

1. **原生客户端刷新扩展（已确定）**：1.0 Web 端继续沿用现有的 `CB-REFRESH` Cookie + CSRF 双提交刷新链路；为避免 HarmonyOS 原生端手工模拟浏览器 Cookie/CSRF，在 1.0 Business Service 认证层新增轻量的原生客户端登录/刷新/退出入口，复用同一套 Redis 刷新会话、7 天有效期、原子轮换与防重放撤销逻辑，仅将刷新凭据改为请求体/Header 传递。详细契约见 [运行时、认证与业务工具设计](design/runtime-and-tools.md)。
2. **Agent Service 本地验签与透传（已确定）**：客户端向 Agent Service 发起请求（含首次 Run 与 Interrupt Resume）时携带 `Authorization: Bearer <accessToken>`。Agent Service 共享 1.0 `JWT_SECRET` 在接入层本地验签，提取 `sub`、`sid`、`role`、`verified` 并连同原始 Bearer Token 注入运行时上下文；调用 1.0 Business API 时原样透传该 Bearer Token，由 1.0 强制执行角色、实名资格、对象归属、拉黑与可见性规则。

**长时交互中的凭据边界**：用户 Access Token 有效期为 15 分钟，严禁将 Access Token 持久化写入 LangGraph Checkpoint、长期记忆或模型 Prompt。HarmonyOS 客户端将 `refreshToken` 持久化于 **Asset Store Kit**，`accessToken` 仅驻留内存，并通过全局统一的**单飞刷新锁**收敛来自 Business API 与 Agent API 的并发 `401` 刷新请求（避免因并发携带旧 `refreshToken` 触发 1.0 重放撤销）。当 Agent 因等待用户输入或确认而暂停超过 15 分钟后，客户端在发起 Resume 请求前通过 `/api/v1/auth/token/refresh` 获取新令牌并随 Resume 请求传入。

### 9.2 写操作授权绑定与幂等保护

- **双重防线**：Agent 侧通过工具权限筛选、前置业务条件提示与关键写操作确认弹窗降低误操作风险；Business Service 始终承担最终权限校验、状态迁移校验、托管资金冻结/结算与数据库行锁并发控制。
- **幂等与防重**：1.0 业务后端已对抢单、选人、签到、审批、裁决等单据级状态迁移提供锁与唯一约束保护；对于“创建正式任务”“发布社区帖子”“提交回复”等无自然业务主键的新建类写操作，须在详细设计阶段约定防重机制（如结合交互草稿 ID、1.0 `task_drafts` 一步发布删除语义或请求幂等键），防止模型重试或 LangGraph Resume 导致重复发单与重复冻结积分。

## 10. 关键架构决策记录（ADR）

| 编号 | 决策主题 | 最终决定 | 核心理由与显式排除方案 |
| --- | --- | --- | --- |
| **ADR-01** | 服务拆分形态 | 保持 1.0 Java 业务后端为模块化单体，新建独立 Python Agent Service | 隔离确定性业务事务与 AI 编排生态，业务后端不依赖 Agent 可独立运行；排除将 1.0 拆分为多微服务，也排除继续在 Java 单体内手工维护复杂 Agent 编排 |
| **ADR-02** | Agent 运行时框架 | 选用 LangChain（`create_agent()` + Middleware）+ LangGraph + FastAPI + Pydantic；按需复用 Deep Agents 组件 | 成熟复用模型适配、工具循环、State/Checkpointer、Store、Interrupt/Resume 与流式能力；排除自研完整 Agent Loop，也排除整套采用 `create_deep_agent()` 作为业务架构基础 |
| **ADR-03** | 内部业务工具接入 | `OpenAPI → Python SDK → 精选 LangChain Tools` | 借助 1.0 OpenAPI 降低契约维护成本，同时保留面向模型的工具语义抽象与裁剪；排除将 127 个端点 1:1 暴露给模型，也排除强制将内部 API 全量封装为 MCP Server |
| **ADR-04** | 领域知识与本体方案 | Agent Skills + Markdown References + 1.0 既有契约 + 必要轻量结构化元数据 | 以渐进式披露满足 LLM 领域理解，优先复用 1.0 模型与校验避免规则双写漂移；排除引入独立 Ontology Engine 与 Neo4j 等知识图谱数据库 |
| **ADR-05** | Agent 数据与向量存储 | Agent Service 独占 PostgreSQL + pgvector；1.0 保留 MySQL + Redis | 统一承载 Checkpointer、Store、JSONB 画像、全文与向量检索，数据所有权清晰；排除引入独立向量数据库，也排除跨服务直连业务库或迁移 1.0 业务数据 |
| **ADR-06** | 生成式 UI 协议栈 | 采用 AG-UI + A2UI + AGenUI（HarmonyOS 原生渲染） | 清晰分离交互传输、声明式界面描述与原生组件渲染三层职责，支持受控业务组件与可组合界面共存；排除继续围绕既有自研协议/渲染器打补丁，也排除动态执行任意 HTML/JS |
| **ADR-07** | 单主 Agent 与多模型分工 | 单一主 Agent + 按功能配置的专用 LLM 组件 | 满足成本、延迟与上下文隔离需求，避免为了多模型调用强行引入高复杂度的 Multi-Agent 编排；仅在确有并行自治需求时再按需引入子 Agent |
| **ADR-08** | 交互草稿与 1.0 草稿箱同步 | 已实名用户采用全程实时双向同步（每次修改同步 1.0 `task_drafts`） | 确保用户在 Agent 对话与传统草稿箱页面之间切换时始终看到最新草稿，且发布时可直接复用 `POST /task-drafts/{draftId}/publish` 一步转正并天然防重 |
| **ADR-09** | 原生端刷新与跨服务验签 | 1.0 新增原生客户端刷新入口；Agent Service 共享 `JWT_SECRET` 本地验签并透传 Bearer | 避免 HarmonyOS 原生端手工维护浏览器式 Cookie+CSRF；本地验签零额外网络跳数，同时完全保留 1.0 刷新会话轮换、撤销与业务权限最终裁决权 |
| **ADR-10** | 鸿蒙客户端基础架构与双形态融合 | 采用 HarmonyOS NEXT 原生 Stage 模型、ArkUI、MVVM + State Management V2 与 `Navigation + NavPathStack`，在同一应用内统一承载传统页面与 Agent 交互；业务组件与 Design Tokens 全局复用 | 依托鸿蒙官方体系控制架构复杂度，避免割裂为两套视觉或双应用；明确排除第三方路由/全局状态框架、端侧本地 Agent、WebView 承载主对话以及对教学 Demo 旧协议的强制兼容 |
| **ADR-11** | 鸿蒙端双通道接入与流式渲染路线 | 普通 REST 走 OpenAPI Generator（`typescript-axios`）+ `@ohos/axios`；AG-UI 流优先复用 `@ag-ui/client` 并扩展 `AbstractAgent` 建设 `HarmonyAgent`（Network Kit `requestInStream` + `eventsource-parser` + RxJS）；流式文本采用 FluidMarkdown，动态界面采用 AGenUI | 业务契约自动化并直接复用原生传输能力，避免为移植 `HttpAgent` 模拟完整浏览器 Fetch/ReadableStream 运行时，也不默认 Fork 或从零自研 AG-UI Client；第三方库依赖树与目标 SDK 适配经小型 PoC 验证确认 |
