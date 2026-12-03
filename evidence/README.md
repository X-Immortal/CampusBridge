# 证据包总索引（2026-12-03）

> 评审先看这一页：每个里程碑“要证明什么 → 证据在哪 → 一条命令复现”。
> 当前基线：**契约 30/30、后端 342 项（0 失败 / 40 跳过）、评测 40/40、红队 5/5、三故障 3/3、HAP 575 KB**。

---

## 一、四条命令复现全部硬指标

```powershell
cd D:\MWSE-2026\CampusBridge

# 1) 契约 + transport + domain
cd contract; npm run check; cd ..

# 2) 后端全量测试（H2，不需要 MySQL）
cd backend; mvn -o test; cd ..

# 3) 评测 + 红队 + 故障（先按 docs/coursework/RUNBOOK.md 起 demo；红队要加夹具）
cd evals; node run.mjs --live http://127.0.0.1:8081
node evals/redteam/run.mjs --base http://127.0.0.1:8081
node evals/faults/run-faults.mjs --base http://127.0.0.1:8081
cd ..

# 4) HAP 编译
powershell -ExecutionPolicy Bypass -File scripts/build-app.ps1
```

起 demo（规则基线，H2 内存库）：

```powershell
mvn -o -f backend/pom.xml spring-boot:run "-Dspring-boot.run.profiles=demo" "-Dspring-boot.run.useTestClasspath=true"
```

现场挑战一键复现（后端起着时）：

```powershell
node scripts/challenge-demo.mjs
# 期望：CHALLENGE PASS 8/8
```

---

## 二、按里程碑索引

### M1 · 需求、本体、Harness

| 要证明什么 | 证据 | 复现 |
|---|---|---|
| 5 类人物 + 18 条微需求，每条带来源/状态/责任人/证据 | `docs/coursework/M1-needs.md` | 读 |
| 访谈（4 份二手，如实标注） | `docs/coursework/M1-interviews.md` | 读 |
| 本体 20 概念 / 23 关系 / 15 约束，每个有定义+例子+反例 | `docs/coursework/M1-ontology.md`、`backend/.../ontology/campus-ontology.v1.json` | `GET /api/ontology` |
| 本体真的改变行为 | `docs/coursework/M1-demo.md` §5（改 K09 → 409）、`PolicyEngineTest` 19 条 | 现场改 JSON + `POST /api/ontology/reload` |
| 1.0 接管审计 | `docs/coursework/M1-baseline-audit.md` | 读 |
| 四类卡片 + 三条流程 | `evidence/M1/screenshots/01–05`、`evidence/M2/screenshots/01–04` | 打开 `/ai-demo/` |
| 确认才写库 / 旧卡失效 | `evidence/M1/logs/k13-*.log`、`AgentFlowTest` | `mvn -o -q "-Dtest=AgentFlowTest" test` |
| 追溯矩阵 | `docs/coursework/M1-traceability.md`（5 全链 / 9 部分 / 4 缺口，缺口已进 failures） | 读 |
| AI 台账（含 1 条被推翻） | `docs/coursework/ai-ledger.md` ⭐ | 读 |
| 失败库 → 评测资产 | `docs/coursework/failures.md`（9 条，8 条回归） | 读 |

> M1 的三次活动：用户测试与跨组评审未做真人；飞轮按 `docs/coursework/M4-flywheel.md` 用 AI 扮演参与者。
> 答辩时主动说明，不要等评委问。

### M2 · 客户端、流式、可信执行

| 要证明什么 | 证据 | 复现 |
|---|---|---|
| 四类卡片渲染 | `evidence/M2/screenshots/01–04`、`app/.../renderer/CardRenderer.ets` | 模拟器「四类卡片渲染演示」 |
| 坏卡拒绝 | `evidence/M2/screenshots/05-bad-card-rejected.png`、`ui/cardGuard.ts` | 坏卡页签 |
| 真实链路（对话→确认→建单） | `evidence/M2/screenshots/06-real-link-e2e.png` | App「进入助手对话」 |
| 五种 SSE 事件 + 去重/游标/缺口 | `contract/PROTOCOL.md`、`contract/test/transport.test.ts`、`docs/coursework/M2-protocol.md` | `cd contract; npm run check` |
| 旧卡 409 / 幂等只建一单 | `AgentFlowTest`、`evals/faults` ② | `mvn -o -q "-Dtest=AgentFlowTest" test` |
| 九条最小测试 | `docs/coursework/M2-tests.md`（9 ✅） | 按表逐行 |
| 冷启动恢复 / 投影裁剪 | `DraftStore.restore`、`CardProjector`、`domain.test.ts`、`CardProjectorTest` | `npm run check` |
| 手机 + 平板投影 | Shell `≥840vp` 代码；**平板实拍未补** | 见缺口 |

