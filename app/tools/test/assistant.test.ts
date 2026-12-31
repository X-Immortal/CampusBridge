import * as sample from './fixtures'
import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { parse } from 'yaml'
import type { AxiosInstance, AxiosRequestConfig } from '@ohos/axios'
import { compose, type Reference } from '../../entry/src/main/ets/agent/messages'
import { draftSource, sources, taskSource } from '../../entry/src/main/ets/agent/context'
import { Conversation } from '../../entry/src/main/ets/agent/conversation'
import { formAnswer, latestHistory, olderHistory, withToolCalls } from '../../entry/src/main/ets/agent/history'
import { Wire, send, tokens } from './wire'
import { AssistantApi, type ThreadDetail } from '../../entry/src/main/ets/agent/assistantApi'

interface Operation {
  operationId: string
  parameters?: { name: string, in: string, required: boolean }[]
}

interface Schema {
  properties: Record<string, { const?: string }>
  discriminator?: { mapping: Record<string, string> }
}

const spec: { paths: Record<string, Record<string, Operation>>, components: { schemas: Record<string, Schema> } } =
  parse(readFileSync(new URL('../../../docs/agent/openapi.yaml', import.meta.url), 'utf8'))

function client(body: unknown = { code: 'SUCCESS', data: null }) {
  const requests: AxiosRequestConfig[] = []
  const api = new AssistantApi({
    async request(request: AxiosRequestConfig) {
      requests.push(JSON.parse(JSON.stringify(request)))
      return { data: body }
    }
  } as AxiosInstance)
  return { requests, api }
}

test('原生页创建会话只发送标题，历史游标原样传给分页接口', async () => {
  const { api, requests } = client()
  const task = { taskId: 9, title: '  归还图书  ', termsVersion: 2, proofId: 4,
    routeHint: '仅履约双方可见', imageUrls: ['private.jpg'] }
  await api.create(task)
  await api.create({ draftId: 3, draftVersion: 7 })
  await api.create()
  await api.threads(3)
  const cursor = '2026-12-23T00:01:23+00:00|message:1'
  await api.thread('th/3', 'w', cursor)
  await api.threads(1, 40)
  assert.deepEqual(requests[0], { method: 'POST', url: '/api/agent/v1/threads',
    data: { title: '归还图书' } })
  assert.deepEqual(requests[1].data, {})
  assert.deepEqual(requests[2].data, {})
  assert.deepEqual(requests[3].params, { page: 3, size: 20 })
  assert.deepEqual(requests[4], { method: 'GET', url: '/api/agent/v1/threads/th%2F3',
    headers: { 'X-Window-Id': 'w' }, params: { before: cursor, limit: 30 } })
  assert.deepEqual(requests[5].params, { page: 1, size: 40 })
})

test('按会话停止执行或等待，删除会话与清空记忆使用各自的资源路径', async () => {
  const { api, requests } = client()
  await api.stop('a/b', 'w')
  await api.archive('a/b')
  await api.settings()
  await api.updateSettings({ memoryEnabled: false })
  await api.clearMemories()
  assert.deepEqual(requests.map(r => [r.method, r.url]), [
    ['POST', '/api/agent/v1/threads/a%2Fb/stop'],
    ['DELETE', '/api/agent/v1/threads/a%2Fb'],
    ['GET', '/api/agent/v1/settings'],
    ['PATCH', '/api/agent/v1/settings'],
    ['DELETE', '/api/agent/v1/memories']
  ])
  assert.equal(requests[4].data, undefined)
  assert.deepEqual(requests[3].data, { memoryEnabled: false })
})

test('仅启用业务服务时不把站点首页或错误响应当作空会话', async () => {
  for (const body of ['<!doctype html>', {}, { code: 'ERROR', data: {} }]) {
    await assert.rejects(client(body).api.threads(), /校园助手暂时不可用/)
  }
})

