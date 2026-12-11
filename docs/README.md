# 文档导航

1.0 开发以核心文档中的业务规则与已确认方案为依据，按任务读取相应章节。

| 核心文档 | 内容 |
| --- | --- |
| [需求规格](core/srs.md) | 业务范围、角色权限、状态规则与验收条件 |
| [系统架构](core/architecture.md) | 模块职责、数据归属、核心流程与一致性设计 |
| [接口使用说明](core/api-guide.md) | 公共响应、关键调用顺序与文件提交方案 |
| [开发与运行](core/development.md) | 配置、启动、数据库迁移及验证命令 |
| [待决事项](core/open-questions.md) | 尚未确定的业务规则与部署选择 |

## 2.0 Agent 需求与总体架构

2.0 围绕独立 Python Agent Service 与生成式客户端交互建设，在 1.0 确定性业务契约之上演进。

| Agent 核心文档 | 内容 |
| --- | --- |
| [2.0 需求规格](agent/srs.md) | 2.0 产品定位、校园互助场景、Agent 核心能力、生成式 UI 与安全边界 |
| [2.0 总体架构](agent/architecture.md) | 双后端服务拓扑、Agent Harness 选型、工具与知识工程、记忆、上下文、模型管理及 ADR |
| [运行时、认证与业务工具设计](agent/design/runtime-and-tools.md) | `agent-service/` 单向模块依赖、1.0 原生令牌刷新、OpenAPI Client、精选工具目录、Skills、上下文与模型策略 |
| [记忆、存储与状态边界设计](agent/design/memory-and-data.md) | PostgreSQL + `pgvector` 存储归属、进程内会话互斥、1.0 草稿引用协作、Surface 生命周期与长期记忆模型 |
| [交互协议、生成式 UI 与部署设计](agent/design/interaction-and-ui.md) | `/api/agent/v1` REST 与 AG-UI 1.0 线协议、统一时间线冷启动契约、A2UI v0.9 目录、审批防重边界与部署观测 |
| [鸿蒙客户端架构与技术选型](agent/design/harmonyos-client.md) | HarmonyOS 客户端双形态目标、MVVM + State V2 架构、OpenAPI TS SDK、`HarmonyAgent` 适配、FluidMarkdown/AGenUI 与 PoC 验证项 |
| [2.0 待决与后续演进事项](agent/open-questions.md) | 暂搁置的外部核对、鸿蒙端第三方库兼容性验证项及非首阶段演进边界 |

## 其他资料

| 目录或文件 | 用途 |
| --- | --- |
| [1.0 架构图册](core/architecture-diagrams.md) | 核心数据总 ER 图、治理与事件订阅、登录会话、私聊与文件生命周期 |
| [reviews/](reviews/README.md) | 工程评审、实现差距及验证记录，按任务查阅 |
| [coursework/](coursework/README.md) | 2.0 设计、M1～M4 阶段交付、协作与答辩材料 |
| [archive/](archive/README.md) | 原 P0～P4 课程材料及完整性清单，只供历史追溯 |
| [openapi.yaml](openapi.yaml) | 由 Controller/DTO 导出的实际接口契约 |
| [数据库迁移脚本](../core-service/src/main/resources/db/migration/) | Flyway 维护的完整数据库结构与增量迁移 |

课程材料和历史归档不作为 1.0 开发规格。工程评审用于记录实现与规格的差距，不代替核心文档。文件存储的实现与验证见[本地文件存储实施与验证](reviews/local-file-storage-gap.md)。
