import { uuid } from './uuid'
import test from 'node:test'
import assert from 'node:assert/strict'
import { EventType, PROTOCOL_VERSION, type RunAgentInput } from '@ag-ui/core'
import { EventSchema, RunAgentInputSchema } from '@ag-ui/core/schemas'
import { HarmonyAgent, type Trigger } from '../../entry/src/main/ets/agent/HarmonyAgent'
import { Timeline, catalogId, readAction } from '../../entry/src/main/ets/agent/projection'
import { stream } from '../../entry/src/main/ets/agent/stream'
import { lastValueFrom } from 'rxjs'
import { Wire, send, tokens } from './wire'

const surfaceId = 'task7'
const create = { version: 'v0.9', createSurface: { surfaceId, catalogId } }
const update = { version: 'v0.9', updateComponents: { surfaceId, components: [
  { id: 'root', component: 'TaskCard', title: { path: '/title' }, taskId: uuid(7) }
] } }
const data = { version: 'v0.9', updateDataModel: { surfaceId, path: '', value: { title: '借书' } } }
const operations = [create, update, data]
const snapshot = {
  type: 'ACTIVITY_SNAPSHOT', messageId: surfaceId, activityType: 'a2ui-surface',
  content: { a2ui_operations: operations }
}
const interrupt = { id: 'i', reason: 'tool_approval', message: '确认操作' }
const reply = { interruptId: 'i', status: 'resolved' as const,
  payload: { approvalId: 'a', decisions: [{ type: 'reject' }] } }
const action = { name: 'askTask', sourceComponentId: 'ask', surfaceId, context: { taskId: uuid(7) } }
const input: RunAgentInput = { threadId: 't', runId: 'r', messages: [], tools: [], context: [], resume: [reply] }
const started = (runId: string) => ({ type: 'RUN_STARTED', threadId: 't', runId })
const finished = (runId: string, pause = false) => ({
  type: 'RUN_FINISHED', threadId: 't', runId,
  outcome: pause ? { type: 'interrupt', interrupts: [interrupt] } : { type: 'success' }
})

function projection(agent: HarmonyAgent) {
  const calls: string[] = []
  const timeline = new Timeline({
    text(id, role, text) { calls.push(id + ':' + text) },
    surface(id, chunks) { calls.push(id + ':' + chunks.map(chunk => Object.keys(JSON.parse(chunk))[1]).join(',')) },
    remove(id) { calls.push('delete:' + id) },
    error(message) { calls.push('error:' + message) }
  })
  timeline.subscribe(agent)
  return { calls, timeline }
}

test('官方 1.0 Schema 保留 resume、两种 outcome 和 ACTIVITY_SNAPSHOT', () => {
  assert.equal(PROTOCOL_VERSION, '1.0')
  assert.equal(EventType.ACTIVITY_SNAPSHOT, 'ACTIVITY_SNAPSHOT')
  assert.deepEqual(RunAgentInputSchema.parse(input).resume, [reply])
  for (const event of [snapshot, finished('r'), finished('r', true)]) {
    assert.deepEqual(EventSchema.parse(event), event)
  }
})

test('逐字节 UTF-8 与 CRLF 分帧，SDK 拼接消息、应用补丁并仅投影目标行', async () => {
  const wire = new Wire(({ runId }, sink) => send(sink, [
    started(runId),
    { type: 'STATE_SNAPSHOT', snapshot: { count: 0 } },
    { type: 'STATE_DELTA', delta: [{ op: 'replace', path: '/count', value: 1 }] },
    { type: 'TEXT_MESSAGE_START', role: 'assistant', messageId: 'm' },
    { type: 'TEXT_MESSAGE_CONTENT', messageId: 'm', delta: '校' },
    { type: 'TEXT_MESSAGE_CONTENT', messageId: 'm', delta: '园📚' },
    { type: 'TEXT_MESSAGE_END', messageId: 'm' },
    snapshot, { ...snapshot, content: { a2ui_operations: [create, data] } }, finished(runId, true)
  ]))
  const agent = new HarmonyAgent('t', wire, { tokens, async cancel() {} })
  const { calls } = projection(agent)
  await agent.submit({ text: '查询' })
  assert.deepEqual(calls, ['id2:查询', 'm:校', 'm:校园📚',
    'task7:createSurface,updateComponents,updateDataModel', 'task7:updateDataModel'])
  assert.equal(agent.messages.find(m => m.id === 'm')?.content, '校园📚')
  assert.deepEqual(agent.state, { count: 1 })
  assert.equal(agent.pendingInterrupts[0].id, 'i')
  assert.equal(wire.destroyed, 1)
  assert.equal(wire.inputs[0].protocolVersion, '1.0')
  assert.equal(wire.inputs[0].messages.length, 1)
  await assert.rejects(agent.submit({ text: '继续' }), { code: 'INTERRUPT_PENDING', status: 409 })
})

