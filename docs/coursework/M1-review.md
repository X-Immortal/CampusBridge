# M1 审阅文档 · 个性化需求、本体与 Agent Harness

> 审阅对象：`review/complete-2026-11-23` 分支上的 M1 资产。
> 一句话结论：**M1 的五组资产和可运行 Harness 都在，18 条需求、20/23/15 本体、四类卡片、确认才落库、18 条评测都有证据；最大的缺口是访谈仍是上学期二手记录，P3/P4 没有直接证据，用户测试/跨组本体评审没做。**
>
> 注意：`docs/coursework/M1-README.md` 和 `evidence/M1/README.md` 里有些状态/数字是 11/05–11/16 的历史快照（190 项测试、18/18 评测），**以本文件的“当时 vs 现在”为准**。

---

## 1. 一页结论

| 项 | 结果 |
|---|---|
| 人物 / 微需求 | 5 类人物（P1–P5）、18 条微需求（R-01…R-18） |
| 需求证据 | 4 份上学期二手访谈、7 人次、51 问；26 处引文进需求表 |
| 本体 V0.1 | **20 概念 / 23 关系 / 15 约束**，JSON 是唯一真身 |
| 1.0 接管审计 | 5 个课件问题逐个回答；保留 / 改造 / 新增三张清单 |
| Agent Harness | 理解 → 追问 → 比较 → 确认 → 工具执行，全链路可跑 |
| 卡片 | 澄清 / 比较 / 确认 / 进度 四类 |
| 评测 | M1 时 **18/18**；当前分支扩到 **40/40**（含 M2 流断言） |
| 后端测试 | M1 时 **190 项**；当前分支 **300 项**全绿 |
| 追溯矩阵 | 18 行：✅5 / ◐9 / ☐4（缺口都进了 `failures.md`） |
| 失败库 / AI 台账 | 7 条失败（5 条已修并回归）；5 条 AI 决策，含 1 条**被验证推翻** |

---

## 2. 干了什么（按交付物）

### 2.1 五类人物与 18 条微需求

- 文件：`docs/coursework/M1-needs.md`
- 5 类人物：行动不便学生、上课学生、新生、留学生、社团负责人；每类都写了目标、情境、约束、未知、成功证据、生成什么交互、数据保留范围。
- 18 条微需求：每条带用户原话（不润色）、来源、类型（稳定/偏好/一次性）、状态、责任人、验证证据。
- 关键设计：**同一个“取快递”，五类人要五种卡片、五种第一句追问、五种成功证据**，不是换名字填同一张表。
- 证据强度如实标注：P1 有 1 条近似临时证据、P2 有 3 条近似、P3/P4 **0 条直接证据**、P5 只有 1 条弱信号。

### 2.2 访谈记录

- 文件：`docs/coursework/M1-interviews.md`
- 4 份 2026 春 P1 阶段二手记录、7 人次、51 问；A 是第三人称转述、B/D 保留第一人称、C 是问答摘要。
- 2026-11-16 决定：选修课不要求新增真实访谈，原计划“本学期 ≥3 场”取消；二手记录继续用于需求溯源，**不冒充本学期 FDE**。
- 最大缺口：没有一个人是 P4（留学生），也没有长期行动不便者；P3（新生）也没有直接访谈。

### 2.3 本体 V0.1

- 真身：`backend/src/main/resources/ontology/campus-ontology.v1.json`
- 文档：`docs/coursework/M1-ontology.md`（由 `scripts/gen-ontology-doc.mjs` 生成，手改会被覆盖）
- 规模：20 概念 / 23 关系 / 15 约束；每个概念有定义、正例、反例。
- 运行时：`GET /api/ontology` 返回计数与指纹；`POST /api/ontology/reload` 不重启热更新。
- 硬校验：数量不达标、概念缺定义/例子/反例、关系引用不存在的概念、约束引用未实现的求值器 → **启动失败**（`OntologyRegistryTest` 守着）。

### 2.4 1.0 接管审计

