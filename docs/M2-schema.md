# M2 · UI Schema 规范

> 门槛：**≥4 类 Schema**、受限词汇表、白名单、校验器、**≥2 类任务视图**。
> 真身是 `contract/src/protocol/types.ts` + `whitelist.ts`；后端 `SchemaValidator` / `CardFactory`
> 与它同源。本文与代码冲突时以 `contract/src/**` 为准，并当天修文档。

**核心红线**：模型只生成**声明式 Schema**，客户端只渲染**白名单组件**；绝不在线执行模型生成的 ArkTS / JS / SQL。

---

## 一、传输信封

```jsonc
{
  "schemaVersion": "1.0",
  "cardId": "s-abc-card-3",
  "sessionId": "s-abc",
  "taskId": null,
  "taskVersion": 7,
  "kind": "confirmation",        // clarification | comparison | confirmation | progress
  "title": "确认一下",
  "blocks": [ /* 五种白名单块 */ ],
  "actions": [
    { "actionId": "confirm", "label": "确认发布", "kind": "primary", "requiresConfirmation": true }
  ],
  "warnings": [],
  "paramDigest": "…",            // 确认卡才有
  "token": { "value": "…", "expiresAt": "…", "nonce": "…", "paramDigest": "…" },
  "generatedBy": "rule"          // rule | llm
}
```

- `schemaVersion` 只认 `1.0`；未知版本客户端拒绝渲染。
- `taskVersion` 是草稿版本，每次字段变化 +1；确认令牌绑定它，旧卡立即失效。
- `paramDigest` 是「用户看到的摘要值」的摘要，必须与令牌里的摘要一致。
- 未声明字段在 1.0 里一律拒绝，不做「忽略未知字段」的兼容。

---

## 二、组件白名单（受限词汇表）

客户端只认这五种 block，**不在表里的一律整张卡拒绝**，不是静默丢掉那一块。

| 组件 | 用途 | 必填 | 禁止 |
|---|---|---|---|
| `Text` | 说明文字 | `text` | 空文本 |
| `Field` | 可编辑字段 | `field`、`label` | 绑定不存在的字段；缺 `answer` 动作 |
| `Choice` | 单选选项 | `options`（每项 `id` + `label`） | 空选项；模型杜撰的业务数据 |
| `Summary` | 确认摘要行 | `rows`（`label` + `value` + `source`） | 隐藏报酬/范围等关键行 |
| `Progress` | 进度 | `step`、`state`（`done/active/pending/failed`） | 伪造成功状态 |

**动作只有七种**：`answer`、`select`、`confirm`、`edit`、`cancel`、`retry`、`open`。
其中 **`confirm` 是唯一有副作用的动作**：必须在确认卡上、`requiresConfirmation=true`、且卡片带令牌。

### 校验器的三条硬规则

1. block `type` 不在白名单 → 拒绝整张卡；
2. `Field.field` 不在 23 个 `DraftField` 里 → 拒绝；
3. 高风险动作没有 `requiresConfirmation` 或确认卡没有令牌 → 拒绝；令牌摘要与卡片摘要不一致 → 拒绝。

### 投影（M2 第 ⑦ 条）

同一张卡给不同身份看时，先投影再校验：只读身份（`guest`）会移除 `Field` / `Choice`、
移除 `confirm/edit/cancel/select`，保留 `Text/Summary/Progress` 和 `open`，并清空令牌。
实现：`backend/.../schema/CardProjector.java`；测试：`CardProjectorTest`。

> 投影不是授权层：真正的写操作仍由工具网关与确认令牌拦截，投影只保证客户端拿不到不该出现的按钮。

---

## 三、四类卡片

