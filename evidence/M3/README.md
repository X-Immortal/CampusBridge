# M3 证据包

> 2026-11-29 更新（原验收 2026-11-23）。环境：Windows + Java 23（Maven `--release 17`）+
> demo H2（规则基线/真实模型两种跑法）+ 模拟器 `127.0.0.1:5555`（Phone / API 22）。
> 后端 `http://127.0.0.1:8081`，App 通过 `scripts/emulator-net.ps1` 的 `hdc rport 8081` 访问。

## 1. 构建与安装

| 项 | 结果 | 文件/命令 |
|---|---|---|
| 后端全量测试 | **311 项，0 失败，0 错误，40 跳过，BUILD SUCCESS**（2026-11-29） | `cd backend && mvn -o test` |
| M3 定向测试 | `ModelGatewayPlanTest` 5 + `FaultSwitchTest` 3 + `EventRecorderVersionTest` 2 + `TraceIdIntegrationTest` 1 | `mvn -o -q "-Dtest=ModelGatewayPlanTest,FaultSwitchTest,EventRecorderVersionTest,TraceIdIntegrationTest" test` |
| HAP 编译 | **BUILD SUCCESSFUL，entry-default-unsigned.hap 457 KB**（2026-11-29，含冷启动恢复/trace 头） | `powershell -File scripts/build-app.ps1` |
| 模拟器安装 | `install bundle successfully`，`EntryAbility` `state #FOREGROUND` | `05-aa-dump.txt`（2026-11-23） |

## 2. App 实测（布局树，2026-11-23）

模拟器 `snapshot_display` / `uitest screenCap` 返回 `Failed to get display pixelMap`
（屏幕像素图拿不到），因此用 `uitest dumpLayout` 保存**真实布局树**作为证据；
每条 `01–04` 都能搜到对应文本。2026-11-27 截图接口已恢复，新的 M2/M3 真截图待补。

| 文件 | 验证点 | 关键文本 |
|---|---|---|
| `00-l2-degraded.json` | 后端停掉/探针失败时的 L2 降级 | `L2 降级`、`后端离线`、`重试` |
| `01-shell-online.json` | Shell 底部导航 + 后端在线 + L2 未触发 | `助手`、`任务`、`后端在线` |
| `02-task-tab-empty.json` | 任务页空态 | `任务广场`、`共 0 条`、`暂时没有` |
| `03-task-list.json` | 助手建单后任务出现 | `共 1 条`、`帮取3个快递`、`待接单`、`¥8` |
| `04-task-detail.json` | 任务详情页字段 | `任务详情`、`报酬`、`截止时间`、`完成标准`、`演示同学` |
| `05-aa-dump.txt` | App 前台运行 | `state #FOREGROUND` |

**L2 降级**：把后端停掉/探针失败时，Shell 顶部出现
`L2 降级：后端不可用，助手暂停；任务页可重试`，助手按钮 `enabled=false`
（见 `00-l2-degraded.json`）；重启后端并点「重试」后恢复 `后端在线`（见 `01-shell-online.json`）。

## 3. trace、压测与故障

| 项 | 结果 | 文件 |
|---|---|---|
| trace（规则基线） | `TRACE-CHECK PASS`，8 条事件：`session.started → … → tool.success → task.created → confirm.replay` | `08-trace-2026-11-29.txt` |
| trace（真实模型 DeepSeek Flash） | `TRACE-CHECK PASS`，12 条事件：`model.route/cache.miss/success/cost`、`tool.request/success`、`task.created`、`confirm.replay` | `08b-trace-llm-2026-11-29.txt`；原始 JSON `08b-trace-llm-events-2026-11-29.json` |
| 50 并发完整链路 | 50/50，0 错误，97.12/s，P95 500.5ms | `evals/reports/load-2026-11-23T06-27-16-187Z.json` |
| 20 并发 SSE | 20/20，首帧 P95 64.1ms，结束 P95 74.8ms | 同上 |
| 10 并发同幂等键确认 | 10/10，唯一 taskId=1，重复建单 0 | 同上 |
| 三个故障 | **3/3 PASS**（模型超时降级、重复工具调用、流中断重连） | `09-faults-2026-11-29.txt` |
| M4 红队（回归） | **5/5 PASS** | `node evals/redteam/run.mjs --base http://127.0.0.1:8081`（需按 `docs/M4-redteam.md` 加载夹具） |
| 真实模型链路（OpenCode Go / DeepSeek Flash） | `mode=llm`、`degraded=false`、`confirm OK taskId=1`、10 条流事件 | `08b-trace-llm-2026-11-29.txt`；命令见 `docs/M3-opencode-run.md` |

## 4. 本轮修掉的问题

- **真模型确认被 `title is required` 打回**：LLM 只给槽位不给标题；`AgentOrchestrator.ensureTitle`
  用目标原话兜底（标 `INFERRED`，≤24 字），确认卡带标题后 200 建单。测试：`TitleFallbackTest`。
- **trace 只到服务端**：客户端 `Assistant.ets` 现在生成 `X-Trace-Id` 并随每个请求带上；
  服务端 `TraceIdFilter` 透传，`/api/events?traceId=` 可按一个 id 拉全链路。
- **M2 投影**：`CardProjector` 先按身份裁动作再校验；`CardProjectorTest` 覆盖。
- 任务详情页 `deliveryLocation=null` 崩溃；demo schema 缺 `user_profiles` 导致任务列表 500
  （见 `06-fixed-issues.md`，11/23 已修）。

## 5. 复现命令

```powershell
# 后端（H2 需要 test classpath 才有 h2 driver）
mvn -f backend/pom.xml spring-boot:run "-Dspring-boot.run.profiles=demo" "-Dspring-boot.run.useTestClasspath=true"

# 全量测试
cd backend; mvn -o test

# 压测 / 故障
node evals/load/run-load.mjs --base http://127.0.0.1:8081
node evals/faults/run-faults.mjs --base http://127.0.0.1:8081

# trace：同一个 X-Trace-Id 跑完整链路并按 traceId 拉事件
node scripts/smoke-assistant.mjs
# 末尾应看到 TRACE-CHECK PASS；要存原始 JSON 就设 TRACE_DUMP=路径

# App
powershell -ExecutionPolicy Bypass -File scripts/build-app.ps1
powershell -ExecutionPolicy Bypass -File scripts/emulator-net.ps1
hdc install -r app/entry/build/default/outputs/default/entry-default-unsigned.hap
hdc shell aa start -a EntryAbility -b edu.nju.campusbridge2
```