test('冷启动按 timeline 混排，挂起审批只能恢复，动作剔除 timestamp，旧消息不重发', async () => {
  const wire = new Wire(({ runId }, sink) => send(sink, [started(runId), finished(runId)]))
  const agent = new HarmonyAgent('t', wire, { tokens, async cancel() {} })
  const { calls, timeline } = projection(agent)
  timeline.restore({ timeline: [
    { kind: 'message', itemId: 'm', content: '上文', role: 'user' },
    { kind: 'surface', surfaceId, operations },
    { kind: 'form_reply', itemId: 'f', payload: { ok: true }, role: 'user' }
  ], pendingInterrupt: { interruptId: 'i', reason: 'tool_approval', approvalId: 'a', message: '确认', surfaceId } }, agent)
  assert.deepEqual(calls, ['m:上文', 'task7:createSurface,updateComponents,updateDataModel', 'f:是'])
  await assert.rejects(agent.submit({ userAction: action }), { code: 'INTERRUPT_PENDING' })
  await agent.submit({ resume: reply })
  await agent.submit({ text: '新消息' })
  await agent.submit({ userAction: readAction(JSON.stringify({ version: 'v0.9', action: { ...action, timestamp: 0 } })) })
  assert.deepEqual(wire.inputs[0].resume, [reply])
  assert.deepEqual(wire.inputs[0].messages, [])
  assert.equal(wire.inputs[1].messages.length, 1)
  assert.deepEqual(wire.inputs[2].forwardedProps, { userAction: action })
  assert.deepEqual(wire.inputs[2].messages, [])
  await assert.rejects(agent.submit({ text: '多选', userAction: action } as Trigger))
  await assert.rejects(agent.submit({} as Trigger))
  assert.equal(wire.inputs.length, 3)
})

test('ask_user 文本答复转为单条 resume，Surface 删除时投影退场', async () => {
  const wire = new Wire(({ runId }, sink) => send(sink, [started(runId),
    { ...snapshot, content: { a2ui_operations: [{ version: 'v0.9', deleteSurface: { surfaceId } }] } },
    finished(runId)]))
  const agent = new HarmonyAgent('t', wire, { tokens, async cancel() {} })
  const { calls, timeline } = projection(agent)
  timeline.restore({ timeline: [{ kind: 'surface', surfaceId, operations }],
    pendingInterrupt: { interruptId: 'q', reason: 'ask_user', surfaceId, message: '地点？' } }, agent)
  await agent.submit({ text: '图书馆' })
  assert.deepEqual(wire.inputs[0].resume, [{ interruptId: 'q', status: 'resolved', payload: '图书馆' }])
  assert.equal(calls.at(-1), 'delete:task7')
})

test('HTTP 409、RUN_ERROR、截断与非法 JSON 均通过 Observable 报错', async () => {
  for (const [status, text, expected] of [
    [409, '{"code":"INTERRUPT_PENDING","message":"确认"}', /确认/],
    [200, 'data: {"type":"RUN_ERROR","message":"会话失败"}\n\n', /会话失败/],
    [200, 'data: {"type":"RUN_STARTED"}\n\n', /RUN_FINISHED/],
    [200, 'data: {bad}\n\n', /JSON/]
  ] as const) {
    const wire = new Wire((_, sink) => {
      sink.data(new TextEncoder().encode(text).buffer)
      sink.end(status)
    })
    await assert.rejects(lastValueFrom(stream(input, wire, tokens)), expected)
    assert.equal(wire.destroyed, 1)
  }
})

test('停止生成同时销毁本地请求和取消服务端 Run', async () => {
  const wire = new Wire(() => {})
  const cancelled: string[] = []
  const agent = new HarmonyAgent('t', wire, { tokens, async cancel(t, r) { cancelled.push(t, r) } })
  const task = agent.submit({ text: '开始' })
  await new Promise(resolve => setImmediate(resolve))
  await agent.abortRun()
  await task
  assert.equal(wire.destroyed, 1)
  assert.deepEqual(cancelled, ['t', wire.inputs[0].runId])
})

test('RUN_ERROR 在已开始的 Run 上只刷新凭据，避免重放已下发的操作', async () => {
  let refreshes = 0
  const wire = new Wire((_, sink) => send(sink, [
    started('r'), { type: 'RUN_ERROR', code: 'AUTHENTICATION_REQUIRED', message: '令牌过期' }
  ]))
  await assert.rejects(lastValueFrom(stream(input, wire, {
    access: tokens.access,
    async refresh() { refreshes++; return tokens.refresh() }
  })), { code: 'AUTHENTICATION_REQUIRED' })
  assert.equal(refreshes, 1)
  assert.equal(wire.inputs.length, 1)
  assert.equal(wire.destroyed, 1)
})

test('未注册组件和非校园目录不会进入 AGenUI', () => {
  const agent = new HarmonyAgent('t', new Wire(() => {}), { tokens, async cancel() {} })
  const { calls, timeline } = projection(agent)
  timeline.restore({ pendingInterrupt: null, timeline: [
    { kind: 'surface', surfaceId, operations: [
      { version: 'v0.9', createSurface: { surfaceId, catalogId: 'unknown' } }
    ] },
    { kind: 'surface', surfaceId, operations: [create, {
      version: 'v0.9', updateComponents: { surfaceId, components: [{ id: 'root', component: 'Web' }] }
    }] }
  ] }, agent)
  assert.equal(calls.length, 2)
  assert.ok(calls.every(call => call.startsWith('error:')))
})

test('AGenUI 将完整快照的根数据转换为可绑定路径并保留原始消息', () => {
  const agent = new HarmonyAgent('t', new Wire(() => {}), { tokens, async cancel() {} })
  const chunks: string[] = []
  const timeline = new Timeline({
    text() {}, remove() {}, surface(_id, items) { chunks.push(...items) }, error(message) { assert.fail(message) }
  })
  timeline.restore({ timeline: [{ kind: 'surface', surfaceId, operations }], pendingInterrupt: null }, agent)
  const [card] = JSON.parse(chunks[1]).updateComponents.components
  assert.equal(card.taskId, uuid(7))
  assert.equal(JSON.parse(chunks[2]).updateDataModel.path, '/')
  assert.equal(data.updateDataModel.path, '')
  assert.equal(update.updateComponents.components[0].id, 'root')
})