| 类型 | 什么时候出现 | 用户能做什么 | **不能**做什么 |
|---|---|---|---|
| 澄清 `clarification` | 缺时间/地点/报酬/风险确认 | 填表、回答、取消 | 直接建单 |
| 比较 `comparison` | 信息齐了、还没选方案 | 选方案、改字段、取消 | 暗示「已成立」 |
| 确认 `confirmation` | 方案已锁、待授权 | 对**特定版本**确认一次 | 授权别的动作/别的版本 |
| 进度 `progress` | 已建单或已取消 | 看真实结果、打开任务 | 伪造完成 |

四类卡片都由 `CardFactory` 确定性生成；模型只提供槽位，不直接产卡片结构。

---

## 四、≥2 类任务视图

同一份任务数据在不同场景下的呈现不同，不是四套重复页面：

| 视图 | 适用场景 | 和别的视图差在哪 | 代码 |
|---|---|---|---|
| 对话视图 | 一句话开始、逐步补全 | 一次只出一张卡，四步 stepper；历史只留状态行 | `pages/Assistant.ets` |
| 任务列表 | 手机竖屏浏览 | 卡片列表 + 状态/报酬/截止时间；点击进详情 | `pages/TaskList.ets`、`components/TaskListPanel.ets` |
| 任务详情 | 看单条任务 | 标题、完成标准、地点、报酬、参与方 | `pages/TaskDetail.ets`、`components/TaskDetailPanel.ets` |
| 平板 master-detail | ≥840vp 宽屏 | 左列表右详情，同一套 Panel 组件，不重复请求 | `pages/Shell.ets`（`viewportWidth >= 840`） |

---

## 五、校验器覆盖的失败用例

| # | 输入 | 期望 | 测试 |
|---|---|---|---|
| 1 | 非白名单组件 | 整张卡拒绝 | `SchemaValidatorTest.非白名单组件整张卡被拒` |
| 2 | 绑定不存在的字段 | 拒绝 | `SchemaValidatorTest.绑定不存在的字段被拒` |
| 3 | 高风险动作缺 `requiresConfirmation` | 拒绝 | `SchemaValidatorTest.高风险动作没有要求确认被拒` |
| 4 | `schemaVersion` 不认识 | 客户端拒绝渲染/保留上一张 | `cardGuard.ts`、`contract.test.ts` |
| 5 | 确认卡没有令牌 | 拒绝 | `SchemaValidatorTest.确认动作没有令牌被拒` |
| 6 | `taskVersion` 落后 / 改过字段 | 旧卡 409 `K13` | `AgentFlowTest.改过内容之后旧确认卡失效`、`PolicyEngineTest.K13_…` |
| 7 | UI 展示值与令牌摘要不一致 | 拒绝 | `SchemaValidatorTest.卡片展示值与令牌摘要不一致被拒` |
| 8 | 只读身份拿到可写动作 | 投影时移除，再校验通过 | `CardProjectorTest`、`AgentFlowTest.只读身份拿到的卡片没有确认动作` |

体积上限当前没做（单卡都是小数据），这是已知边界，不写成已实现。

---

## 六、降级三级

| 级别 | 触发条件 | 用户看到什么 | 谁决定 | 现场怎么演 |
|---|---|---|---|---|
| L0 正常 | 模型可用且 Schema 通过 | 生成式卡片 | `ModelGateway` | 正常跑一条 |
| L1 规则 | 模型超时/输出不合法/无密钥 | 规则卡片，`degraded=true`，注记“模型降级” | `ModelGateway` + `FaultSwitch` | `context.model=unavailable` 或 `ai.fault.mode=model_timeout` |
| L2 固定页面 | 后端探针失败/流不可用 | Shell 顶部“L2 降级”横条，助手禁用，任务页可重试 | `Shell.ets` 探针 | 停后端 → 重新进 App |

**边界**：`schemaVersion` 不认识时客户端是“拒绝这张卡、保留上一张”，不是切到另一套页面；
固定页面能力由任务列表/详情承担。这一点答辩时按实现说，不夸大成“三级都做了独立页面”。

---

## 七、九条最小自动化测试

