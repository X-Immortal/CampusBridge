# CampusBridge 2.0 待详细设计与待决事项

**版本：** 1.0 · **更新日期：** 2026-12-08

**用途：** 集中记录已完成宏观产品定位与总体架构裁定后，仍需在进入实现前核对的既有基线衔接问题，以及留待详细设计阶段确定的具体模块契约与运行策略。已确定的业务规则与架构选型见 [2.0 软件需求规格](srs.md) 与 [2.0 总体架构设计](architecture.md)。

## 1. 与 1.0 基线及外部要求需核对的待决事项

以下事项涉及 2.0 架构与 1.0 实际实现或课程验收边界的衔接，应在详细设计启动前完成确认：

### 1.1 HarmonyOS 客户端与 1.0 刷新会话/CSRF 机制的适配方式

**关联：** [1.0 接口使用说明](../core/api-guide.md)，[2.0 架构第 9.1 节](architecture.md#91-复用-10-认证体系与身份透传)。

1.0 登录与令牌续期采用 15 分钟 Bearer JWT + 7 天 `HttpOnly; SameSite=Strict` 刷新 Cookie（`CB-REFRESH`）+ Cookie CSRF 双提交（`XSRF-TOKEN` / `X-XSRF-TOKEN`）。进入 HarmonyOS 端联调前需明确：

- HarmonyOS 客户端是否通过原生 HTTP Cookie 管理器直接复用 1.0 的 Cookie + CSRF 刷新流程；
- 若原生端不适合依赖浏览器式 CSRF Cookie，1.0 认证边界是否需要提供受控的移动端刷新适配（保持与现有安全等级等价）。

### 1.2 长时执行恢复与主动服务中的认证身份边界

**关联：** [2.0 SRS FR-AGENT-04](srs.md#44-混合主动交互)，[2.0 架构第 9.1 节](architecture.md#91-复用-10-认证体系与身份透传)。

1.0 访问令牌有效期为 15 分钟（900 秒）。前台交互中的暂停与恢复可由客户端在 Resume 请求时注入最新 Access Token，且不持久化到 Checkpointer；但仍需在详细设计中明确：

- Agent Service 校验用户 JWT 的方式（共享 `JWT_SECRET` 本地验签，还是委托 Business Service 校验端点）；
- 若后续引入基于业务事件的后台主动提醒或主动建议（无前台用户即时请求），后台任务如何在不长期保存用户明文凭据的前提下合法获取所需只读上下文。

### 1.3 OpenAPI 3.1.0 自动生成 Python Business Client 的工具链兼容性

**关联：** [docs/openapi.yaml](../openapi.yaml)，[2.0 架构第 4.1 节](architecture.md#41-从-10-openapi-到-agent-tools-的接入链路推荐方案)。

1.0 当前导出的 `docs/openapi.yaml` 版本为 OpenAPI 3.1.0，包含 108 个路径端点，且带图业务接口（如发布帖子、提交完成凭证、争议举证、实名认证）采用 `multipart/form-data` 内嵌 `application/json` 部分与多图 `files` 混合提交。详细设计前需实测并确定：

- 具体选用的 Python 客户端生成器（如 OpenAPI Generator 与 `openapi-python-client` 对比）对当前 OpenAPI 3.1.0 及混合 multipart 接口的支持度；
- 自动生成范围与需手工补充封装的边界（例如仅自动生成普通 JSON 业务接口，图片/文件上传由少量薄封装补充）。

### 1.4 交互草稿与 1.0 个人任务草稿箱（`task_drafts`）的同步策略

**关联：** [1.0 SRS FR-TASK-02](../core/srs.md#62-需求发布草稿箱与双接单模式)，[2.0 SRS FR-AGENT-06](srs.md#45-生成式-ui-与自然语言协同)。

1.0 已提供独立持久化草稿箱接口（`/api/v1/task-drafts` 及一步转正接口 `POST /api/v1/task-drafts/{draftId}/publish`）。需在详细设计中明确：

- Agent 协助起草的任务交互草稿默认仅保存在 LangGraph State（用户显式点击“存草稿”时再写入 1.0 `task_drafts`），还是在创建交互草稿时即与 1.0 `task_drafts` 双向同步（支持用户在传统页面无缝继续编辑）；
- 若双向同步，如何利用 `draftId` 一步发布删除语义天然避免重复发单。

### 1.5 课程对结构化本体与交付物的具体核对

**关联：** [2.0 架构第 5.3 节](architecture.md#53-结构化元数据的使用边界与知识生成)。

2.0 总体架构优先复用 1.0 领域模型、状态机、OpenAPI 与 Tool Schema，不默认建设独立本体执行引擎。后续结合课程验收细则核对：

- 课程是否要求提交特定格式的结构化本体文件（实体、关系、Action 前置条件与效果、确定性规则清单）；
- 若有明确交付要求，如何从 1.0 既有业务实现与 OpenAPI 派生出单一来源的结构化描述，避免与 Java 业务代码形成双套脱节规则。

## 2. 留待详细设计的模块契约与运行策略

以下主题在总体架构层面已完成边界定位，其具体 Schema、接口契约与参数策略在详细设计及实现阶段逐步确定：

1. **Agent Service 代码组织与表管理边界**：Python 服务根目录命名、包模块目录结构、LangGraph Checkpointer/Store 内置表与 Agent 自有业务表（SQLAlchemy + Alembic）的边界划分。
2. **精选业务 Tool 目录与动态加载策略**：面向普通用户的工具清单、单工具与复合工具粒度划分、Tool 返回结果的裁剪格式、以及根据实际工具总数决定全量暴露或按需动态加载/卸载策略。
3. **Skills 与领域知识维护机制**：Skills 目录层级、`SKILL.md` 与 `references/` 内容拆分、Coding Agent 从 1.0 代码与文档生成初版知识及后续变更一致性校验流程。
4. **长期记忆 Schema 与生命周期策略**：结构化用户画像字段定义、开放式记忆分类、记忆提取时机（同步或异步）、更新与冲突解决、去重、遗忘规则及用户自助查看/删除记忆的交互方式。
5. **Embedding、切分与混合检索策略**：Embedding 模型选择、长文本 Chunking 规则、中文全文检索分词方案（PostgreSQL 分词扩展选择）、何时启用 HNSW/IVFFlat 向量索引及是否引入 Reranking。
6. **上下文预算、压缩与缓存优化**：各分类上下文的 Token 预算配额、`SummarizationMiddleware` 触发阈值、大型工具结果外部卸载机制，以及面向各模型供应商的 Prompt Cache 前缀稳定策略。
7. **模型配置与运行治理**：具体模型清单与各功能角色的默认绑定、重试次数、故障切换（Fallback）链路、并发限流与调用成本统计口径。
8. **会话、Run 与 AG-UI/A2UI 协议契约**：会话/Run 生命周期接口、客户端受控业务组件目录（Component Catalog）清单、A2UI 数据模型版本与局部更新规则、Interrupt/Resume 及取消操作的契约定义。
9. **混合主动交互的触发与频控机制**：Agent 获取 1.0 业务事件的方式（如基于通知/轮询或受控事件投递）、触发条件清单、静默期与用户主动服务开关配置。
10. **高影响写操作确认绑定与幂等机制**：确认界面展示参数与最终执行参数的防篡改绑定方案，以及新建类写操作在重试或中断恢复时的防重与幂等实现。
11. **部署编排、可观测性与评测体系**：Docker Compose 扩展配置（Agent Service + PostgreSQL/pgvector）、Nginx 路由转发与流式缓冲关闭配置、LangSmith/Langfuse 接入方案，以及核心校园互助场景的自动化评测集设计。
