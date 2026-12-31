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
const create = { version: 'v0.9.1', createSurface: { surfaceId, catalogId } }
const update = { version: 'v0.9.1', updateComponents: { surfaceId, components: [
  { id: 'root', component: 'Text', text: { path: '/title' } }
] } }
const data = { version: 'v0.9.1', updateDataModel: { surfaceId, path: '', value: { title: '借书' } } }
const operations = [create, update, data]
const snapshot = {
  type: 'ACTIVITY_SNAPSHOT', messageId: surfaceId, activityType: 'a2ui-surface',
  content: { presentation: 'inline', surfaceId, a2ui_operations: operations }
}
const interrupt = { id: 'i', reason: 'tool_approval', message: '确认操作' }
const reply = { interruptId: 'i', status: 'resolved' as const,
  payload: { type: 'reject' } }
const action = { name: 'askTask', sourceComponentId: 'ask', surfaceId, context: { taskId: 7 } }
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
    snapshot, { ...snapshot, content: { presentation: 'inline', surfaceId, a2ui_operations: [create, data] } }, finished(runId, true)
  ]))
  const agent = new HarmonyAgent('t', wire, { tokens })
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
  const agent = new HarmonyAgent('t', wire, { tokens })
  const { calls, timeline } = projection(agent)
  timeline.restore({ timeline: [
    { kind: 'message', itemId: 'm', content: '上文', role: 'user' },
    { kind: 'surface', itemId: 's', surfaceId, operations },
    { kind: 'form_reply', itemId: 'f', payload: { ok: true }, role: 'user' }
  ], pendingInterrupts: [{ interruptId: 'i', reason: 'tool_approval', message: '确认' }] }, agent)
  assert.deepEqual(calls, ['m:上文', 'task7:createSurface,updateComponents,updateDataModel', 'f:是'])
  await assert.rejects(agent.submit({ userAction: action }), { code: 'INTERRUPT_PENDING' })
  await agent.submit({ resume: reply })
  await agent.submit({ text: '新消息' })
  await agent.submit({ userAction: readAction(JSON.stringify({ version: 'v0.9.1', action: { ...action, timestamp: 0 } })) })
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
    { ...snapshot, content: { presentation: 'inline', surfaceId, a2ui_operations: [{ version: 'v0.9.1', deleteSurface: { surfaceId } }] } },
    finished(runId)]))
  const agent = new HarmonyAgent('t', wire, { tokens })
  const { calls, timeline } = projection(agent)
  timeline.restore({ timeline: [{ kind: 'surface', itemId: 's', surfaceId, operations }],
    pendingInterrupts: [{ interruptId: 'q', reason: 'ask_user', message: '地点？' }] }, agent)
  await agent.submit({ resume: { interruptId: 'q', status: 'resolved', payload: '图书馆' } })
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

test('离开窗口只释放本地流，不发送停止指令', async () => {
  const wire = new Wire(() => {})
  const agent = new HarmonyAgent('t', wire, { tokens })
  const task = agent.submit({ text: '开始' })
  await new Promise(resolve => setImmediate(resolve))
  await agent.detachActiveRun()
  await task
  assert.equal(wire.destroyed, 1)
})

test('登录失效的 RUN_ERROR 只刷新凭据，即使是首个事件也不重放操作', async () => {
  for (const prefix of [[], [started('r')]]) {
    let refreshes = 0
    const wire = new Wire((_, sink) => send(sink, [
      ...prefix, { type: 'RUN_ERROR', code: 'AUTHENTICATION_REQUIRED', message: '令牌过期' }
    ]))
    await assert.rejects(lastValueFrom(stream(input, wire, {
      access: tokens.access,
      async refresh() { refreshes++; return tokens.refresh() }
    })), { code: 'AUTHENTICATION_REQUIRED' })
    assert.equal(refreshes, 1)
    assert.equal(wire.inputs.length, 1)
    assert.equal(wire.destroyed, 1)
  }
})

test('未注册组件和非校园目录不会进入 AGenUI', () => {
  const agent = new HarmonyAgent('t', new Wire(() => {}), { tokens })
  const { calls, timeline } = projection(agent)
  timeline.restore({ pendingInterrupts: [], timeline: [
    { kind: 'surface', itemId: 's', surfaceId, operations: [
      { version: 'v0.9.1', createSurface: { surfaceId, catalogId: 'unknown' } }
    ] },
    { kind: 'surface', itemId: 's', surfaceId, operations: [create, {
      version: 'v0.9.1', updateComponents: { surfaceId, components: [{ id: 'root', component: 'Web' }] }
    }] }
  ] }, agent)
  assert.equal(calls.length, 2)
  assert.ok(calls.every(call => call.startsWith('error:')))
})