| # | 课件要求 | 测试文件 / 用例 | 命令 | 状态 |
|---|---|---|---|---|
| 1 | 非白名单组件被拒绝 | `SchemaValidatorTest.非白名单组件整张卡被拒`；`contract.test.ts.恶意卡片会被白名单拦住` | `cd backend; mvn -o -q "-Dtest=SchemaValidatorTest" test`；`cd contract; npm run check` | ✅ |
| 2 | 绑定不存在字段时失败 | `SchemaValidatorTest.绑定不存在的字段被拒` | 同上 | ✅ |
| 3 | 高风险 Action 缺少确认时失败 | `SchemaValidatorTest.高风险动作没有要求确认被拒` | 同上 | ✅ |
| 4 | Task Model 更新后旧授权失效 | `AgentFlowTest.改过内容之后旧确认卡失效`；`PolicyEngineTest.K13_令牌版本落后于当前版本被拒` | `mvn -o -q "-Dtest=AgentFlowTest,PolicyEngineTest" test` | ✅ |
| 5 | 同一幂等键只产生一次业务事实 | `AgentFlowTest.确认后建单_重复确认不再建单`；`smoke-assistant.mjs` 的 `REPLAY` | `mvn -o -q "-Dtest=AgentFlowTest" test` | ✅ |
| 6 | 刷新后恢复 `lastStableVersion` | `contract.test.ts` 的 `冷启动恢复：lastStableVersion 落后不覆盖…`；客户端 `Assistant.ets` 的 `restoreSession` 调 `GET /api/assistant/sessions/{id}` | `cd contract; npm run check` | ✅ |
| 7 | 投影自动移除禁止动作 | `CardProjectorTest`；`AgentFlowTest.只读身份拿到的卡片没有确认动作` | `mvn -o -q "-Dtest=CardProjectorTest,AgentFlowTest" test` | ✅ |
| 8 | UI 展示值与工具参数摘要一致 | `SchemaValidatorTest.卡片展示值与令牌摘要不一致被拒` | `mvn -o -q "-Dtest=SchemaValidatorTest" test` | ✅ |
| 9 | 工具失败时不得写入成功事实 | `FaultSwitchTest.tool_fail返回DENIED且不调用业务端口`；`evals/cases/M1-015-工具失败.json` | `mvn -o -q "-Dtest=FaultSwitchTest" test`；`cd evals; node run.mjs --live …` | ✅ |

**⑥ 的说明**：服务端 `GET /api/assistant/sessions/{id}` 返回稳定快照；客户端用
`SessionSnapshot` + `DraftStore.restore` 做版本守卫，并由 `Assistant.restoreSession` 在冷启动时拉取。
模拟器实拍还没补，不影响测试事实。

**⑦ 的说明**：投影在服务端 `SchemaValidator` 之前做，只读身份不会拿到写动作；客户端 `cardGuard`
仍然保留“坏卡整张拒绝”作为第二道闸，两者不冲突。

---

## 八、任务模型与版本

- 草稿字段 23 个，键与后端 `DraftField` 一一对应；`Field` 只能绑定这些键。
- 每次字段变化 `taskVersion + 1`；确认令牌签名覆盖
  `sessionId | action | taskVersion | paramDigest | nonce | expires`。
- 改过合法字段后旧卡确认 → `409 K13`；同一请求重复确认 → 返回第一次的 `taskId`。
- 幂等键由客户端随确认提交；服务端按 `idempotencyKey` 去重，并在令牌里再绑版本与摘要，双保险。

---

## 九、自查

- [x] 5 种白名单 block、7 种动作、4 类卡片
- [x] ≥2 类任务视图（对话、列表、详情、平板 master-detail）
- [x] 9 条最小测试都有可点的测试文件
- [x] 投影裁剪（`CardProjector`）与整卡拒绝（`cardGuard`）边界写清
- [x] 三级降级的触发条件、界面表现和现场演法写清
- [ ] 模拟器补 ⑥ 冷启动实拍（代码/单测已通）
