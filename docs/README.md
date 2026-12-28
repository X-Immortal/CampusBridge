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

## 2.0 Agent 与鸿蒙客户端

2.0 校园助手通过 1.0 业务接口协助用户表达需求、比较方案和办理业务。鸿蒙应用同时提供业务页面和助手对话。

| 2.0 核心文档 | 内容 |
| --- | --- |
| [2.0 需求规格](agent/srs.md) | 用户目标、协作场景、操作确认设置与验收条件 |
| [2.0 总体架构](agent/architecture.md) | 双后端与客户端分工、消息与上下文、生成式 UI、工具执行与授权 |
| [上下文工程设计](agent/design/context-engineering.md) | 长对话分段压缩、滚动摘要、记忆检索与框架能力选择 |
| [鸿蒙客户端产品设计](agent/harmonyos-product-design.md) | 手机主导航、业务页面布局、校园助手与业务页面的衔接、共享组件和宽窄屏适配 |
| [鸿蒙客户端架构与技术选型](agent/harmonyos-client.md) | HarmonyOS 客户端双形态目标、MVVM + State V2 架构、OpenAPI TS SDK、`HarmonyAgent` 适配、FluidMarkdown/AGenUI 与 PoC 验证项 |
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