test('AGenUI 将完整快照的根数据转换为可绑定路径并保留原始消息', () => {
  const agent = new HarmonyAgent('t', new Wire(() => {}), { tokens })
  const chunks: string[] = []
  const timeline = new Timeline({
    text() {}, remove() {}, surface(_id, items) { chunks.push(...items) }, error(message) { assert.fail(message) }
  })
  timeline.restore({ timeline: [{ kind: 'surface', itemId: 's', surfaceId, operations }], pendingInterrupts: [] }, agent)
  const [card] = JSON.parse(chunks[1]).updateComponents.components
  assert.equal(card.text.path, '/title')
  assert.equal(JSON.parse(chunks[2]).updateDataModel.path, '/')
  assert.equal(data.updateDataModel.path, '')
  assert.equal(update.updateComponents.components[0].id, 'root')
})

test('服务端接受审批后先显示用户决定，再按原调用展示业务回执', async () => {
  const wire = new Wire(({ runId }, sink) => send(sink, [
    started(runId), { type: 'TOOL_CALL_RESULT', messageId: 'm', toolCallId: 'c', role: 'tool',
      content: '{"code":"SUCCESS"}' }, finished(runId)
  ]))
  const agent = new HarmonyAgent('t', wire, { tokens })
  const seen: unknown[] = []
  const timeline = new Timeline({
    text() {}, surface() {}, remove() {}, error(message) { assert.fail(message) },
    decision(id, approval, ok) { seen.push([id, approval.toolCallId, ok]) },
    result(name, _content, id, failed, args) { seen.push([id, name, failed, args]) }
  })
  timeline.subscribe(agent)
  const approval = { toolCallId: 'c', actionName: 'confirm_completion', actionTitle: '确认完成凭证',
    summary: { taskId: 31, proofId: 5 }, riskSummary: '结算给接单者' }
  timeline.restore({ pendingInterrupts: [{ ...interrupt, interruptId: 'i', reason: 'tool_approval', approval }],
    timeline: [] }, agent)
  await agent.submit({ resume: { ...reply, payload: { type: 'approve' } } })
  assert.deepEqual(seen, [['reply:' + wire.inputs[0].runId, 'c', true], ['c', 'confirm_completion', false, approval.summary]])
  seen.length = 0
  timeline.restore({ pendingInterrupts: [], timeline: [
    { kind: 'decision', itemId: 'd', decision: 'approve', toolCallId: 'c', approval },
    { kind: 'tool_result', itemId: 'r', toolCallId: 'c', content: '{"outcome":"unknown"}', status: 'error' }
  ] }, agent)
  assert.deepEqual(seen, [['d', 'c', true], ['c', 'confirm_completion', true, approval.summary]])
})

test('服务端开始恢复执行后只回显所答的问题或所拒绝的调用，请求被拒时保留待答状态', async () => {
  let stale = true
  const wire = new Wire(({ runId }, sink) => {
    if (stale) return sink.end(409)
    send(sink, [started(runId), finished(runId)])
  })
  const agent = new HarmonyAgent('t', wire, { tokens })
  const seen: unknown[] = []
  const timeline = new Timeline({
    text() {}, surface() {}, remove() {}, error(message) { assert.fail(message) },
    decision(_id, approval, ok) { seen.push([approval.toolCallId, ok]) },
    question(card, status, answer) { seen.push([card.questionId, status, answer]) },
    message(_id, content, refs, questionId) { seen.push([questionId, content, refs]) }
  })
  timeline.subscribe(agent)
  const approval = { toolCallId: 'c', actionName: 'publish_task', actionTitle: '发布任务', summary: {}, riskSummary: '冻结积分' }
  const question = { questionId: 'where', mode: 'sync' as const, questions: [{ id: 'site', prompt: '地点' }], createdAt: '' }
  const decision = { interruptId: 'i', reason: 'tool_approval' as const, message: '发布任务', approval }
  timeline.restore({ timeline: [], pendingInterrupts: [
    decision, { interruptId: 'q', reason: 'ask_user', message: '地点', question }
  ] }, agent)
  const answer = { interruptId: 'q', status: 'resolved' as const, payload: { site: '北门' } }
  await assert.rejects(agent.submit({ resume: answer }), { status: 409 })
  assert.deepEqual(seen, [['where', 'pending', undefined]])
  stale = false
  await agent.submit({ resume: answer })
  assert.deepEqual(seen.slice(1), [['where', 'answered', '北门'], ['where', '北门', []]])
  timeline.restore({ timeline: [], pendingInterrupts: [decision] }, agent)
  await agent.submit({ resume: reply })
  assert.deepEqual(seen.slice(3), [['c', false]])
})

