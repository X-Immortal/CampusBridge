# CampusBridge 2.0 总体架构设计

**版本：** 1.41 · **更新日期：** 2027-01-01

Agent Service 管理会话、Canvas、账号设置和长期记忆。校园助手采用单主 Agent。模型根据用户目标决定如何查证、比较、表达和行动。Agent Harness 通过通用推理循环提供**消息与上下文、生成式 UI、工具执行**三类能力。1.0 业务服务管理校园互助记录并裁决业务请求。

业务与授权规则见 [2.0 需求规格](srs.md)，上下文管理见[上下文工程设计](design/context-engineering.md)。Web 端见[助手产品设计](web-product-design.md)和[接入架构](web-client.md)，鸿蒙端见[鸿蒙客户端产品设计](harmonyos-product-design.md)和[鸿蒙客户端架构](harmonyos-client.md)。

## 1. 系统整体架构与三端职责

### 1.1 双后端服务拓扑

业务服务（`core-service/`）和助手服务（`agent-service/`）独立构建、存储和部署，通过 HTTP API 协作。

```mermaid
flowchart TB
    subgraph Clients["客户端"]
        HM["HarmonyOS 客户端<br/>ArkTS · ArkUI · MVVM · State V2<br/>@ag-ui/client · FluidMarkdown · AGenUI"]
        Web["Web 客户端<br/>Vue 3 · TypeScript · Pinia<br/>@ag-ui/client · markstream-vue · Lit"]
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
        Harness["Agent Harness<br/>LangChain · LangGraph · Middleware<br/>Tools · Skills"]
        Canvas["Canvas Service"]
        Memory["Memory Service · Mem0 OSS"]
        SDK["OpenAPI 生成的 Python Business Client"]
        PG[("PostgreSQL + pgvector<br/>Checkpointer · 会话与设置 · Canvas · Mem0")]
        FastAPI --> Harness
        FastAPI -->|Canvas API| Canvas
        Harness -->|Canvas 工具| Canvas
        FastAPI -->|清空账号记忆| Memory
        Harness -->|记忆中间件、工具与运行钩子| Memory
        Memory --> PG
        Canvas --> PG
        Harness --> PG
        Harness --> SDK
    end

    LLM["模型供应商<br/>主模型（图文推理与摘要）· 记忆提取 · 向量化"]

    HM -->|业务 API / 图片读写 / SSE / WS| Gateway
    HM -->|会话管理 / Canvas API / AG-UI 流式交互| Gateway
    Web -->|页面 / 业务 API / WS / SSE / 助手 REST 与 AG-UI| Gateway
    Gateway -->|/api/v1/*（含 /api/v1/ws/chat）| Spring
    Gateway -->|/api/agent/v1/*| FastAPI
    SDK -->|受控 HTTP REST + 用户 Bearer 透传| Spring
    Harness -->|推理与摘要| LLM
    Memory -->|提取与向量化| LLM
```

### 1.2 三端职责与数据归属

| 组件 | 职责 | 管理的数据 |
| --- | --- | --- |
| Business Service（1.0） | 提供业务 API，按账号、角色、资源归属及当前状态处理请求，在写事务内核对版本与目标记录 | MySQL 中的业务记录、Redis 中的会话与实时通道数据、受控文件 |
| Agent Service（2.0） | 提供助手对话与协同编辑，向模型提供上下文、领域知识和工具，按用户设置检查授权 | PostgreSQL 中的会话与检查点、Canvas、账号设置和长期记忆 |
| 客户端 | Web 用户端与鸿蒙端通过 1.0 办理业务和读写业务附件，通过 2.0 进行助手对话与协作编辑。管理后台由 Web 承载 | 页面导航、阅读位置、本地输入和渲染状态 |

### 1.3 部署范围

首阶段采用云端单实例 Agent Service 和单 PostgreSQL（`pgvector`）。两套后端通过 HTTP API 协作。1.0 业务页面在助手离线时仍可独立使用。

## 2. 核心技术选型

### 2.1 服务端核心技术栈

