# M2 · 九条最小自动化测试映射

> 本表把每条要求点到**一个真实存在的测试文件/用例**，并给出可直接复制的验收命令。
> 状态：✅ 已覆盖 / ◐ 部分覆盖（附原因）/ ❌ 未覆盖。

## 一、映射总表

| # | 课件要求 | 测试文件 / 用例 | 验收命令 | 状态 |
|---|---|---|---|---|
| 1 | 非白名单组件被拒绝 | `backend/.../ai/SchemaValidatorTest.java` → `非白名单组件整张卡被拒`；`contract/test/contract.test.ts` → `白名单会拒绝外来词`、`恶意卡片会被白名单拦住` | `cd backend; mvn -o -q "-Dtest=SchemaValidatorTest" test`；`cd contract; npm run check` | ✅ |
| 2 | 绑定不存在字段时失败 | `SchemaValidatorTest.java` → `绑定不存在的字段被拒`；`contract.test.ts` → `isKnownDraftField('dormitoryNumber') === false` | `cd backend; mvn -o -q "-Dtest=SchemaValidatorTest" test` | ✅ |
| 3 | 高风险 Action 缺少确认时失败 | `SchemaValidatorTest.java` → `高风险动作没有要求确认被拒`、`确认动作没有令牌被拒` | `cd backend; mvn -o -q "-Dtest=SchemaValidatorTest" test` | ✅ |
| 4 | Task Model 更新后旧授权失效 | `AgentFlowTest.java` → `改过内容之后旧确认卡失效`（K13）；`PolicyEngineTest.java` → `K13_令牌版本落后于当前版本被拒`；`TokenServiceTest.java` → `用过一次就失效`、`过期之后失效`；`contract/test/domain.test.ts` → `出卡后改字段：旧卡立即失效，确认被拒` | `cd backend; mvn -o -q "-Dtest=AgentFlowTest,PolicyEngineTest,TokenServiceTest" test`；`cd contract; npm run check` | ✅ |
| 5 | 同一幂等键只产生一次业务事实 | `AgentFlowTest.java` → `确认后建单_重复确认不再建单`（`verify(createTask, times(1))`）；`scripts/smoke-assistant.mjs` → `REPLAY` 段返回同一 `taskId` | `cd backend; mvn -o -q "-Dtest=AgentFlowTest" test` | ✅ |
| 6 | 刷新后恢复 `lastStableVersion` | `contract/test/domain.test.ts` → `冷启动恢复：lastStableVersion 落后不覆盖，新快照恢复草稿`；客户端 `app/entry/src/main/ets/pages/Assistant.ets` 的 `restoreSession` 调 `GET /api/assistant/sessions/{id}` | `cd contract; npm run check` | ✅ |
| 7 | 投影自动移除禁止动作 | `backend/.../schema/CardProjectorTest.java` → 只读身份移除 `Field/Choice` 与 `confirm/cancel/select`；`AgentFlowTest.java` → `只读身份拿到的卡片没有确认动作` | `cd backend; mvn -o -q "-Dtest=CardProjectorTest,AgentFlowTest" test` | ✅ |
| 8 | UI 展示值与工具参数摘要一致 | `SchemaValidatorTest.java` → `卡片展示值与令牌摘要不一致被拒`（`paramDigest` 比对）；`TokenServiceTest.java` → `签发后可以校验通过`（`paramDigest` 绑定） | `cd backend; mvn -o -q "-Dtest=SchemaValidatorTest,TokenServiceTest" test` | ✅ |
| 9 | 工具失败时不得写入成功事实 | `evals/cases/M1-015-工具失败.json`（`finalOutcome=DENIED`、`taskIdNull`）；`PolicyEngineTest.java` → `K06_没有确认令牌不能建单` | `cd evals; node run.mjs --live http://127.0.0.1:8081` | ✅ |

## 二、⑥ 和 ⑦ 现在怎么补的

### ⑥ 刷新后恢复 `lastStableVersion`（✅）
- **契约模型**：`DraftStore.restore(SessionSnapshot)` 做版本守卫，快照 `taskVersion` 落后就返回 `false`，不把界面拉回旧状态；测试 `domain.test.ts` 覆盖“落后忽略 / 更新恢复”。
- **客户端编排**：`Assistant.ets` 用 `PersistentStorage` 存会话 ID；冷启动 `aboutToAppear` 调
  `GET /api/assistant/sessions/{id}`，再用同一个 `applyResult` 重建卡片与阶段。
- **边界**：模拟器冷启动实拍还没补；代码和契约测试已过。

### ⑦ 投影自动移除禁止动作（✅）
- **服务端投影**：`CardProjector.project(card, viewer)` 对只读身份移除 `Field/Choice`、`confirm/edit/cancel/select`，
  清空令牌，再交给 `SchemaValidator` 校验；`CardProjectorTest` 覆盖确认卡/澄清卡/owner 三种情况。
- **接线**：`AgentOrchestrator.respond` 先投影再返回；`AgentFlowTest.只读身份…` 验证 HTTP 链路返回的卡没有可写动作。
- **第二道闸**：客户端 `cardGuard.ts` 仍对坏卡整卡拒绝；投影是“按身份裁剪”，不是把非法卡洗白。

## 三、全量回归

单条命令跑不全时，用整包验证，确保映射的测试都还绿：

```powershell
cd CampusBridge\backend;  mvn -o -q "-Dtest=SchemaValidatorTest,PolicyEngineTest,TokenServiceTest,AgentFlowTest" test
cd CampusBridge\contract; npm run check
cd CampusBridge\evals;    node run.mjs --live http://127.0.0.1:8081
```
 
