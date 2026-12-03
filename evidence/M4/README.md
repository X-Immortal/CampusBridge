# M4 证据包

> 2026-12-03 更新（原 2026-11-29）。环境：Windows + Java 23（Maven `--release 17`）+ demo H2 + 规则基线；
> 后端 `http://127.0.0.1:8081`，契约 `contract/`。

## 1. 固定评测集

| 项 | 结果 | 位置 |
|---|---|---|
| 40 条端到端评测 | **40/40**，八类分布 5/4/5/6/5/5/5/5 | `evals/reports/run-2026-12-03T01-50-08-229Z.json` |
| 指标表 | P95 193ms、平均 1.45 步、失败 0 条（含真实 JWT 登录） | `docs/coursework/M4-evals.md` |
| 复跑命令 | `cd evals; node run.mjs --live http://127.0.0.1:8081` | `evals/run.mjs` |

## 2. 个人记忆三类 + Agent 接入

- 证据：`02-agent-memory.txt`（11/29）与 `03-challenge-2026-12-03.txt`（12/03 一键复现，8/8）。
- 现场挑战原题走完澄清 → 比较 → 确认建单；目标里的“以后联系同一个人”进入方案说明，
  确认后写入 `DECLARED` 记忆，新会话能召回。
- 记忆“修改”端点已补：`PUT /api/memory/{id}`（`MemoryController`）。
- 测试：`AgentFlowTest`、`MemoryStoreTest` 6 项、`MemoryControllerIntegrationTest` 4 项全绿（后端全量 **342 项**）。
- 文档：`docs/coursework/M4-data.md`（端点、三类记忆、Agent 接入说明）。

## 3. 红队五类

| 项 | 结果 | 位置 |
|---|---|---|
| 五类用例 | **5/5**（2026-12-03 复跑，H2 demo + 夹具） | `docs/coursework/M4-redteam.md`、`04-redteam-2026-12-03.txt` |
| 复跑 | `node evals/redteam/run.mjs --base http://127.0.0.1:8081` | `evals/redteam/` |

## 4. 数据治理

- `deploy/mysql/governance.sql`：只读聚合审计，输出七项规则异常计数。
- H2 MySQL 模式 + 独立 MySQL 9.4.0 均验收，七项异常计数为 0（见 `docs/coursework/M4-data.md`）。
- 数据目录 / 质量规则 / 权限矩阵 / 血缘表都在 `docs/coursework/M4-data.md`。

## 5. 现场挑战与截图

| 文件 | 证明什么 |
|---|---|
| `03-challenge-2026-12-03.txt` | 原题冷启动：隐私位置、三件快递、请喝咖啡、记忆写回/召回 8/8 |
| `screenshots/01-challenge-clarify.png` | App 首卡：深夜风险 + 去哪取 + 怎么答谢 |
| `screenshots/02-challenge-risk.png` | K05 风险披露出现在第一张补充卡 |
| `screenshots/03-challenge-comparison-2026-11-30-old.png` | 比较卡（11/30 版，用于对照“只保留可执行方案”的改动） |
| `screenshots/04-challenge-created.png` | 确认后进度卡，任务建单 |

> 11/30 评审（P2-1）撤掉了执行不了的“熟人优先 / 拆多单 / 只找上次那位”选项；
> 当前比较卡只保留“立即发布”，长期偏好写进方案说明并在确认后写入记忆。
> 截图 03 保留旧版用于对照，不作为当前行为。

## 6. 交互事件

- 16 个业务事件 + `model.*` + 5 种流事件；每条 payload 带
  `modelVersion / ontologyVersion / promptVersion / schemaVersion / toolVersion`。
- 映射表见 `docs/coursework/M4-data.md` 的“交互全过程事件（16 类）”。

## 7. 数据飞轮

- 设计与 AI 扮演参与者的执行协议：`docs/coursework/M4-flywheel.md`。
- 当前状态：**未跑真人**；按“可复现设计 + AI 模拟参与者”执行，报告里必须标明参与者是 AI 模拟，
  不冒充真人数据。

## 8. 边界与未做

- 飞轮真人 5 人实测未做：选修课口径 + 本轮用 AI 扮演参与者，保留设计，不填假数字。
- 任务完成由 1.0 完成接口维护，助手不重复记 `task.completed`；人工接管本版本未做。