function thread(...ids: string[]): ThreadDetail {
  return {
    threadId: 't', title: null, status: 'ACTIVE', lastMessagePreview: null,
    updatedAt: '', createdAt: '', hasMore: true, nextBefore: ids[0], executionState: 'idle',
    isInitiator: false, canvases: [], pendingInterrupts: [],
    timeline: ids.map(id => ({ kind: 'message', itemId: id, role: 'user', content: id }))
  }
}

test('分页拆开图片回执与工具调用时补齐调用，保留旧页游标和当前执行状态', async () => {
  const latest = thread('receipt', 'response')
  latest.executionState = 'waiting'
  latest.timeline[0] = { kind: 'tool_result', itemId: 'receipt', toolCallId: 'photo', status: 'success', content: '{}' }
  const older = thread('previous', 'read')
  older.timeline[1] = { kind: 'tool_call', itemId: 'read', toolCallId: 'photo', name: 'read_post_image',
    arguments: { postId: 1, fileId: 2 } }
  const linked = await withToolCalls(latest, async before => {
    assert.equal(before, 'receipt')
    return older
  })
  assert.deepEqual(linked.timeline.map(item => item.itemId), ['read', 'receipt', 'response'])
  assert.equal(linked.executionState, 'waiting')
  assert.equal(linked.nextBefore, 'read')
  assert.equal(await withToolCalls(linked, async () => assert.fail('不应重复读取')), linked)
  assert.deepEqual(olderHistory(linked, thread('previous')).timeline, [...older.timeline, ...latest.timeline])
})

test('刷新最新页保留向前翻阅的位置，移除已答复的问题，旧页不能恢复过期审批', () => {
  const current = thread('2', '3')
  current.pendingInterrupts = [{ reason: 'ask_user', interruptId: 'q', message: '地点？' }]
  const older = olderHistory(current, { ...thread('1', '2'), hasMore: false, nextBefore: null })
  assert.equal(older.pendingInterrupts[0].interruptId, 'q')
  const newer = latestHistory(older, thread('3', '4'))
  assert.deepEqual(newer.timeline, thread('1', '2', '3', '4').timeline)
  assert.equal(newer.nextBefore, null)
  assert.deepEqual(newer.pendingInterrupts, [])
  assert.deepEqual(latestHistory(newer, thread('5', '6')), thread('5', '6'))
  assert.throws(() => olderHistory(newer, { ...older, threadId: 'another' }))
  assert.equal(formAnswer({ requiresProof: false, deliveryDeadline: '2026-12-27T20:30:00', description: '' }),
    '建议交付时附图 · 否\n交付期限 · 2026-12-27 20:30')
  assert.equal(formAnswer({ campus: '仙林', deliveryLocation: '图书馆' }), '校区 · 仙林\n送达地点 · 图书馆')
})

test('从业务页咨询只带当前版本和本轮凭证编号，切换对象后撤掉原引用', () => {
  const task = { ...sample.taskDetail, id: 91, termsVersion: 5, title: '帮取图书', routeHint: '门牌', myRole: 'REQUESTER' as const,
    submissions: [{ proof: { ...sample.completionProof, id: 704, description: '说明' }, attachments: [{ ...sample.file, id: 1 }] }, { proof: { ...sample.completionProof, id: 703 }, attachments: [] }] }
  const source = taskSource({ ...task, status: 'PENDING_CONFIRMATION' }, new Set([1]))
  assert.deepEqual(source, { title: task.title, taskId: 91, termsVersion: 5, proofId: 704 })
  assert.equal(taskSource({ ...task, status: 'IN_PROGRESS' }, new Set([1])).proofId, undefined)
  assert.equal(taskSource({ ...task, status: 'PENDING_CONFIRMATION', myRole: null }, new Set([1])).proofId, undefined)
  const saved = draftSource({ ...sample.taskDraft, title: '', id: 4, draftVersion: 2, routeHint: '门牌' })
  assert.deepEqual(saved, { title: '未命名草稿', draftId: 4, draftVersion: 2 })
  assert.deepEqual(sources(source).map(item => item.reference), [
    { type: 'task', taskId: 91, termsVersion: 5 }, { type: 'proof', taskId: 91, proofId: 704 }
  ])
  assert.deepEqual(sources(saved)[0].reference, { type: 'draft', draftId: 4, draftVersion: 2 })
})