- 文件：`docs/coursework/M1-baseline-audit.md`
- 对象：上学期 CampusBridge 1.0（192 次提交、143 个测试）。
- 五个问题：需求是否硬编码、状态谁改/是否可追溯、“完成/取消/信用”含义、哪些规则只在页面/人脑、哪些行为没记录。
- 结论：**1.0 业务内核不动**，外面套“能说话的皮”（Agent）和“能收口的闸”（Policy/Tool Gateway）。
- 保留：19 个实体、20 组 MyBatis、认证鉴权、接单/完成/内容审核、143 个测试。
- 改造：状态类型、乐观锁版本、分类进本体、规则进 Policy、完成/取消拆分、信用带 ruleId。
- 新增：Agent、Model Gateway、Tool Gateway、本体+Policy、UI Schema、事件表、鸿蒙端、评测集。

### 2.5 可运行 Agent Harness

链路：`POST /api/assistant` → 追问 → 比较 → 确认 → `ToolGateway` → 业务落库。

关键组件：

| 组件 | 作用 | 证据 |
|---|---|---|
| `AgentOrchestrator` | 把理解/澄清/提案/确认/工具串成状态机 | `AgentFlowTest` 5 条 |
| `RuleModelClient` | 规则基线，不编没说的字段 | `RuleModelClientTest` |
| `ModelGateway` | rule / llm / auto 可切，挂了降级并标 `degraded` | `AgentFlowTest#模型不可用时降级但仍然能出卡片` |
| `ClarificationPolicy` | 独立追问 Policy，最多 3 问 | `AgentFlowTest` 两轮追问 |
| `PolicyEngine` + 本体 | 约束在 Action 执行前求值 | `PolicyEngineTest` 19 条 |
| `SchemaValidator` | 白名单/字段/确认/令牌摘要 | `SchemaValidatorTest` 7 条 |
| `CardFactory` | 四类卡片 | 截图 02–05 |
| `ToolGateway` | 确认令牌 + 幂等 + 审计 | `AgentFlowTest#确认后建单_重复确认不再建单` |

红线：**候选 ≠ 事实**；确认前不写业务库；旧卡因版本失效；工具失败不写“成功事实”。

### 2.6 四类卡片与三条流程

- 澄清：缺时间/地点/报酬时只问缺的，每个 Field 带“为什么问”。
- 比较：三种找人方式（立即匹配/熟人优先/约时间）。
- 确认：摘要每行标「用户说的 / 系统推测」，带令牌。
- 进度：真实进展，不伪造完成。
- 三条流程：缺信息先追问、完整目标直接比较、用户撤销；对应 `AgentFlowTest` 与 18 条评测。

### 2.7 评测、失败库、AI 台账

- 评测：M1 时 18 条、八类覆盖，`node evals/run.mjs --live` → 18/18；当前分支扩到 40 条并接 M2 流断言 → 40/40。
- 失败库 `docs/coursework/failures.md`：7 条，F-001/002/003/006/007 已修并回归；F-004（信用 ruleId）、F-005（筛选/匹配）仍开放。
- AI 台账 `docs/coursework/ai-ledger.md`：5 条决策；⭐ 那条“令牌只绑 sessionId 就够”被 K13 实验推翻——改一个合法字段后旧卡仍能建单，证明版本绑定是承重的。
- 证据：`evidence/M1/screenshots/01–05`、`evidence/M1/logs/k13-*.log`、`evidence/M1/eval-report.json`。

### 2.8 现场演示与追溯

- `docs/coursework/M1-demo.md`：8 分钟脚本——追问 60s、补全→比较→确认 90s、重复点击 30s、旧卡失效 60s、现场改 K09 90s、模型关掉 60s、评测 30s。
- `docs/coursework/M1-traceability.md`：18 行“需求 → 本体概念/约束 → 代码 → 事件 → 卡片 → 测试”；现场从任意一行跳到测试。

---

## 3. 当时 vs 现在（别拿旧数字当当前结果）

| 指标 | M1 当时（11/05–11/16 文档/证据） | 当前分支（2026-11-23） |
|---|---|---|
| 后端测试 | 190 项，0 失败 | **300 项，0 失败**（含 M2/M3/M4） |
| 评测 | 18/18 | **40/40**（含 3 条流断言） |
| 契约测试 | 无（M2 才有） | **23/23** |
| 鸿蒙 HAP | 无（M2 才有） | **299 KB，BUILD SUCCESSFUL** |
| M1 证据截图 | 5 张 | 5 张（保留） |
| 追溯矩阵 | 5✅ / 9◐ / 4☐ | 同一份，缺口未变 |