test('异步问题跨页乱序答复后，原卡片与用户消息通过问题编号相互关联', () => {
  const agent = new HarmonyAgent('t', new Wire(() => {}), { tokens })
  const seen: string[] = []
  const timeline = new Timeline({
    text() {}, surface() {}, remove() {}, error(message) { assert.fail(message) },
    question(card, status, answer) { seen.push([card.questionId, status, answer].join('/')) },
    message(id, _content, _refs, questionId) { seen.push([id, questionId].join('/')) }
  })
  const a = { questionId: 'a', mode: 'async' as const, questions: [{ id: 'place', prompt: '地点' }], createdAt: '' }
  const b = { ...a, questionId: 'b' }
  timeline.restore({ pendingInterrupts: [], timeline: [
    { itemId: '1', kind: 'question', question: a, status: 'pending' },
    { itemId: '2', kind: 'question', question: b, status: 'answered', replyId: '3' },
    { itemId: '3', kind: 'form_reply', role: 'user', questionId: 'b', payload: { place: '东门' } },
    { itemId: '4', kind: 'message', role: 'user', questionId: 'a', content: '北门' }
  ] }, agent)
  assert.deepEqual(seen, ['a/answered/北门', 'b/answered/东门', '3/b', '4/a'])
})

test('表单回显沿用原控件的标题与选项名称，用户动作保留布尔值、数组和实际选择', async () => {
  const wire = new Wire(({ runId }, sink) => send(sink, [started(runId), finished(runId)]))
  const agent = new HarmonyAgent('t', wire, { tokens })
  const seen: unknown[] = []
  const timeline = new Timeline({
    text() {}, surface() {}, remove() {}, error(message) { assert.fail(message) },
    message(_id, content) { seen.push(content) }
  })
  timeline.subscribe(agent)
  const context = { sites: ['xl', 'gl'], proof: true }
  const payload = { surfaceId, name: 'submit', sourceComponentId: 'commit', context }
  const operations = [create, { version: 'v0.9.1', updateComponents: { surfaceId, components: [
    { id: 'main', component: 'ChoicePicker', label: '可接受的校区', options: [
      { label: '仙林', value: 'xl' }, { label: '鼓楼', value: 'gl' }
    ], value: { path: '/campuses' } },
    { id: 'requirement', component: 'CheckBox', label: '建议附图', value: { path: '/requiresProof' } },
    { id: 'commit', component: 'Button', child: 'label', action: { event: { name: 'submit',
      context: { sites: { path: '/campuses' }, proof: { path: '/requiresProof' } } } } },
    { id: 'label', component: 'Text', text: '提交要求' }
  ] } }, data]
  timeline.restore({ pendingInterrupts: [], timeline: [
    { kind: 'surface', itemId: 's', surfaceId, operations },
    { kind: 'form_reply', itemId: 'f', role: 'user', payload }
  ] }, agent)
  await agent.submit({ userAction: payload })
  timeline.accepted('extra', { messages: [], forwardedProps: { userAction: payload } })
  const summary = '可接受的校区 · 仙林、鼓楼\n建议附图 · 是'
  assert.deepEqual(seen, [summary, summary, summary])
  assert.deepEqual(wire.inputs[0].forwardedProps, { userAction: payload })
  seen.length = 0
  const latest = { version: 'v0.9.1', updateDataModel: { surfaceId, path: '',
    value: { campuses: ['gl'], requiresProof: false } } }
  timeline.restore({ pendingInterrupts: [], timeline: [{ kind: 'form_reply', itemId: 'f', role: 'user', payload }],
    canvases: [{ surfaceId, revision: 2, open: true, operations: [create, operations[1], latest] }] }, agent)
  await agent.submit({ userAction: payload })
  assert.deepEqual(seen, [summary, summary])
})
