# 交付文档索引

四个里程碑要交的东西都在这里。**空表结构已经搭好，直接往里填**，不要另起新文件。

| 里程碑 | 文件 | 内容 | 负责人 | 状态 |
|---|---|---|---|---|
| M1 | [M1-needs.md](M1-needs.md) | 5 类人物 + 18 条微需求 + 证据账本 | A | ☑ |
| M1 | [M1-interviews.md](M1-interviews.md) | FDE 现场记录（4 份二手访谈；选修课不要求新增，已移除） | A | ◐ |
| M1 | [M1-ontology.md](M1-ontology.md) | 本体 V0.1：20 概念 / 23 关系 / 15 约束（由 JSON 生成） | A | ☑ |
| M1 | [M1-baseline-audit.md](M1-baseline-audit.md) | **1.0 接管审计**：旧语义发现/保留/改造/迁移（课件 02 p68） | A | ☑ |
| M1 | [M1-traceability.md](M1-traceability.md) | 需求→本体→代码→事件→卡片→测试 追溯矩阵 | A | ☑ |
| M1 | [M1-demo.md](M1-demo.md) | **现场演示脚本**：8 分钟演完追问→出卡→建单→改约束 | 全员 | ☑ |
| M2 | [M2-schema.md](M2-schema.md) | UI Schema 规范 + 白名单 + 校验规则 | C | ☑ |
| M3 | [M3-adr-llm.md](M3-adr-llm.md) | LLM 部署 ADR + 路由策略 + 成本预算 | B | ☑ |
| M3 | [M3-slo-loadtest.md](M3-slo-loadtest.md) | 压测 + SLO + 三种故障注入 | B | ☑ |
| M4 | [M4-data.md](M4-data.md) | 事件表 + 数据目录 + 质量 + 权限 + 血缘 | D | ☑ |
| M4 | [M4-evals.md](M4-evals.md) | ≥40 条评测集 + 数据飞轮实验 | D | ◐ 飞轮见 [M4-flywheel.md](M4-flywheel.md) |
| M4 | [M4-redteam.md](M4-redteam.md) | 红队五类 + 修复回归 | D | ☑ |
| 全程 | [ai-ledger.md](ai-ledger.md) | AI 任务采用/拒绝记录（含 1 条**被推翻**的方案） | 全员 | ☑ |
| 全程 | [failures.md](failures.md) | 失败案例库（8 条，6 条已回归；F-004/F-005 开放） | 全员 | ☑ |

> 截至 2026-12-03：契约 **30/30**、后端 **342 项**（0 失败 / 40 跳过）、评测 **40/40**、
> 红队 **5/5**、三故障 **3/3**、HAP **575 KB**。M4 飞轮尚未跑真人，
> 按 [M4-flywheel.md](M4-flywheel.md) 的 AI 扮演参与者协议执行并如实标注。

## 两条规矩

1. **每份文档必须有"证据"列**，写代码路径、测试名、截图编号，不能只写结论。
2. **填完就提交**，评审看的是最后一次提交的时间戳，不是现场补的 PPT。

## 状态标记

- ☐ 未开始
- ◐ 进行中
- ☑ 已完成且有人复核

---

详细要求见 [../大作业任务书.md](../../大作业任务书.md)。课件原文出处见 [../大作业梳理.md](../../大作业梳理.md)。