| 层次 | 选型 | 职责 |
| --- | --- | --- |
| 业务服务 | Java 17、Spring Boot、Spring Security、MyBatis-Plus、MySQL、Redis | 账号、业务规则、事务、实时通知与私信 |
| 助手服务 | Python、FastAPI、Pydantic、`uv` | HTTP 与 SSE 接入、请求校验、依赖管理 |
| Agent 运行时 | LangChain `create_agent()`、LangGraph | 单主模型的工具循环、流式事件、检查点与中断恢复 |
| 领域能力 | LangChain Tools、`openapi-python-client`、Agent Skills | 按 [1.0 OpenAPI](../openapi.yaml) 生成业务客户端。业务工具、助手基础工具和 Skills 索引常驻。记忆工具随账号开关提供，技能正文与参考资料按需读取 |
| 会话与应用数据 | PostgreSQL、LangGraph PostgreSQL Checkpointer、`DeltaChannel`、psycopg、SQLAlchemy Core、Alembic | 框架管理消息增量、快照与执行恢复，应用管理会话索引、待处理输入、Canvas 和账号设置 |
| 长期记忆 | [Mem0 OSS](https://docs.mem0.ai/components/vectordbs/dbs/pgvector)（`mem0ai`）与 PostgreSQL `pgvector` | 按账号管理自然语言记忆，支持后台批量提取、会话首次召回和模型主动读写 |
| 模型与观测 | LangChain 模型集成、自托管 Langfuse | 供应商适配、模型和工具调用追踪、用量与延迟分析 |
| 工程验证 | Ruff、Pyright、pytest、场景评测 | 代码与类型检查、单元与业务集成测试、助手行为验证 |

**中间件按能力接入同一个 Agent。** LangChain 按工具调用提供逐次审批。Deep Agents 提供技能索引、只读文件工具和单级滚动摘要。运行时将新增输入及其附加信息按序写入会话。中间件复用会话中的摘要和消息，在本次模型输入末尾提供当前时间。

| 能力 | 采用的中间件 | 配置边界 |
| --- | --- | --- |
| 技能与历史检索 | Deep Agents `SkillsMiddleware`、`FilesystemMiddleware` | 技能索引常驻。模型通过[只读文件工具](design/context-engineering.md#12-虚拟文件系统与历史检索)查找和阅读共享资料及本会话归档 |
| 长对话 | Deep Agents `SummarizationMiddleware` | 消息及工具结果依次追加，接近输入上限时主模型生成[滚动摘要](design/context-engineering.md#2-单级滚动摘要)，框架按摘要覆盖位置恢复后续原文 |
| 工具审批 | LangChain [`HumanInTheLoopMiddleware`](https://reference.langchain.com/python/langchain/agents/middleware/human_in_the_loop/HumanInTheLoopMiddleware) | 按账号设置与工具范围逐次确认，`interrupt_mode="per_call"` |
| 账号长期记忆 | `memory` 模块提供的 LangChain 中间件 | 按运行上下文中的账号配置提供记忆工具，首次召回的内容随会话保存。运行钩子将对话活动交给模块内部调度 |

主模型推理或摘要请求失败时，本次执行直接返回错误。会话保留已输出的回复和实际工具结果，用户可以点击继续或发送新消息。

### 2.2 客户端选型概要

Web 用户端沿用 Vue 3、TypeScript、Pinia、Vue Router 和 Element Plus。Axios 负责普通 REST 请求，AG-UI 的 `HttpAgent` 负责流式执行。详见[Web 助手接入架构](web-client.md)。

原生 Stage 应用使用 ArkTS 与 TypeScript 混编、ArkUI、MVVM、State Management V2 和 `Navigation`。业务 SDK 由 OpenAPI Generator 的 `typescript-axios` 模板生成，接入 `@ohos/axios`。助手流通过 Network Kit、`eventsource-parser` 和 RxJS 连接 AG-UI 客户端。详见[鸿蒙客户端架构](harmonyos-client.md)。

### 2.3 助手通信与生成式 UI

| 分工 | Agent Service | 鸿蒙客户端 | Web 用户端 |
| --- | --- | --- | --- |
| AG-UI 事件传输 | [`ag-ui-protocol`](https://pypi.org/project/ag-ui-protocol/) 提供消息、事件类型与编码，[`ag-ui-langgraph`](https://pypi.org/project/ag-ui-langgraph/) 将图执行转换为事件流 | `@ag-ui/client` 与 `@ag-ui/core` 处理协议，`HarmonyAgent` 适配鸿蒙网络 | `@ag-ui/client` 与 `@ag-ui/core` 处理浏览器端 HTTP 事件流及消息 |
| A2UI 声明与渲染 | 官方 [`a2ui-agent-sdk`](https://pypi.org/project/a2ui-agent-sdk/) 负责组件目录、协议解析、校验与 Surface 操作 | AGenUI（`@agenui/agenui`）负责原生渲染、双向绑定与局部更新 | `@a2ui/web_core` 管理 Surface 与绑定，`@a2ui/lit` 渲染 Web Components |
| 对话与应用控件 | 输出流式文字、问题和工具审批请求 | FluidMarkdown 渲染文字，ArkUI 承载会话、提问卡片和可信确认面板 | `markstream-vue` 渲染文字，Vue 承载会话、提问卡片和可信确认面板 |

组件目录提供可独立组合的布局、文字、输入和操作控件。优先复用 A2UI SDK 的基础组件，按两端实际支持的控件扩展。目录描述单个组件的属性、绑定和交互能力，各端负责渲染与交互。

助手服务将 A2UI 消息装入 AG-UI 事件并标明展示位置。客户端按 [A2UI v0.9.1](https://a2ui.org/specification/v0.9.1-a2ui/) 的数据绑定与回传约定传递交互和编辑数据。

## 3. Agent 的协作方式

用户消息进入会话后，模型结合上下文决定下一步。一次执行可以直接答复，也可以多次调用工具，依据返回结果调整判断。业务任务在 1.0 中持续存在，用户可以从任意会话继续处理，也可以在同一会话里比较多项任务。

```mermaid
flowchart LR
    User["用户"] -->|图文消息、表单答复、业务对象引用| Input["消息与上下文"]
    Input --> Model["主模型"]
    Skills["Skills 索引"] --> Input
    Model --> Files["只读文件工具"]
    Files -->|领域资料、历史原文和图片| Input
    Memory["Memory Service"] -->|开启后首次召回| Input
    Model -->|按账号开关提供| MemoryTools["记忆工具"]
    MemoryTools <--> Memory
    MemoryTools -->|结构化结果| Input
    Model -->|文字或界面描述| Output["流式消息与生成式 UI"]
    Output --> User
    Model -->|工具名与参数| Auth["授权中间件"]
    Auth <-->|按需确认| User
    Auth -->|执行| Tools["1.0 业务工具"]
    Model --> CanvasTools["Canvas 工具"]
    CanvasTools <--> Canvas["Canvas Service"]
    User <-->|Canvas API| Canvas
    CanvasTools -->|结构化结果| Input
    Tools <-->|参数与响应| SDK["OpenAPI 生成的 SDK"]
    SDK <-->|HTTP| Business["1.0 业务服务"]
    Tools -->|结构化结果| Input
```

用户从任务详情问“我六点下课，来得及吗？”时，任务引用说明用户指的是哪条记录。模型可以结合约定和个人待办判断时间冲突，选择用一句话说明原因或列出时间对比。用户接着说“那看看别的”，模型可以沿用空闲时间查找其他任务。

### 3.1 消息与上下文

会话按 LangGraph 消息通道的顺序保存交流内容。模型结合对话、工具结果、领域知识与记忆理解指代。同步提问恢复时，模型从原对话和本次答复中判断用户的选择。

[图文消息](api-guide.md#23-图文消息)使用 AG-UI 内容块。Agent Service 将用户发送的文字和图片按顺序放入 LangChain `HumanMessage`。图片读取工具把图片放入与调用配对的 `ToolMessage`。两种消息共用[多模态上下文与增量持久化](design/context-engineering.md#11-多模态消息与增量持久化)。用户消息中的图片按原顺序返回客户端。图片工具的完整结果供模型使用，客户端收到[读取回执与图片引用](api-guide.md#24-业务图片读取回执)。

[业务对象引用](api-guide.md#21-业务对象引用)是用户消息的有序附件。客户端将[从业务页带入或在助手页选中的对象](harmonyos-product-design.md#在消息中引用业务对象)放入 `forwardedProps.references`。Agent Service 按对象类型分别定义 Pydantic 输入模型，用 `type` 作为 `BusinessReference` 联合类型的判别字段。请求与历史消息共用 `list[BusinessReference]`，OpenAPI 在数组元素上通过 `oneOf` 和 `discriminator` 描述各类型。

Agent Service 将引用保存在所属消息的元数据中。中间件按原顺序将引用与消息正文一起提供给模型，历史接口从同一条消息读取引用。模型决定是否查询详情，调用工具时显式指定目标和必要参数。

| 来源 | 表达的内容 |
| --- | --- |
| 图文消息、表单提交、提问答复 | 用户的请求与更正。表单提交携带字段值及界面和组件的标识，提问答复关联原问题 |
| 输入时的环境 | 保存用户发言时间和当时的实名状态（`verified`）。发送时间帮助模型理解发言中的“昨天”“今晚”等相对时间 |
| 推理时的环境 | 本次推理的日期、时间和时区，供模型判断距离约定还有多久 |
| Canvas 上下文 | 用户发出本次输入时，已打开的各个 Canvas 的 `surfaceId`、完整绑定数据与所见修订号 |
| 业务页或助手选择器 | 每个引用各自携带对象类型、定位信息和适用的所见版本，排列顺序帮助模型理解“第二位”等指代 |
| Skills 与参考资料 | 业务规则、适用条件、操作后果、工具用法和处理建议 |
| 会话历史 | 近期消息与滚动摘要直接进入上下文。模型按需从当前会话归档查回较早的原文、工具结果和图片 |
| 长期记忆 | 当前账号的相关偏好与经历。模型可按需检索、添加、纠正和删除记忆 |
| 业务工具结果 | 当前账号可见的业务数据、按需读取的图片和操作回执 |

### 3.2 生成式 UI 与提问

模型可以直接用文字澄清，也可以调用下列工具。内嵌界面和 Canvas 共用 A2UI 的 Surface（可独立渲染的界面）和组件目录。模型为每个 Surface 组织数据，选择布局和控件，绑定显示值、输入字段和操作参数。SDK 从同一目录导出客户端组件定义和供模型按需读取的 A2UI 技能。

| 工具 | 用途 | 内容归属与更新范围 |
| --- | --- | --- |
| `show_ui` | 在当前回复内组合列表、对比、统计或表单 | 随消息流式构建，完成时保留该版本。用户可以继续局部交互，助手的新回复使用新消息 |
| `open_canvas` | 创建或重新打开 Canvas | 新建时提供组件和初始数据，重开时按 `surfaceId` 恢复已有内容 |
| `get_canvas` | 查询指定 Canvas | 返回最新的界面、数据、修订号和打开状态 |
| `update_canvas` | 修改指定 Canvas 的组件或数据 | 指定 `surfaceId` 和所见修订号，使用 `updateComponents` 调整结构，使用 `updateDataModel` 按路径局部修改数据 |
| `ask_user` | 用统一卡片提出一个或多个问题，支持单选、多选和自由填写 | 卡片随消息保存。每张卡片有独立问题标识，模型通过 `mode` 选择 `sync` 或 `async` |

例如，用户只关心谁能先到时，模型可以将申请人的昵称和留言中承诺的到达时间按早晚排成列表。用户想进一步比较履约经验时，模型可以在下一条回复中加入完成数和评价依据。

A2UI SDK 的 `RendererState` 逐批接收预览组件，在完整提交时校验组件树并应用数据更新。内嵌界面的最终快照随回复保存。Canvas 工具直接调用 [Canvas Service](#45-canvas-的存储与交替编辑)。修改后将实际生效的内容和修订号交给模型。提问参数有误或界面更新失败时，工具返回错误原因，模型可据此调整调用或改用文字。

**同步提问**通过 LangGraph `interrupt()` 等待，用户答复按中断标识恢复该调用。**异步提问**立即返回问题标识，模型可继续或结束。用户答复提问卡时只关联原问题，异步答复作为用户消息投递。业务对象可随另发的普通消息附上。多张卡片可以分开、乱序作答。普通文字按对话上下文理解，只有明确关联的答复才更新对应卡片。

### 3.3 工具执行

每个面向 1.0 的业务工具封装一个业务接口。项目按 `operationId` 选择接口，配置工具名称和执行前确认范围。生成脚本从 [OpenAPI](../openapi.yaml) 生成 Python SDK、工具参数定义和 SDK 调用映射。路径参数、查询参数和 JSON 正文在工具输入中并列，沿用接口字段名。

工具描述沿用接口说明，补充适用条件和提交语义。例如，直接接单需要校园实名认证，更新草稿会全量替换原内容。模型结合用户委托、实名状态和已有业务信息选择工具并提供参数。

中间件按工具定义校验参数，按账号设置检查本次调用的授权。生成的 SDK 按契约解析成功响应、错误响应及错误码。HTTP 客户端管理连接、注入当前账号凭据、识别认证失效并转换网络异常。1.0 根据账号资格、资源归属和业务状态裁决请求，工具将业务数据或错误信息作为结构化结果交还模型。

工具沿用 1.0 接口的更新语义。模型指定目标编号和所需版本。全量更新时，模型根据已有信息准备修改后的完整内容，信息不足时可调用查询工具。接口支持局部更新时，模型可只提交需要修改的字段。

### 3.4 模块依赖

```mermaid
flowchart TB
    API["FastAPI 接口"] --> Threads["会话服务"]
    API --> Settings["账号设置"]
    API -->|启动、追加与停止| Runs["会话运行管理"]
    Runs --> Core["Agent 推理与工具执行"]
    Runs -->|执行事件| UI["AG-UI 适配"]
    API -->|订阅事件并通过 SSE 返回| UI
    Runs -->|待处理输入| Threads
    Core -->|可选的中间件、工具与运行钩子| Memory["长期记忆模块"]
    API -->|Canvas API| Canvas["Canvas Service"]
    Core -->|Canvas 工具| Canvas
    Canvas --> A2UI["A2UI SDK"]
    Core -->|内嵌界面| A2UI
    Core -->|授权设置| Settings
    Core --> History["LangGraph Checkpointer"]
    Core -->|业务工具| SDK["1.0 OpenAPI 客户端"]
    API -->|清空账号记忆| Memory
    Settings -.->|开关变更| Memory
    Memory -->|读取近期对话| History
    Memory --> Mem0["Mem0 OSS · pgvector"]
```

Agent Service 按业务领域和基础设施职责划分模块。简单模块可用单个 Python 文件实现。

| 模块 | 职责 |
| --- | --- |
| `api` | HTTP 契约、请求校验、身份与会话归属检查、依赖注入及流式响应 |
| `config`、`database` | 前者解析配置与环境变量，后者管理连接池、初始化 Checkpointer 并集中定义应用表 |
| `threads` | 会话目录、归属查询和归档，按会话追加、顺序读取和清理 Steer 消息 |
| `settings` | 按账号读取和保存工具确认设置与记忆开关 |
| `memory` | Mem0 接入、账号隔离、开关生效、记忆工具、首次召回与上下文注入、后台提取及调度 |
| `canvas` | Canvas API 和模型工具共用的读取、保存、修订号校验与 Surface 更新 |
| `harness` | Agent 装配、执行任务与窗口互斥、运行控制及工具审批。中间件在推理边界追加消息并更新消费位点 |
| `clients`、`tools` | 前者提供生成的 1.0 客户端与通信适配，后者注册业务工具并映射参数和结果 |
| `ui` | AG-UI 事件适配、A2UI、提问卡片和会话历史展示转换 |
| `models`、`skills`、`observability` | 分别负责模型初始化与注册、技能和虚拟文件系统、日志与追踪 |

FastAPI 在 `lifespan` 中统一装配和释放共享资源，服务通过构造参数或依赖注入取得所需实例。HTTP 接口和模型工具调用同一领域的 Service。会话、账号设置和 Canvas 各自管理所属表的读写，通过公开方法协作。表定义集中在 `database/schema.py`，常规查询和更新直接使用 SQLAlchemy Core。根据复用和替换需要再拆分独立的数据访问层或接口。

模块间传递有明确类型的领域对象，在 HTTP、工具协议和持久化边界按契约序列化。具体约定见[类型与契约检查](development.md#33-类型与契约检查)。

## 4. 核心机制与跨端契约

### 4.1 业务工具与领域知识

模型按需查阅业务规则、判断依据与常用做法，结合用户目标选择工具和调用顺序。认证、管理和业务附件上传由对应业务端承担。

**只读文件工具。** `CompositeBackend` 将 `/skills/` 映射到 `agent-service/skills/`，默认后端 `StateBackend` 随会话保存 `/conversation_history/` 下的历史归档。模型通过 `ls`、`glob`、`grep` 和 `read_file` 查阅这两处资料。[文件工具回执](api-guide.md#25-文件工具回执)向客户端报告操作结果，完整内容随工具消息保存在会话中。

**业务图片读取。** 普通查询返回图片引用及定位信息。模型按需选择对应的图片读取工具，显式传入业务接口所需的编号。工具通过生成的 SDK 携带当前账号凭据读取图片，成功时在同一条 `ToolMessage` 中写入简短回执文本块和标准图片块，失败时返回接口错误。访问权限由 1.0 裁决。

任务详情提供争议编号，`get_dispute_detail` 返回举证图片的文件编号。私聊会话和消息分别通过 `list_conversations`、`list_messages` 查询，图片消息的会话编号和消息编号可直接用于读取原图。

检查点保留完整工具消息，供模型继续推理和[生成视觉摘要](design/context-engineering.md#23-图片预算与视觉摘要)。`CampusUiAgent` 在 AG-UI 序列化前取 `ToolMessage.text` 作为图片工具回执。实时回执和历史查询共用这段文本。用户查看原图时，客户端依据回执中的定位字段调用 1.0 业务 SDK。

| 图片来源 | [1.0 读取接口](../openapi.yaml)（相对于 `/api/v1`） |
| --- | --- |
| 交付凭证 | `GET /tasks/{taskId}/completion/{proofId}/images/{fileId}` |
| 帖子配图 | `GET /posts/{postId}/images/{fileId}` |
| 争议举证 | `GET /disputes/{id}/images/{fileId}` |
| 私聊图片 | `GET /conversations/{conversationId}/messages/{messageId}/image` |
| 用户头像 | `GET /users/{userId}/avatar` |

- **访问权限**。1.0 按当前账号和业务关系决定返回哪些字段。模型可按委托使用返回的私密交付提示（`routeHint`），全量提交时将其放在对应的私密字段中。
- **查询与分页**。本人资料通过 `getMyProfile`（`GET /users/me/profile`）查询，积分、实名记录、待办和未读通知各有独立接口。连续翻页保持筛选、排序与页大小一致。
- **任务相关记录**。任务和草稿各有详情接口。任务详情中的 `submissions` 和 `negotiations` 分别提供可见的交付凭证和解除申请。发布者可查任务申请列表，申请人可查本人的接单申请。
- **帖子与回复**。帖子详情提供原帖。`locateReply` 返回一级回复编号、一级回复的偏移量及适用的楼内偏移量。正文可从一级回复列表或楼中楼列表读取。回复某条评论时，`createReply` 的 `parentReplyId` 使用该条回复的 `replyId`。
- **通知与用户关系**。`getNotification` 按编号读取本人通知。用户公开主页提供关注和互关状态，`following` 和 `followers` 分别查询关注和粉丝列表。
- **操作对象与版本**。按 [1.0 版本回传约定](../core/api-guide.md#4-并发防冲突与版本回传约定)传递作出决定时所见的版本。更新、删除或发布已有草稿传 `draftId` 和 `draftVersion`。招募期编辑、接单、申请和选人传 `taskId` 和 `termsVersion`，选人还指定 `applicationId`。验收与退回传 `taskId` 和所依据的 `proofId`。
- **任务发布**。直接发布新任务调用 `POST /tasks`。从草稿发布调用 `POST /task-drafts/{draftId}/publish`，携带 `draftVersion`。两者都提交完整的发布内容，保存草稿是独立操作。

### 4.2 存储、记忆与上下文工程

| 内容 | 保存与使用方式 |
| --- | --- |
| 会话与运行 | LangGraph PostgreSQL Checkpointer 通过 `DeltaChannel` 增量保存消息通道中的图文内容、附加上下文、工具调用与结果。检查点还保存 Steer 消费位点、摘要、摘要覆盖位置和中断。内嵌界面快照随消息保存。应用管理会话目录、待处理输入和账号设置 |
| 模型输入 | 相同能力配置下，系统提示、工具定义与 Skills 索引保持稳定。在摘要后按会话顺序保留近期消息，首次召回的记忆作为会话内容参与压缩。末尾附上当前时间 |
| 长对话 | 主模型优先[复用 Agent 提示生成滚动摘要](design/context-engineering.md#22-摘要生成与历史恢复)。框架按覆盖位置接续近期原文，完整历史可供回看。摘要生成最终失败时通过 `RUN_ERROR` 结束本轮 |
| 长期记忆 | Memory Service 从登录身份取得 `user_id`，按账号开关控制记忆读写，按编号操作时校验条目归属。自动提取、召回与[对话中的记忆工具](design/context-engineering.md#34-模型记忆工具)共用同一账号的 Mem0 OSS 记忆 |
| 后台提取 | 记忆模块为已开启记忆的账号按会话累计轮数、记录空闲时间。达到任一阈值后从 LangGraph 读取最近几轮对话，交给 Mem0 提取。提取模型默认复用主模型 |
| Canvas | Canvas Service 独立保存每份协作内容。消息中的所见数据和工具回执用于理解当时的交互 |
| 任务草稿 | 1.0 管理个人草稿箱。传统页面直连 1.0，助手通过业务工具保存或发布 |

**可选能力。** Harness 在共享执行图上装配记忆模块提供的中间件、工具和运行钩子。记忆中间件根据运行上下文中的账号配置提供记忆工具。开启时，新会话首次推理通过固定语义查询召回个人背景并写入会话。公共上下文中间件提供输入附带信息与当前时间。会话管理、运行控制、流式响应和滚动摘要可以独立运行。

**开关与数据归属。** 账号设置保存开关，记忆模块负责应用变更、管理提取任务和清空账号记忆。Mem0 管理跨会话条目，LangGraph 保留会话当时读到的内容。自动召回和后台提取尽力执行，失败时记录日志，对话照常进行。

记忆范围见 [FR-AGENT-03](srs.md#43-个性化与多层记忆)，压缩、缓存和检索见[上下文工程设计](design/context-engineering.md)。

### 4.3 会话交互与工具授权

#### AG-UI 事件与应用适配

`ag-ui-langgraph` 将执行生命周期、文字流、工具调用与结果、错误、用量和中断转换为 AG-UI 事件。`CampusUiAgent` 接入运行上下文并适配展示内容。SSE 仅向发起窗口传输本次事件。框架内部状态和完整消息快照留在服务端。历史、Canvas 和账号设置分别通过对应的 API 读取。

- **提问与审批。** 使用 `_interrupts_to_agui()` 将每个 LangGraph 中断映射为带标识、原因和展示数据的 AG-UI 中断。同步提问和审批随 `RUN_FINISHED.outcome.interrupts` 交付，按中断 ID 分别恢复。异步提问使用 `ACTIVITY_SNAPSHOT`。两种提问共用卡片结构。
- **工具回执。** 直接使用 SDK 的工具事件。中间件返回的 `ToolMessage` 若需要对外展示且 SDK 没有对应事件，可在当前工具节点的 `on_chain_end` 读取输出并转换一次。图片与文件工具仅向客户端传递简短回执。历史查询独立读取检查点。
- **界面构建。** 工具名与首段参数同一片段到达时，保留首段参数供流式预览使用。A2UI 更新与异步提问通过活动事件交付。

#### 内部模型调用与用量统计

`CampusUiAgent` 在 AG-UI 事件转换前识别 LangGraph 的 [`TAG_NOSTREAM`](https://docs.langchain.com/oss/python/langgraph/streaming#omit-messages-from-the-stream) 标记。所有带此标记的模型调用共用同一处理方式，涵盖滚动摘要等内部请求。

- **统计用量。** 复用 `ag-ui-langgraph` 的用量汇总逻辑。先从流式片段读取用量，模型结束时补计尚未上报的调用，按模型调用的 `run_id` 识别两处重复上报的用量。
- **隔离输出。** 带标记的模型事件完成计量后即结束处理。内部正文、推理内容及工具调用片段留在服务端，客户端正在接收的回复和工具事件保持连续。

普通模型事件与运行终态沿用 SDK 的转换流程。用量字段见[助手接口指南](api-guide.md#3-读取事件)。

#### 输入与执行控制

Agent Service 以会话为单位管理执行。接口前缀为 `/api/agent/v1`。客户端通过 [`POST /threads/{threadId}/runs/stream`](api-guide.md#2-开始追加停止与继续) 提交本次新增输入。`threadId` 定位会话，AG-UI 的 `runId` 关联请求与事件，`interruptId` 定位一项同步提问或审批。

| 会话状态 | 判断依据 | 可用操作 |
| --- | --- | --- |
| 空闲 | 无活跃任务，检查点无待答中断 | 发送图文、提交表单、回答异步提问或点击继续 |
| 执行中 | 活跃会话映射中有该任务 | 发起窗口可以追加输入或停止，其他窗口可查看已保存的内容 |
| 等待答复 | 无活跃任务，检查点有待答中断 | 同一账号的任一窗口可按 `interruptId` 答复、确认、拒绝，或停止全部等待 |

**执行与传输。** 服务端在启动或恢复时登记执行任务，独立运行 Agent。SSE 断开时释放订阅，任务继续执行并保存结果。客户端重新进入时读取会话详情。提交答复并恢复执行的窗口取得本次操作权，部分答复后仍在等待的中断由检查点保留。

**中断恢复。** 同步提问和审批按中断编号恢复原工具调用。同步答复、审批拒绝信息或获批后的执行结果通过对应的 `ToolMessage` 进入上下文。部分答复后，检查点保留已完成的结果和其余待答项。

**异常退出。** 开始新执行或恢复中断前，服务端检查上次执行的 LangGraph 任务，沿用停止和异常结束时的收尾逻辑。已完成的任务保留实际结果，待答任务保留原中断。对于既无结果也无待答中断的工具任务，服务端通过 Checkpointer 将中断回执写回对应任务。写入回执标明结果不明，模型根据已有信息决定下一步。

用户同意审批后，服务端在分派工具前将决定写入原任务的检查点并结束该项等待。若服务在收到业务结果前退出，恢复时保留这次授权和结果不明的回执。并行调用中的其余提问与审批仍按各自的中断编号恢复。

**执行终止。** 用户停止和执行中 1.0 返回 `401` 共用收尾流程。服务端停止接收追加输入，取消当前推理，保留已生成的文字和已接收的输入。已开始的工具按各自的超时规则完成并记录实际结果，尚未开始的工作随本轮结束。服务端将同步提问和审批的取消回执写入原工具任务，再通过 LangGraph 的 `END` 结束执行现场。会话回到空闲状态，用户可以编辑 Canvas。

`POST /threads/{threadId}/stop` 作用于请求到达时的会话，空闲时直接返回。用户停止时，活动事件流以 `RUN_CANCELLED` 结束。1.0 返回 `401` 时，HTTP 客户端在收到响应头时标记认证失效，事件流以 `AUTHENTICATION_REQUIRED` 结束。

**结束与继续。** 服务端在交还会话前保存消息、工具结果和中断现场。收尾期间收到的停止请求同样适用于刚产生的中断。完成持久化并释放会话占用后，才向仍连接的窗口发送 `RUN_FINISHED` 或 `RUN_ERROR`。用户点击继续时通过 `forwardedProps.continue` 发起新推理，模型结合已有结果、补充输入和本次所附的上下文决定下一步。时间线保留原有内容，继续操作本身不产生用户发言。

#### 追加输入的保存与消费

**接收。** `POST /threads/{threadId}/steer` 接收用户图文、表单提交或异步提问答复。API 校验会话归属和发起窗口的操作权限。服务端按接收顺序串行写入同一会话的追加消息，每条消息提交成功后返回其用户消息编号。当前执行任务是该会话的唯一消费者。

PostgreSQL 的 `agent_pending_inputs` 表逐条保存追加输入。`thread_id` 关联会话，`message_id` 是用户消息编号，`message` 用 JSONB 保存完整的标准用户消息及附加上下文。自增主键 `id` 决定消费顺序，`(thread_id, id)` 索引用于顺序读取和范围清理。会话列表和归属校验只读取会话索引所需的字段。

**消费位点。** LangGraph State 的 `steer_offset` 初始为 `0`，表示该会话已消费的最大队列行号 `id`。会话服务通过 SQLAlchemy Core 管理队列。

| `threads` 操作 | 数据范围 |
| --- | --- |
| `append(thread_id, message)` | 用 `INSERT` 保存一条输入和原消息编号 |
| `has_after(thread_id, offset)` | 用 `EXISTS` 检查该会话在位点之后是否有消息 |
| `read_after(thread_id, offset)` | 查询本会话中 `id > offset` 的行，按 `id` 升序返回行号和消息 |
| `delete_through(thread_id, offset)` | 删除本会话中 `id <= offset` 的行 |

当前模型调用和已开始的工具完成后，`before_model` 在下一次推理前调用 `read_after`，读取当前位点之后的消息。批次非空时，中间件通过同一次状态更新追加消息，并把位点推进到本批最后一行的 `id`。LangGraph Checkpointer 将两者保存到同一个检查点。

```python
return {"messages": messages, "steer_offset": rows[-1].id}
```

`after_model` 在模型准备结束时通过 `has_after` 检查位点之后是否还有输入。有新消息则进入下一次推理，否则结束接收。同一会话内，最后一次检查和关闭接收与追加写入互斥。

**恢复。** 同步提问、工具审批和 Stop 都保留未消费的消息。恢复执行、点击继续或发送新消息时，从检查点记录的位点接续，先前的补充内容按原顺序排在新发言之前。

**清理。** 正常结束、停止或进入等待后，按该会话已持久化的 `steer_offset` 调用 `delete_through` 回收空间。清理失败时保留队列行，后续执行收尾时再次清理。

进程在检查点保存前退出时，恢复后仍能读到原位点之后的消息。检查点保存后，即使队列行尚未清理，恢复时也只读取新位点之后的输入。

#### 界面传输与恢复

AG-UI `ACTIVITY_SNAPSHOT` 的应用载荷包含 A2UI 操作和展示方式。首次下发时在 A2UI 消息数组 `a2ui_operations` 外标注 `presentation: inline | canvas`，后续按 `surfaceId` 关联。快照包含可独立还原的界面，实时局部更新遵循 A2UI 操作语义。

- **内嵌界面**默认关闭 `sendDataModel`。控件输入留在本地。用户主动提交时，`userAction` 通过 `surfaceId` 和 `sourceComponentId` 标明来源，并携带所选内容或填写的字段值。
- **Canvas** 开启 `sendDataModel`。客户端在发送新消息或点击继续前先通过 Canvas API 完成保存。用户消息、组件动作、Steer 和 Continue 通过 `forwardedProps` 传递已打开 Canvas 的所见内容和修订号。Middleware 将它们作为本次输入的结构化上下文提供给模型。模型可根据工具结果了解本轮修改，或通过 `get_canvas` 查询最新内容。
- **历史恢复**以 LangGraph Checkpointer 恢复出的 `messages` 顺序为准。每条消息按所属位置展开为展示项，工具调用按模型给出的顺序展示，回执按消息顺序展示。待答问题位于原调用处。会话详情从同一检查点读取消息和 `steer_offset`，再将该会话位点之后的追加输入按序接到时间线末尾。读取期间保留该次查询所需的队列行。通过 `GET /threads/{threadId}` 的 `before`、`limit` 分页读取正序 `timeline`，以 `hasMore` 和 `nextBefore` 衔接。时间线还原用户图文消息、助手回复、结构化答复、工具调用与回执、内嵌快照和各张问题卡的答复关系。同步提问和待确认调用从检查点中的中断恢复。会话详情中的 `canvases` 由 Canvas Service 提供。

#### 授权与写入

工具执行层按[用户委托与操作确认](srs.md#51-用户委托与操作确认)检查每次调用。账号的“重要操作执行前确认”默认开启。免确认的调用直接执行。用户变更设置后，新调用适用新设置。

需要确认时，中间件为每次工具调用单独发出中断，LangGraph 检查点保留原调用和参数。服务端按登录账号和会话定位待答中断，通过 `interruptId` 恢复对应调用。用户选择 `approve` 时按原参数执行，选择 `reject` 时将拒绝信息交还模型并保存决定。客户端通过 `toolCallId` 关联调用和决定，只有实际执行的业务操作才产生办理回执。

1.0 在写事务中核对权限、状态、目标和适用的版本。发生冲突时，工具返回业务拒绝原因。模型可在委托范围内读取最新记录、核对变化并决定是否重新提交。新调用按账号设置检查授权。

| 写入结果 | 工具提供给模型的信息 |
| --- | --- |
| 成功 | 实际业务结果，包括返回的记录编号、状态和版本等 |
| 明确失败 | 失败原因和相关信息，例如余额不足或约定版本冲突 |
| 结果不明 | 说明操作可能已经生效，建议查询当前业务状态 |

框架通过检查点恢复执行。会话历史按调用标识关联工具与结果。模型可根据已有结果决定是否再次调用同一工具。即使参数相同，新调用也独立检查授权、执行并返回自己的结果。

#### 管理接口

| 资源 | 约定 |
| --- | --- |
| 会话 | `POST /threads`、`GET /threads`、`GET /threads/{threadId}`、`DELETE /threads/{threadId}` |
| Canvas | `GET` 和 `PATCH /threads/{threadId}/canvases/{surfaceId}` 查询、保存、关闭或重新打开指定编辑区，见[助手接口指南](api-guide.md#5-界面与编辑数据) |
| 助手设置 | `GET /settings`、`PATCH /settings` 按登录账号读取和修改操作确认与记忆开关 |
| 清空全部记忆 | `DELETE /memories` 清空当前账号的长期记忆，记忆开关关闭时仍可调用 |
| 健康检查与响应 | `GET /health`。非流式接口沿用 1.0 的 `code`、`message`、`data`、`meta.requestId` 响应结构 |

### 4.4 跨服务认证与并发控制

- **客户端登录**。Web 通过 1.0 登录，使用 HttpOnly Cookie 与 CSRF 凭据刷新会话，为鸿蒙端提供 `/api/v1/auth/token/{login,refresh,logout}`。两端复用 Redis 刷新会话、原子轮换与重放撤销。鸿蒙端将刷新令牌存入 Asset Store Kit，两端的访问令牌仅驻留内存，并发续期共用一次刷新。
- **身份透传**。Agent Service 用共享的 `JWT_SECRET` 本地校验 HS256 JWT，将 `user_id`、`session_id`、`role`、`verified` 与 Bearer 令牌注入运行时。调用 1.0 时透传原令牌。令牌仅供当前请求及其发起的执行任务使用，排除在检查点、记忆和日志之外。
- **会话并发**。单进程按 `thread_id` 登记执行任务、运行上下文及发起窗口标识。登记和移除同时管理执行互斥。开始或恢复时核对会话归属和当前状态，只有成功登记的请求可以执行。运行中先校验账号和登录会话，再通过 [`X-Window-Id`](api-guide.md#1-登录与会话) 区分同一登录会话的不同窗口。任务移除时释放窗口独占权，进入等待后按检查点中的中断处理答复或停止。

### 4.5 Canvas 的存储与交替编辑

Canvas 是 Agent Service 管理的业务实体。一个会话可以拥有多个 Canvas，每个 Canvas 对应一个独立的 A2UI Surface。Canvas API 和模型工具共用 Canvas Service。服务按登录账号核对会话归属，在会话内用唯一的 `surfaceId` 定位记录，统一处理读取、修改和并发冲突。

**持久化。** Canvas Service 统一读写 PostgreSQL 中独立的 Canvas 表。每条记录保存会话归属、`surfaceId`、可重放的 Surface 快照（JSONB）、修订号和打开状态。服务使用 A2UI SDK 的 `RendererState` 从快照还原组件和绑定数据，校验并应用增量操作。模型决定界面结构与数据组织方式。

**交替编辑。** 用户通过 Canvas API 保存完整绑定数据，模型通过 `update_canvas` 局部修改组件或数据。客户端和服务端共用会话状态判断编辑权限。仅空闲时允许用户修改内容和打开状态。执行中和等待答复期间，所有窗口均以只读方式展示本会话的 Canvas。本轮结束或停止后恢复用户编辑权限。

**乐观锁。** 每个 Canvas 有独立的修订号。服务按会话、`surfaceId` 和所见修订号执行条件更新。成功时修订号加一，只有显式打开或关闭才改变打开状态。版本不匹配时向调用方返回冲突错误，调用方可以读取最新内容并决定下一步。

**运行与恢复。** 模型修改提交后，工具返回实际结果，AG-UI 推送已生效的 A2UI 更新。待处理输入保留用户消息及其上下文，LangGraph 检查点恢复推理进度和工具调用。Canvas 的内容和打开状态始终从 Canvas Service 读取。

例如，用户把地点改为北门，随后说“报酬再加五块”。地点先保存到 Canvas，模型收到带北门和原报酬的上下文，调用 `update_canvas` 只改报酬。用户要求存入已有任务草稿时，模型再按 1.0 接口提交完整内容、草稿编号和草稿版本。

## 5. 关键架构决策记录（ADR）

| 编号 | 决策 | 依据 |
| --- | --- | --- |
| **ADR-01** | 1.0 Java 模块化单体与 Python Agent Service 独立部署 | 业务事务与模型运行各自独立，助手故障时传统页面仍可用 |
| **ADR-02** | LangChain `create_agent()` 与 Middleware、LangGraph、FastAPI、Pydantic | 复用工具循环、模型适配、持久化与中断恢复，模型根据用户目标决定行动 |
| **ADR-03** | 业务工具按 1.0 接口语义封装 OpenAPI 生成的 Python SDK | 模型负责选择工具和提供参数，SDK 统一处理 HTTP 通信 |
| **ADR-04** | Skills、Markdown References 与 1.0 业务契约 | 领域知识按需加载，业务裁决集中在 1.0 |
| **ADR-05** | Agent Service 使用 PostgreSQL 与 `pgvector` | 会话、Canvas、记忆与向量检索共用存储，校园互助记录经 1.0 接口读取 |
| **ADR-06** | 两端共用 AG-UI 和 A2UI，分别选择界面与 Markdown 渲染器 | 流式事件、组件渲染和富文本各自独立，表单答复与文字共用消息语义 |
| **ADR-07** | 单主模型负责推理与摘要，Mem0 OSS 管理长期记忆 | 会话历史支持压缩和恢复，账号记忆支持跨会话复用。自动提取和主动管理共用同一组条目 |
| **ADR-08** | 内嵌界面随消息保存，Canvas 由 2.0 独立管理，个人草稿箱归 1.0 | 用户和模型可以在不同时间修改同一份内容，保存与恢复独立于推理和中断 |
| **ADR-09** | 两端复用 1.0 访问令牌，Agent Service 本地验签并透传，客户端单飞刷新 | 两种入口共用账号权限，避免并发轮换刷新令牌 |
| **ADR-10** | HarmonyOS NEXT、ArkUI、MVVM、State Management V2 与原生导航 | 传统业务与助手共享组件、身份与导航体系 |
| **ADR-11** | 鸿蒙业务 REST 走 OpenAPI SDK，AG-UI 流优先扩展 `AbstractAgent` | 分别复用业务契约和流式事件处理，适配鸿蒙网络能力 |
| **ADR-12** | 同一会话串行推理，同步答复恢复原调用，点击继续发起新推理 | 追加要求可沿用当前执行，停止后由模型根据实际进度重新判断 |
