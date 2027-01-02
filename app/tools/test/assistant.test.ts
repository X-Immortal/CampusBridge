import { uuid } from './uuid'
import * as sample from './fixtures'
import test from 'node:test'
import assert from 'node:assert/strict'
import type { AxiosInstance, AxiosRequestConfig } from '@ohos/axios'
import { draftSource, stillRelevant, taskSource } from '../../entry/src/main/ets/agent/context'
import { Conversation } from '../../entry/src/main/ets/agent/conversation'
import { formAnswer, latestHistory, olderHistory } from '../../entry/src/main/ets/agent/history'
import { Wire, send, tokens } from './wire'
import { AssistantApi, type ThreadDetail } from '../../entry/src/main/ets/agent/assistantApi'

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

test('原生页发起会话只发送业务引用，历史游标原样传给分页接口', async () => {
  const { api, requests } = client()
  const task = { taskId: uuid(9), title: '  归还图书  ', termsVersion: 2, proofId: uuid(4),
    routeHint: '仅履约双方可见', imageUrls: ['private.jpg'] }
  await api.create(task)
  await api.create({ draftId: uuid(3), draftVersion: 7 })
  await api.create()
  await api.threads(3)
  const cursor = '2026-12-23T00:01:23+00:00|message:1'
  await api.thread('th/3', cursor)
  await api.threads(1, 40)
  assert.deepEqual(requests[0], { method: 'POST', url: '/api/agent/v1/threads',
    data: { taskId: uuid(9), title: '归还图书', termsVersion: 2, proofId: uuid(4) } })
  assert.deepEqual(requests[1].data, { draftId: uuid(3), draftVersion: 7 })
  assert.deepEqual(requests[2].data, {})
  assert.deepEqual(requests[3].params, { page: 3, size: 20 })
  assert.deepEqual(requests[4], { method: 'GET', url: '/api/agent/v1/threads/th%2F3',
    params: { before: cursor, limit: 30 } })
  assert.deepEqual(requests[5].params, { page: 1, size: 40 })
})

test('停止仅取消当前轮次，删除会话与删除单条记忆使用各自的资源路径', async () => {
  const { api, requests } = client()
  await api.cancel('a/b', 'c/d')
  await api.archive('a/b')
  await api.memories()
  await api.updateProfile({ preferredTaskCategories: ['ERRAND'], rewardPreference: null })
  await api.forget('abc/de')
  assert.deepEqual(requests.map(r => [r.method, r.url]), [
    ['POST', '/api/agent/v1/threads/a%2Fb/runs/c%2Fd/cancel'],
    ['DELETE', '/api/agent/v1/threads/a%2Fb'],
    ['GET', '/api/agent/v1/memories'],
    ['PATCH', '/api/agent/v1/memories/profile'],
    ['DELETE', '/api/agent/v1/memories/abc%2Fde']
  ])
  assert.deepEqual(requests[3].data, { preferredTaskCategories: ['ERRAND'], rewardPreference: null })
})

test('仅启用业务服务时不把站点首页或错误响应当作空会话', async () => {
  for (const body of ['<!doctype html>', {}, { code: 'ERROR', data: {} }]) {
    await assert.rejects(client(body).api.threads(), /校园助手暂时不可用/)
  }
})

function thread(...ids: string[]): ThreadDetail {
  return {
    threadId: 't', title: null, activeDraftId: null, status: 'ACTIVE', lastMessagePreview: null,
    updatedAt: '', createdAt: '', hasMore: true, nextBefore: ids[0], activeDraftVersion: null,
    activeTaskContext: null, pendingApproval: null, pendingInterrupt: null,
    timeline: ids.map(id => ({ kind: 'message', itemId: id, role: 'user', content: id }))
  }
}

test('刷新最新页保留向前翻阅的位置，移除已答复的问题，旧页不能恢复过期审批', () => {
  const current = thread('2', '3')
  current.pendingInterrupt = { reason: 'ask_user', interruptId: 'q', message: '地点？', surfaceId: 'form' }
  current.timeline.splice(1, 0, { kind: 'surface', surfaceId: 'form', operations: [] })
  const older = olderHistory(current, { ...thread('1', '2'), hasMore: false, nextBefore: null })
  assert.equal(older.pendingInterrupt?.interruptId, 'q')
  const newer = latestHistory(older, thread('3', '4'))
  assert.deepEqual(newer.timeline, thread('1', '2', '3', '4').timeline)
  assert.equal(newer.nextBefore, null)
  assert.equal(newer.pendingInterrupt, null)
  assert.deepEqual(latestHistory(newer, thread('5', '6')), thread('5', '6'))
  assert.throws(() => olderHistory(newer, { ...older, threadId: 'another' }))
  assert.equal(formAnswer({ requiresProof: false, deliveryDeadline: '2026-12-27T20:30:00', description: '' }),
    '建议交付时附图 · 否\n交付期限 · 2026-12-27 20:30')
  assert.equal(formAnswer({ campus: '仙林', deliveryLocation: '图书馆' }), '校区 · 仙林\n送达地点 · 图书馆')
})

