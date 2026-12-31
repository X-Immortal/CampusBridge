# 文档导航

1.0 开发以核心文档中的业务规则与已确认方案为依据，按任务读取相应章节。

| 核心文档 | 内容 |
| --- | --- |
| [需求规格](core/srs.md) | 业务范围、角色权限、状态规则与验收条件 |
| [Web 产品设计](core/web-product-design.md) | 用户目标、信息组织、核心交互与跨页面一致性 |
| [系统架构](core/architecture.md) | 模块职责、数据归属、核心流程、一致性设计与 ADR |
| [接口使用说明](core/api-guide.md) | 公共响应与错误契约、认证调用顺序、文件与版本防冲突约定及实时通道 |
| [开发与运行](core/development.md) | 配置、启动、数据库迁移及验证命令 |
| [待决事项](core/open-questions.md) | 密钥轮换、材料留存、词库维护、草稿管理与扩容运维 |

## 2.0 Agent 与 Web、鸿蒙客户端

2.0 校园助手通过 1.0 业务接口协助用户表达需求、比较方案和办理业务。Web 用户端与鸿蒙应用共用会话、编辑区和账号设置。

| 范围 | 文档 | 主要内容 |
| --- | --- | --- |
| 共享 | [需求规格](agent/srs.md) · [总体架构](agent/architecture.md) · [助手接口指南](agent/api-guide.md) · [助手 OpenAPI](agent/openapi.yaml) · [待决事项](agent/open-questions.md) | 用户能力、服务分工、跨端协作、通信契约与验收条件 |
| 助手服务 | [服务架构](agent/service/architecture.md) · [上下文工程](agent/service/context-engineering.md) · [开发与运行](agent/service/development.md) | 推理循环、工具授权、执行恢复、长期记忆、服务配置与验证 |
| 鸿蒙客户端 | [产品设计](agent/harmonyos/product-design.md) · [客户端架构](agent/harmonyos/architecture.md) · [开发与运行](agent/harmonyos/development.md) | 业务页面与助手、ArkUI、AGenUI、构建与设备联调 |
| Web 用户端 | [助手产品设计](agent/web/product-design.md) · [助手接入架构](agent/web/architecture.md) · [前端开发与运行](core/development.md) | 对话与编辑区布局、标签页协作、Vue、AG-UI 与 A2UI 渲染 |

## 其他资料

| 目录或文件 | 用途 |
| --- | --- |
| [1.0 架构图册](core/architecture-diagrams.md) | 核心数据总 ER 图、治理与事件订阅、登录会话、私聊与文件生命周期 |
| [reviews/](reviews/README.md) | 工程评审、实现差距及验证记录，按任务查阅 |
| [coursework/](coursework/README.md) | 2.0 早期设计、M1～M4 阶段交付、协作与答辩材料 |
| [archive/](archive/README.md) | 原 P0～P4 课程材料及完整性清单，只供历史追溯 |
| [openapi.yaml](openapi.yaml) | 由 Controller/DTO 导出的实际接口契约 |
| [数据库迁移脚本](../core-service/src/main/resources/db/migration/) | Flyway 维护的完整数据库结构与增量迁移 |

1.0 开发以 `core/` 为准，2.0 助手和两端接入以 `agent/` 为准。课程材料和历史归档供追溯。工程评审用于记录实现与规格的差距。文件存储的实现与验证见[本地文件存储实施与验证](reviews/local-file-storage-gap.md)。