function dialogue() {
  const wire = new Wire(({ threadId, runId }, sink) => send(sink, [
    { type: 'RUN_STARTED', threadId, runId }, { type: 'RUN_FINISHED', threadId, runId, outcome: { type: 'success' } }
  ]))
  const chat = new Conversation('t', wire, { tokens },
    { text() {}, surface() {}, remove() {}, error(message) { assert.fail(message) } })
  return { wire, chat }
}

test('助手实际请求与 2.0 OpenAPI 中的资源路径、方法和窗口参数一致', async () => {
  const { api, requests } = client()
  const { chat, wire } = dialogue()
  await api.create()
  await api.threads()
  await api.thread('t', 'win')
  await api.canvas('t', 'draft')
  await api.saveCanvas('t', 'draft', { revision: 1, open: false })
  await api.steer('t', 'win', compose({ text: '补充要求' }, () => 'm'))
  await api.stop('t', 'win')
  await api.archive('t')
  await api.settings()
  await api.updateSettings({ confirmImportantActions: true })
  await api.clearMemories()
  await chat.submit({ text: '问候' })
  await chat.dispose()
  const routes = new Map(Object.entries(spec.paths).flatMap(([path, methods]) =>
    Object.entries(methods).map(([method, operation]) =>
      [method.toUpperCase() + ' ' + path.replace('{threadId}', 't').replace('{surfaceId}', 'draft'), operation] as const)))
  const operations = requests.map(request => {
    const route = request.method + ' ' + request.url
    const operation = routes.get(route)
    assert.ok(operation, route)
    const header = operation.parameters?.find(p => p.in === 'header' && p.name === 'X-Window-Id')
    assert.equal(request.headers?.['X-Window-Id'], header ? 'win' : undefined, route)
    return operation.operationId
  })
  assert.deepEqual(operations, ['createThread', 'listThreads', 'getThread', 'getCanvas', 'saveCanvas',
    'steerRun', 'stopThread', 'archiveThread', 'getSettings', 'updateSettings', 'clearMemories'])
  const run = routes.get('POST ' + wire.paths[0])
  assert.equal(run?.operationId, 'runStream')
  assert.ok(run.parameters?.some(p => p.in === 'header' && p.name === 'X-Window-Id' && p.required))
})

test('用户消息中的业务引用类型和定位字段与 2.0 OpenAPI 一致', () => {
  const references: Reference[] = [
    { type: 'task', taskId: 1, termsVersion: 2 }, { type: 'draft', draftId: 2, draftVersion: 3 },
    { type: 'application', taskId: 1, applicationId: 4 }, { type: 'proof', taskId: 1, proofId: 5 },
    { type: 'negotiation', taskId: 1, negotiationId: 6 }, { type: 'post', postId: 7 },
    { type: 'reply', postId: 7, replyId: 8 }, { type: 'user', userId: 9 }, { type: 'notification', notificationId: 10 }
  ]
  const sent = compose({ text: '请比较', references }, () => 'm').forwardedProps?.references
  assert.ok(sent)
  const schemas = spec.components.schemas
  const types = schemas.BusinessReference.discriminator?.mapping
  assert.ok(types)
  assert.deepEqual(sent.map(item => item.type).sort(), Object.keys(types).sort())
  for (const ref of sent) {
    const schema: Schema = schemas[types[ref.type].replace('#/components/schemas/', '')]
    assert.equal(schema.properties.type.const, ref.type)
    assert.deepEqual(Object.keys(ref).sort(), Object.keys(schema.properties).sort())
  }
})