test('从业务页咨询只带当前版本和本轮凭证编号，切换对象后撤掉原引用', () => {
  const task = { ...sample.taskDetail, id: uuid(91), termsVersion: 5, title: '帮取图书', routeHint: '门牌', myRole: 'REQUESTER' as const,
    submissions: [{ proof: { ...sample.completionProof, id: uuid(704), description: '说明' }, attachments: [{ ...sample.file, id: uuid(1) }] }, { proof: { ...sample.completionProof, id: uuid(703) }, attachments: [] }] }
  const source = taskSource({ ...task, status: 'PENDING_CONFIRMATION' }, new Set([uuid(1)]))
  assert.deepEqual(source, { title: task.title, taskId: uuid(91), termsVersion: 5, proofId: uuid(704) })
  assert.equal(taskSource({ ...task, status: 'IN_PROGRESS' }, new Set([uuid(1)])).proofId, undefined)
  assert.equal(taskSource({ ...task, status: 'PENDING_CONFIRMATION', myRole: null }, new Set([uuid(1)])).proofId, undefined)
  const saved = draftSource({ ...sample.taskDraft, title: '', id: uuid(4), draftVersion: 2, routeHint: '门牌' })
  assert.deepEqual(saved, { title: '未命名草稿', draftId: uuid(4), draftVersion: 2 })
  const current = { ...thread(), activeDraftId: uuid(4), activeDraftVersion: 3 }
  assert.equal(stillRelevant(saved, current), true)
  assert.equal(stillRelevant(source, current), false)
  assert.equal(stillRelevant(saved, { ...current, activeDraftId: uuid(8) }), false)
})

function dialogue() {
  const wire = new Wire(({ threadId, runId }, sink) => send(sink, [
    { type: 'RUN_STARTED', threadId, runId }, { type: 'RUN_FINISHED', threadId, runId, outcome: { type: 'success' } }
  ]))
  const chat = new Conversation('t', wire, { tokens, async cancel() {} },
    { text() {}, surface() {}, remove() {}, error(message) { assert.fail(message) } })
  return { wire, chat }
}

test('旧卡片、查看详情和过期问题不能替代本轮补充，取消只恢复当前中断', async () => {
  const { chat, wire } = dialogue()
  const pendingInterrupt = { reason: 'ask_user' as const, surfaceId: 'question', interruptId: 'q', message: '地点？' }
  const event = (surfaceId: string, name = 'answer') => JSON.stringify({ version: 'v0.9',
    action: { surfaceId, name, sourceComponentId: 'save', context: { campus: '仙林' } } })
  chat.restore({ timeline: [], pendingInterrupt })
  await assert.rejects(chat.action(event('other')), /回答当前/)
  await assert.rejects(chat.action(event('question', 'navigateNative')), /本机/)
  await assert.rejects(chat.dismissQuestion('earlier'))
  assert.equal(wire.inputs.length, 0)
  await chat.action(event('question'))
  assert.deepEqual(wire.inputs[0].resume, [{ interruptId: 'q', status: 'resolved', payload: { campus: '仙林' } }])
  chat.restore({ timeline: [], pendingInterrupt })
  await chat.dismissQuestion('q')
  assert.deepEqual(wire.inputs[1].resume, [{ interruptId: 'q', status: 'cancelled', payload: null }])
  await chat.dispose()
})

test('确认只使用本轮服务端审批标识，普通文字和错误编号不发起写入', async () => {
  const { chat, wire } = dialogue()
  chat.restore({ timeline: [], pendingInterrupt: {
    reason: 'tool_approval', surfaceId: 'panel_a', interruptId: 'i', approvalId: 'a', message: '选定接单人' } })
  await assert.rejects(chat.send('确认'), { code: 'INTERRUPT_PENDING' })
  await assert.rejects(chat.decide('j', 'a', true))
  await assert.rejects(chat.decide('i', 'b', true))
  await assert.rejects(chat.dismissQuestion('i'))
  assert.equal(wire.inputs.length, 0)
  await chat.decide('i', 'a', false)
  assert.deepEqual(wire.inputs[0].resume, [
    { interruptId: 'i', status: 'resolved', payload: { approvalId: 'a', decisions: [{ type: 'reject' }] } }
  ])
  await assert.rejects(chat.decide('i', 'a', true))
  await chat.dispose()
})
test('带图凭证在原生页显示本轮全部附件后才可交给助手核对', () => {
  const task = { ...sample.taskDetail, id: uuid(91), myRole: 'REQUESTER' as const, status: 'PENDING_CONFIRMATION' as const, submissions: [
    { proof: { ...sample.completionProof, id: uuid(13) }, attachments: [{ ...sample.file, id: uuid(52) }, { ...sample.file, id: uuid(53) }] },
    { proof: { ...sample.completionProof, id: uuid(12) }, attachments: [{ ...sample.file, id: uuid(51) }] }
  ] }
  assert.equal(taskSource(task).proofId, undefined)
  assert.equal(taskSource(task, new Set([uuid(51), uuid(52)])).proofId, undefined)
  assert.equal(taskSource(task, new Set([uuid(52), uuid(53)])).proofId, uuid(13))
  assert.equal(taskSource({ ...task, submissions: [{ proof: { ...sample.completionProof, id: uuid(14) }, attachments: [] }] }).proofId, uuid(14))
})