### M3 · Agent、模型、容量、可靠性

| 要证明什么 | 证据 | 复现 |
|---|---|---|
| LLM 部署 ADR 四问 | `docs/coursework/M3-adr-llm.md` | 读 |
| 路由/配额/缓存/成本 | `ModelGatewayPlanTest` 5 项、`model.*` 事件 | `mvn -o -q "-Dtest=ModelGatewayPlanTest" test` |
| 三类压测有数字 | `docs/coursework/M3-slo-loadtest.md`、`evals/reports/load-2026-11-23T06-27-16-187Z.json` | `node evals/load/run-load.mjs` |
| 三种故障现场演练 | `evidence/M3/10-faults-2026-12-03.txt`（3/3；历史 `09-faults-2026-11-29.txt`） | `node evals/faults/run-faults.mjs` |
| 一个 trace_id 串全链 | `evidence/M3/08-trace-2026-11-29.txt`、`08b-trace-llm-2026-11-29.json` | `node scripts/smoke-assistant.mjs` |
| 三级降级 | `evidence/M3/screenshots/03-l2-degraded-2026-12-03.png`、`00/01-*.json` | 停后端 → App 横条；`context.model=unavailable` → 规则 |
| App 页面/任务页 | `evidence/M3/screenshots/00–02-2026-12-03.png` | 模拟器 |

### M4 · 事件、记忆、治理、评测、红队、挑战

| 要证明什么 | 证据 | 复现 |
|---|---|---|
| 16 类交互事件 + 五版本 | `docs/coursework/M4-data.md`、`EventRecorderVersionTest` | `mvn -o -q "-Dtest=EventRecorderVersionTest" test` |
| 个人记忆三类（声明/推测/临时） | `docs/coursework/M4-data.md`、`MemoryStoreTest` 6 项、`MemoryControllerIntegrationTest` 4 项 | `mvn -o -q "-Dtest=MemoryStoreTest,MemoryControllerIntegrationTest" test` |
| 记忆影响交互（挑战原题） | `evidence/M4/03-challenge-2026-12-03.txt`（8/8） | `node scripts/challenge-demo.mjs` |
| 数据目录/质量/权限/血缘 | `docs/coursework/M4-data.md`、`deploy/mysql/governance.sql` | 读 + SQL |
| 40 条固定评测 | `evals/reports/run-2026-12-03T01-50-08-229Z.json`（40/40） | `node evals/run.mjs --live …` |
| 红队五类（攻击→结果→风险→修复→复测） | `docs/coursework/M4-redteam.md`、`evidence/M4/04-redteam-2026-12-03.txt`（5/5） | `node evals/redteam/run.mjs` |
| 现场挑战 | `evidence/M4/03-challenge-2026-12-03.txt`、`screenshots/01–04` | `node scripts/challenge-demo.mjs` |
| 数据飞轮 | 设计 + AI 参与者协议 `docs/coursework/M4-flywheel.md`；**实测未跑** | 见缺口 |

---

## 三、缺口清单（答辩主动说）

| 缺口 | 现状 | 口径 |
|---|---|---|
| 真人用户测试 / 跨组本体评审 | 未做（选修课 + 约不到另一组） | AI 扮演方案见 `docs/coursework/M4-flywheel.md`；不冒充真人 |
| 数据飞轮实测 | 只有设计 + 协议 | 答辩讲“装置可复现”，不填假数字 |
| 平板实拍 | 只有 `≥840vp` 代码 | 用手机 + 代码讲“职责不同”，不硬说拍过 |
| 冷启动恢复实拍 | 代码 + 契约测试 + HAP 编译通过 | 现场可演：杀 App 重进，会话从快照恢复 |
| 真模型 A/B（同题集） | 只有单条真模型 trace | 讲通道与降级，不吹“40 条全走模型” |
| 追溯矩阵 4 条 ☐ | 已进 `failures.md` | 讲清“缺口也是交付物” |

---

## 四、评审当天自检（逐项打勾）

- [ ] 后端 demo 起来，`/api/v1/tasks` 返回 200
- [ ] `hdc fport ls` 两条 `[Reverse]` 都在（模拟器重启后要重跑 `emulator-net.ps1`）
- [ ] App 首页显示「后端在线」
- [ ] `node scripts/challenge-demo.mjs` → 8/8
- [ ] `node evals/run.mjs --live …` → 40/40
- [ ] `node evals/faults/run-faults.mjs` → 3/3
- [ ] 红队夹具已加载 → 5/5
- [ ] 关后端 → App 出现 L2 横条 → 重启后端 → 重试恢复
- [ ] 点历史确认卡 → 409 K13
- [ ] 同一请求发两次 → 只建一单
- [ ] 录屏备份在本地（不依赖现场网络）