test('多项等待按中断编号恢复，只提交所选决定，答复不携带上下文', async () => {
  const { chat, wire } = dialogue()
  const question = { questionId: 'q1', mode: 'sync' as const, questions: [{ id: 'where', prompt: '地点？' }], createdAt: '' }
  const approval = { toolCallId: 'a', actionTitle: '发布任务', actionName: 'publish_task', summary: {}, riskSummary: '冻结积分' }
  const pending = { reason: 'ask_user' as const, interruptId: 'q', message: '地点？', question }
  chat.restore({ timeline: [], pendingInterrupts: [pending,
    { reason: 'tool_approval', interruptId: 'i', approval, message: '发布任务' }] })
  await assert.rejects(chat.submit({ text: '确认' }), { code: 'INTERRUPT_PENDING' })
  await assert.rejects(chat.decide('q', 'a', true))
  await assert.rejects(chat.decide('i', 'b', true))
  await assert.rejects(chat.answer({ ...question, questionId: 'old' }, '仙林'))
  assert.equal(wire.inputs.length, 0)
  await chat.decide('i', 'a', false)
  assert.deepEqual(wire.inputs[0].resume, [{ interruptId: 'i', status: 'resolved', payload: { type: 'reject' } }])
  assert.equal(wire.inputs[0].forwardedProps, undefined)
  chat.restore({ timeline: [], pendingInterrupts: [pending] })
  await assert.rejects(chat.decide('i', 'a', true))
  await chat.answer(question, { where: '仙林' })
  assert.deepEqual(wire.inputs[1].resume, [{ interruptId: 'q', status: 'resolved', payload: { where: '仙林' } }])
  await chat.answer({ ...question, mode: 'async' }, '鼓楼')
  assert.deepEqual(wire.inputs[2].forwardedProps, { userAction: { name: 'answer', questionId: 'q1', answer: '鼓楼' } })
  await chat.submit({ continue: true })
  assert.deepEqual(wire.inputs[3].forwardedProps, { continue: true })
  assert.deepEqual(wire.inputs[3].messages, [])
  assert.equal(new Set(wire.inputs.map(item => item.runId)).size, 4)
  await chat.dispose()
})

test('带图凭证在原生页显示本轮全部附件后才可交给助手核对', () => {
  const task = { ...sample.taskDetail, id: 91, myRole: 'REQUESTER' as const, status: 'PENDING_CONFIRMATION' as const, submissions: [
    { proof: { ...sample.completionProof, id: 13 }, attachments: [{ ...sample.file, id: 52 }, { ...sample.file, id: 53 }] },
    { proof: { ...sample.completionProof, id: 12 }, attachments: [{ ...sample.file, id: 51 }] }
  ] }
  assert.equal(taskSource(task).proofId, undefined)
  assert.equal(taskSource(task, new Set([51, 52])).proofId, undefined)
  assert.equal(taskSource(task, new Set([52, 53])).proofId, 13)
  assert.equal(taskSource({ ...task, submissions: [{ proof: { ...sample.completionProof, id: 14 }, attachments: [] }] }).proofId, 14)
})

test('图文、引用和追加按同一格式提交，详情、追加和停止共用窗口标识', async () => {
  const { api, requests } = client()
  const { chat, wire } = dialogue()
  const picture = { type: 'image' as const, source: { type: 'data' as const, mimeType: 'image/png', value: 'aW1n' } }
  const references = [{ type: 'post' as const, postId: 7 }, { type: 'task' as const, taskId: 4, termsVersion: 2 }]
  await chat.submit({ text: '比较', pictures: [picture], references })
  const { messages, forwardedProps } = wire.inputs[0]
  assert.deepEqual(messages[0].content, [{ type: 'text', text: '比较' }, picture])
  assert.deepEqual(forwardedProps, { references })
  await api.thread('t', 'win')
  await api.steer('t', 'win', { messages: [messages[0] as import('@ag-ui/core').UserMessage], forwardedProps })
  await api.stop('t', 'win')
  assert.deepEqual(requests.map(r => r.headers?.['X-Window-Id']), ['win', 'win', 'win'])
  assert.deepEqual(requests[1].data, { messages, forwardedProps })
  assert.equal(requests[2].data, undefined)
  await chat.submit({ text: '', pictures: [picture] })
  assert.deepEqual(wire.inputs[1].messages[0].content, [picture])
  assert.equal(wire.inputs[1].forwardedProps?.references, undefined)
  await assert.rejects(chat.submit({ text: '字'.repeat(8001) }))
  await chat.dispose()
})
