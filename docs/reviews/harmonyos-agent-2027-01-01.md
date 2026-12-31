# 鸿蒙助手接口适配评审

2027-01-01 按提交 `d611adb7` 静态核对鸿蒙客户端、[助手接口指南](../agent/api-guide.md)与服务端实现。未执行设备联调。[此前的模拟器验证](harmonyos-2026-12-26.md)针对当时的服务端和客户端。

## 直接影响对话和界面展示的差异

- [流式传输](../../app/entry/src/main/ets/agent/Network.ets)缺少[执行接口](../../agent-service/src/campusbridge_agent/api/runs.py)要求的 `X-Window-Id`。启动请求会在建立事件流前被拒绝。每个窗口需在执行、查询详情、追加和停止时沿用同一标识。
- [界面事件处理](../../app/entry/src/main/ets/agent/projection.ts)只接受 `v0.9`，会拒绝[服务端下发](../../agent-service/src/campusbridge_agent/ui/operations.py)的 `v0.9.1` 操作。两端使用相同的目录地址，但[客户端注册的业务卡片](../../app/entry/src/main/ets/agent/cards.ts)未列入[服务端组件目录](../../agent-service/src/campusbridge_agent/ui/catalog.py)。需按目录验证基础控件组合、绑定和动作回传。

## 其余接口差异

| 场景 | 客户端现状 | 联调时核对 |
| --- | --- | --- |
| 业务引用与图片 | [创建会话](../../app/entry/src/main/ets/agent/assistantApi.ts)附带业务编号，[消息入口](../../app/entry/src/main/ets/agent/HarmonyAgent.ts)只支持文字、组件动作和中断答复 | 新消息与追加输入携带图文内容块及 `forwardedProps.references`，历史按原顺序恢复 |
| 执行控制 | 按运行编号调用取消接口，缺少追加和继续入口 | 按会话调用 Steer、Stop，继续时生成新运行编号，跨窗口按执行状态和发起身份限制操作 |
| 提问与审批 | [会话交互](../../app/entry/src/main/ets/agent/conversation.ts)只处理首个中断，历史读取单个 `pendingInterrupt` | 按编号分别处理 `pendingInterrupts`，恢复异步问题、用户决定和工具结果 |
| Canvas | 界面事件统一按 Surface 处理，缺少独立保存和版本同步 | 区分内嵌快照和 Canvas，检查编辑后发送、收起与关闭、增量更新和冲突恢复 |
| 记忆管理 | [助手接口](../../app/entry/src/main/ets/agent/assistantApi.ts)仍请求记忆列表、画像更新和单条删除 | 通过 `/settings` 读写账号开关，`DELETE /memories` 清空记忆，单条记忆通过对话管理 |

完整验证场景见[鸿蒙客户端验证清单](../agent/harmonyos/architecture.md#91-客户端兼容性与设备验证)。
