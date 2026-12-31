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

| 2.0 核心文档 | 内容 |
| --- | --- |
| [2.0 需求规格](agent/srs.md) | 协作场景、三种交互形式、执行控制、账号授权与验收条件 |
| [2.0 总体架构](agent/architecture.md) | 双后端与客户端分工、SDK 与中间件选型、运行控制和工具授权 |
| [助手接口指南](agent/api-guide.md) | 会话和设置接口、图文消息、业务对象引用、AG-UI 事件、运行控制、提问与工具确认、Canvas 保存与编辑上下文 |
| [助手服务开发与运行](agent/development.md) | 服务配置、迁移、启动、验证和接口代码生成 |
| [上下文工程设计](agent/design/context-engineering.md) | 多模态消息与增量持久化、提示缓存、滚动摘要、Mem0 批量提取与记忆工具 |
| [Web 助手产品设计](agent/web-product-design.md) | 业务入口、对话与编辑区布局、跨标签页操作与恢复 |
| [Web 助手接入架构](agent/web-client.md) | Vue、AG-UI、A2UI Web Core 与 Lit、流式 Markdown 和集成验证 |
| [鸿蒙客户端产品设计](agent/harmonyos-product-design.md) | 业务页面、助手对话、内嵌界面、独立编辑区与提问卡片 |
| [鸿蒙客户端架构与技术选型](agent/harmonyos-client.md) | ArkUI 与 MVVM、业务 SDK、AG-UI 传输、AGenUI 数据同步与恢复 |
| [鸿蒙客户端开发与运行](agent/harmonyos-development.md) | SDK 生成、依赖安装、模拟器联调、网关配置与发布构建 |
| [2.0 待决与后续演进事项](agent/open-questions.md) | 课程要求、端侧兼容性、图文消息与增量检查点验证及后续扩展条件 |

## 其他资料

| 目录或文件 | 用途 |
| --- | --- |
| [1.0 架构图册](core/architecture-diagrams.md) | 核心数据总 ER 图、治理与事件订阅、登录会话、私聊与文件生命周期 |
| [reviews/](reviews/README.md) | 工程评审、实现差距及验证记录，按任务查阅 |
| [coursework/](coursework/README.md) | 2.0 早期设计、M1～M4 阶段交付、协作与答辩材料 |
| [archive/](archive/README.md) | 原 P0～P4 课程材料及完整性清单，只供历史追溯 |
| [openapi.yaml](openapi.yaml) | 由 Controller/DTO 导出的实际接口契约 |
| [数据库迁移脚本](../core-service/src/main/resources/db/migration/) | Flyway 维护的完整数据库结构与增量迁移 |

1.0 开发以 `core/` 为准，2.0 助手服务开发以 `agent/` 为准。课程材料和历史归档供追溯。工程评审用于记录实现与规格的差距。文件存储的实现与验证见[本地文件存储实施与验证](reviews/local-file-storage-gap.md)。