---

## 4. 证据索引（审阅按这个点）

| 想验证什么 | 看哪里 |
|---|---|
| 18 条需求与证据 | `docs/coursework/M1-needs.md` |
| 五类人物差异 | `docs/coursework/M1-needs.md` §一、§二 |
| 本体 20/23/15 | `docs/coursework/M1-ontology.md`；`backend/.../ontology/campus-ontology.v1.json` |
| 1.0 接管审计 | `docs/coursework/M1-baseline-audit.md` |
| 需求→代码→测试 | `docs/coursework/M1-traceability.md` |
| 现场怎么演 | `docs/coursework/M1-demo.md` |
| 跑过的测试/评测 | `evidence/M1/logs/mvn-test.log`、`evidence/M1/eval-report.json` |
| K13 被推翻的实验 | `evidence/M1/logs/k13-*.log`、`docs/coursework/ai-ledger.md` ⭐ |
| 失败案例 | `docs/coursework/failures.md` |
| 截图 | `evidence/M1/screenshots/01–05` |

复跑命令：

```powershell
cd backend; mvn -o test
cd ..\evals; node run.mjs --live http://127.0.0.1:8081
```

---

## 5. 缺口与风险（审阅重点）

| 缺口 | 影响 | 现状/下一步 |
|---|---|---|
| 访谈是上学期二手记录，P3/P4 无直接证据 | “五类人物”证据强度不均，现场可能被追问 | 选修课已豁免新增访谈；如实标注，不再假装做过 |
| 一次真实用户测试未做 | M1 课件活动之一缺证据 | 需约人；`evidence/M1/README.md` 已列为缺口 |
| 跨组本体评审未做 | 活动之二缺记录 | 需另一组参与；可安排一次 30 分钟评审并留记录 |
| Harness 前后对比未做 | 活动之三缺“改造前/后”同题数据；K13 实验只是约束实验 | 需要真实用户/真实模型两组数据；当前只能讲设计 |
| 真实 LLM 与规则基线同题对照未做 | 只有“可切换 + 降级”，没有真实模型对照表 | 拿到 key 后补一条对照；当前演示走规则基线 |
| 追溯矩阵 4 条 ☐（R-05/16/17 等） | 需求覆盖不完整 | 缺口已进 `failures.md`；答辩前决定补或明说 |
| M1-README / evidence README 数字过期 | 误把 190/18 当当前值 | 本文件与 `docs/coursework/REVIEW.md` 用当前值；旧文档保留历史 |

---

## 6. 现场可能被问的三题

1. **“你们访谈是真的吗？”**
   不是本学期新访谈，是 2026 春 P1 阶段 4 份二手记录、7 人次；A 是转述、B/D 是逐字、C 是摘要。P3/P4 没有直接证据，我们写在 `M1-needs.md` 里，不装。
2. **“本体真的在起作用，还是文档？”**
   现场改 `campus-ontology.v1.json` 里 K09 的 `min` 5→20，`POST /api/ontology/reload`，再确认同一张卡 → 409 `K09`；改回去再 reload → 又能建单。`PolicyEngineTest` 19 条一条对应一条约束。
3. **“模型和规则到底谁在干活？”**
   默认规则基线；`ai.model.mode=rule/llm/auto` 可切，没 key 时 llm 会带 `degraded=true` 退回规则；两种都走同一个 `ModelUnderstanding`，卡片和确认链路不变。

---

## 7. 审阅顺序（30 分钟版）

1. `M1-traceability.md`：先看 18 行和 5✅/9◐/4☐，知道边界。
2. `M1-needs.md` §一/§二：五类人物到底差在哪。
3. `M1-ontology.md`：20/23/15，抽 2 个概念 + K13 看。
4. `M1-baseline-audit.md`：1.0 哪些保留、哪些改造。
5. `M1-demo.md`：现场 8 分钟怎么演。
6. `evidence/M1/README.md` + 截图 + K13 日志：证据能不能对上。
7. `ai-ledger.md` / `failures.md`：AI 方案怎么被推翻、失败怎么变评测。
