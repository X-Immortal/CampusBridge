# CampusBridge 2.0 Web 助手接入架构

**版本：** 1.0 · **更新日期：** 2027-01-01

[Web 助手产品设计](product-design.md)定义页面与交互。[助手接口指南](../api-guide.md)定义请求、事件和恢复契约。Web 用户端与鸿蒙端共用同一个 Agent Service 和同一份 [A2UI 组件目录](../../../agent-service/src/campusbridge_agent/ui/campus_catalog.json)。

## 1. 技术选型与职责

| 依赖 | 职责 | 接入边界 |
| --- | --- | --- |
| [`@ag-ui/core`](https://www.npmjs.com/package/@ag-ui/core) | AG-UI 1.0 消息与事件类型 | 与客户端 SDK 使用匹配的版本 |
| [`@ag-ui/client`](https://docs.ag-ui.com/sdk/js/client/http-agent) | `HttpAgent` 发起 POST 流请求、解析 SSE、拼接消息并通知订阅者 | 应用构造本次新增输入，管理执行控制与历史恢复 |
| [`@a2ui/web_core`](https://a2ui.org/concepts/sdks/) | 处理 A2UI v0.9.1 操作，维护 Surface、组件树与绑定数据 | 按共享目录标识注册支持的基础控件 |
| [`@a2ui/lit`](https://www.npmjs.com/package/@a2ui/lit) | 以 Web Components 渲染 Surface | Vue 管理容器与生命周期，将 Surface 模型通过 DOM property 传入 |
| [Tiptap](https://tiptap.dev/docs/editor/getting-started/install/vue3) | 编辑消息正文 | 用行内节点表示业务引用，使用 Suggestion 在光标处搜索 |
| [`markstream-vue`](https://www.npmjs.com/package/markstream-vue) | 渲染助手流式 Markdown 和历史正文 | 使用聊天模式，消息完成后切换到最终渲染状态 |

Vue 3 和 Element Plus 承载会话、提问、确认面板与编辑区外壳。Vue Router 负责业务导航。Pinia 按账号、会话管理执行状态、时间线与订阅，组件卸载时保留仍在执行的会话。退出或切换账号时解除旧订阅并清理私有状态。

## 2. 请求与执行控制

普通请求沿用 [Axios 请求处理](../../../frontend/src/api/http.ts)和[登录会话管理](../../../frontend/src/stores/session.ts)。业务接口使用 `/api/v1`，助手 REST 和事件流使用 `/api/agent/v1`。本地开发时，在 [Vite 配置](../../../frontend/vite.config.ts)的通用 `/api` 代理前添加 `/api/agent/` 规则，指向[助手服务](../service/development.md)（默认 `http://127.0.0.1:8000`）。部署时由同源网关分流。

每次请求从当前会话取得内存中的 Bearer 令牌。REST 和事件流共用续期机制。运行中收到 `AUTHENTICATION_REQUIRED` 时，本轮已结束，续期后重新读取会话详情。流中断后保留已有回显，用户点击“重新加载”时用会话详情替换本地时间线。

每个标签页创建独立的随机 UUID，路由切换时沿用。按[窗口标识约定](../api-guide.md#1-登录与会话)发送 `X-Window-Id`。重新载入后以详情中的 `executionState` 和 `isInitiator` 判断可用操作。会话仍在执行且没有事件流时，提供手动重新加载入口。

| 用户操作 | 客户端处理 |
| --- | --- |
| 新消息 | 只发送本次用户图文消息，在文字中按原位置写入[业务引用](../api-guide.md#21-业务对象引用)。SDK 保存的历史留在客户端 |
| 等待时直接发消息 | 使用普通图文请求。收到 `RUN_STARTED` 后将待答问题标为已跳过，在新消息前逐项显示待确认操作的拒绝记录 |
| 表单提交 | 按[内嵌界面](../api-guide.md#51-内嵌界面)约定构造 `forwardedProps.userAction` |
| 执行中追加 | 发起窗口调用 Steer，沿原流接收事件。沿用本地回显，送达情况未知时提示用户核对 |
| 停止或继续 | 停止调用会话 Stop 接口。返回 `cancelled: false` 时保持原流，按终止事件或会话详情更新按钮。会话详情的 `canContinue` 决定空闲时能否继续。继续使用新 `runId` 和 `forwardedProps.continue` 发起流请求 |
| 同步答复或工具审批 | 使用新 `runId`，按 `interruptId` 逐项提交 `resume`，省略 `forwardedProps` |

## 3. 消息渲染与编辑同步

用户消息先以临时编号展示。服务端独立分配消息编号，重新加载时采用历史记录中的编号。收到 `RUN_FINISHED` 后直接使用事件流中的内容和结束状态，正常完成时清除继续入口，等待答复时展示 `outcome.interrupts`。停止或执行失败后读取详情确认 `canContinue` 和已保存的结果。

会话按 `turnStartedAt` 归组。当前会话在本地按秒更新计时。收到正常结束事件时，以 `metadata.finalAnswerId` 定位最终回答并记录 `metadata.durationMs`。实时和历史消息按同一规则折叠，保留各项在时间线中的原始位置。

草稿按会话保存带行内引用的文字和图片。编辑器在文字与引用节点之间保留选区，加号菜单和 @ 搜索共用引用插入逻辑。用户气泡仅解释业务引用，其他文字按原样展示。

进入助手页面时加载 Markdown 渲染器。Markstream 使用 [KaTeX](https://katex.org/) 排版助手正文中的行内公式和独立公式，代码中的公式保留原文。按 `messageId` 将文本增量追加到对应消息，向 Markdown 组件传入累计正文。最新回复使用 Markstream 的平滑显示功能，长文本加速显示。历史消息、停止后的已有内容以及系统开启“减少动态效果”时的回复直接显示。流式与历史内容使用相同的[HTML 转义策略](https://markstream.simonhe.me/guide/security)，设置 `html-policy="escape"`。助手正文的链接节点将 [`cb:` 业务引用](../api-guide.md#21-业务对象引用)交给已有的引用组件，普通链接沿用 Markstream 渲染。链接节点、图片节点和工具回执共用[图片 URI](../api-guide.md#24-业务图片读取回执)解析规则。完整、有效的引用通过业务图片组件访问 1.0 接口，内嵌图片在渲染时加载，链接在点击后加载。工具回执的执行状态读取 `TOOL_CALL_RESULT.metadata.status`。提问、审批及工具回执使用独立的 Vue 组件，按问题编号或工具调用编号关联历史。

从 `ACTIVITY_SNAPSHOT` 读取 `a2ui-surface` 界面事件。`presentation: inline` 的完整快照按 `surfaceId` 在当前会话中索引。历史页的 `referencedSurfaces` 写入同一索引。内嵌界面按 `surfaceId` 复用，提交后恢复只读快照。Canvas 冲突预览按 `surfaceId` 和 `revision` 更新。Markstream 解析到独立的[界面引用](../api-guide.md#51-内嵌界面)段落时，将对应快照交给 A2UI SDK 渲染。Vue 持有模型引用，绑定值由 Web Core 维护。

会话详情的 `canvases` 填充画布目录，`activeCanvas` 恢复唯一的当前编辑器。切换时用目标画布的完整快照替换原编辑器，关闭或离开会话时释放实例。侧栏收起后保留编辑器，历史翻页只补充消息和内嵌界面。

按[编辑上下文约定](../api-guide.md#53-随输入携带编辑上下文)读取当前画布，随消息、组件动作、Steer 和继续提交完整数据与修订号。助手打开画布时展开面板并选中目标，同版本复用现有组件。收到增量时核对 `baseRevision`，同步标题、摘要和内容，不匹配时读取最新快照。已关闭画布的更新只刷新目录。

画布空闲时防抖保存。发送、继续、切换、关闭和站内导航共用当前编辑器的保存入口，等待正在进行的保存并提交期间新增的修改。Vue Router 守卫在保存失败时阻止导航。仅在有待保存的修改或保存请求尚未完成时注册 `beforeunload`。其他窗口改变当前画布时，若本地仍有待保存内容，先保留当前编辑器，保存成功或解决冲突后重新读取会话状态。

## 4. 集成验证

- 使用服务端实际生成的快照和增量，检查共享目录的全部控件、双向绑定、动作参数与当前 Web 主题下的显示效果。
- 手动修改地点后收起 Canvas，直接发送“报酬再加五块”。核对请求中的地点与修订号、助手修改后的金额和重新打开的内容。
- 用 Playwright 在两个标签页验证执行控制、断流恢复、部分答复和审批后的控制权转移。核对刷新后已受理的消息只出现一次。
- 分片输入中文、表格、链接和未闭合代码块，核对流式结束、用户停止和历史回看时的排版与滚动位置。
