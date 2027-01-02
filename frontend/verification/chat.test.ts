import { uuid } from './uuid'
import assert from 'node:assert/strict'
import { parseChatFrame } from '@/api/chat-socket'
import { setImmediate } from 'node:timers/promises'
import { it } from 'node:test'
import { createPinia } from 'pinia'
import { effectScope, ref } from 'vue'
import { http } from '@/api/http'
import type { Schema } from '@/api/types'
import { useChatTitles } from '@/composables/useChatTitles'
import { useNotificationVisitStore } from '@/stores/notification-visit'
import { useSessionStore } from '@/stores/session'
import { chatTimeDivider, noticeTime, notificationTitle } from '@/composables/presentation'

it('旧任务通知沿用原截止时间，更新操作提示，其他通知保留原文', () => {
  const title = '请在 12月20日 22:07 前提交凭证'
  assert.equal(notificationTitle({ subjectTitle: null, type: 'DELIVERY_REMINDER', title }), '请在 12月20日 22:07 前提交完成说明')
  assert.equal(notificationTitle({ subjectTitle: null, type: 'DELIVERY_OVERDUE', title: '交付已逾期，未提交将在 12月21日 22:07:11 自动取消' }),
    '任务已逾期。若仍未提交，任务将在 12月21日 22:07:11 自动取消')
  assert.equal(notificationTitle({ subjectTitle: null, type: 'POST_REPLY', title }), title)
})

it('列表先返回时可查看通知，批量已读完成后保留已查看状态和其余圆点', async t => {
  const store = useNotificationVisitStore(createPinia())
  const adapter = http.defaults.adapter
  t.after(() => { http.defaults.adapter = adapter })
  const requests: string[] = []
  http.defaults.adapter = async config => {
    requests.push(`${config.method} ${config.url}`)
    const updatedIds = requests.length === 1 ? [uuid(18), uuid(21), uuid(23)] : [uuid(24)]
    const data = { updatedIds, updatedCount: updatedIds.length }
    return { config, data: { code: 'SUCCESS', data }, status: 200, headers: {}, statusText: 'OK' }
  }

  assert.equal(store.openList(2), 0)
  assert(store.highlighted({ id: uuid(21), readAt: null }))
  store.dismiss(uuid(21))
  store.rememberList(2, 315)
  await setImmediate()
  assert.equal(store.openList(2), 315)
  assert(!store.highlighted({ id: uuid(21), readAt: null }))
  assert(store.highlighted({ id: uuid(18), readAt: '2026-12-13T12:00:00' }))
  assert(!store.needsRead({ id: uuid(23), readAt: null }))
  assert(store.needsRead({ id: uuid(24), readAt: null }))
  assert.deepEqual(requests, ['post /notifications/read-all'])

  assert.equal(store.openList(2), 0)
  await setImmediate()
  assert.equal(requests.length, 2)
  assert(!store.highlighted({ id: uuid(18), readAt: '2026-12-13T12:00:00' }))
  assert(store.highlighted({ id: uuid(24), readAt: '2026-12-13T13:00:00' }))
})

it('自动已读失败仍能逐条查看，重新进入和切换账号不沿用上次标记', async t => {
  const pinia = createPinia()
  const store = useNotificationVisitStore(pinia)
  const adapter = http.defaults.adapter
  t.after(() => { http.defaults.adapter = adapter })
  let attempts = 0
  http.defaults.adapter = async () => {
    attempts++
    throw new Error('网络错误')
  }
  store.openList(2)
  await setImmediate()
  assert(store.needsRead({ id: uuid(18), readAt: null }))
  assert(!store.highlighted({ id: uuid(20), readAt: '2026-12-13T12:00:00' }))
  store.dismiss(uuid(18))
  store.rememberList(2, 315)
  assert.equal(store.openList(2), 315)
  assert(!store.highlighted({ id: uuid(18), readAt: null }))
  store.rememberList(2, 120)
  assert.equal(store.openList(4), 0)
  assert(store.highlighted({ id: uuid(18), readAt: null }))
  store.rememberList(4, 250)
  useSessionStore(pinia).sessionVersion = 'next'
  await setImmediate()
  assert.equal(store.openList(4), 0)
  await setImmediate()
  assert.equal(attempts, 3)
})

it('通知按校园时区显示日期和时间，跨年保留年份', () => {
  assert.equal(noticeTime('2022-02-03T23:59:00'), '2022年2月3日 23:59')
  assert.equal(noticeTime('2022-02-03T16:00:00Z'), '2022年2月4日 00:00')
})

it('私信按相邻消息的间隔分段，满五分钟或跨天再显示时间', () => {
  const now = Date.parse('2026-12-13T12:00:00+08:00')
  assert.equal(chatTimeDivider('2026-12-13T09:00:00', undefined, now), '09:00')
  assert.equal(chatTimeDivider('2026-12-13T09:04:59', '2026-12-13T09:00:00', now), undefined)
  assert.equal(chatTimeDivider('2026-12-13T09:08:00', '2026-12-13T09:04:59', now), undefined)
  assert.equal(chatTimeDivider('2026-12-13T09:13:00', '2026-12-13T09:08:00', now), '09:13')
  assert.equal(chatTimeDivider('2026-12-12T16:00:00Z', '2026-12-12T23:59:00', now), '00:00')
})

it('历史私信每段都标明日期或星期，只有今天省略日期', () => {
  const now = Date.parse('2026-12-13T12:00:00+08:00')
  assert.equal(chatTimeDivider('2026-12-12T18:40:00', '2026-12-12T17:40:00', now), '昨天 18:40')
  assert.equal(chatTimeDivider('2026-12-09T19:55:00', undefined, now), '星期三 19:55')
  assert.equal(chatTimeDivider('2026-12-09T20:55:00', '2026-12-09T19:55:00', now), '星期三 20:55')
  assert.equal(chatTimeDivider('2026-12-06T18:40:00', undefined, now), '12月6日 18:40')
  assert.equal(chatTimeDivider('2026-12-03T18:55:00', '2026-12-03T17:55:00', now), '12月3日 18:55')
  assert.equal(chatTimeDivider('2026-12-03T18:56:00', '2026-12-03T18:55:00', now), undefined)
  assert.equal(chatTimeDivider('2025-12-06T18:40:00', undefined, now), '2025年12月6日 18:40')
})

it('同页引用去重，帖子与任务同号时分别匹配，省略的标题不可见', async t => {
  const scope = effectScope()
  const adapter = http.defaults.adapter
  t.after(() => { scope.stop(); http.defaults.adapter = adapter })
  const messages = ref<Pick<Schema<'MessageView'>, 'content'>[]>([
    { content: [{ type: 'image', fileId: uuid(9), imageUrl: `/api/v1/conversations/${uuid(3)}/messages/${uuid(1)}/images/${uuid(9)}` }] },
    { content: [{ type: 'task', taskId: uuid(7) }, { type: 'task', taskId: uuid(7) }] },
    { content: [{ type: 'task', taskId: uuid(8) }, { type: 'post', postId: uuid(7) }, { type: 'reply', postId: uuid(7), replyId: uuid(3) }] }
  ])
  const calls: unknown[] = []
  http.defaults.adapter = async config => {
    calls.push(config.params)
    const data = [{ type: 'POST', id: uuid(7), title: '旧书交流' }, { type: 'TASK', id: uuid(7), title: '取回旧书' },
      { type: 'REPLY', id: uuid(3), postId: uuid(9), title: '其他帖子的回复' }]
    return { config, data: { code: 'SUCCESS', data }, status: 200, headers: {}, statusText: 'OK' }
  }
  const titleFor = scope.run(() => useChatTitles(messages, ref({ type: 'task', taskId: uuid(7) })))!
  await setImmediate()
  assert.equal(titleFor({ type: 'task', taskId: uuid(7) }), '取回旧书')
  assert.equal(titleFor({ type: 'post', postId: uuid(7) }), '旧书交流')
  assert.equal(titleFor({ type: 'task', taskId: uuid(8) }), null)
  assert.equal(titleFor({ type: 'reply', postId: uuid(7), replyId: uuid(3) }), null)
  messages.value = [...messages.value, { content: [{ type: 'post', postId: uuid(7) }] }]
  await setImmediate()
  assert.deepEqual(calls, [{ taskIds: [uuid(7), uuid(8)], postIds: [uuid(7)], userIds: [], replyIds: [uuid(3)] }])
})

it('私信帧仅接收当前帧声明的会话消息，忽略损坏或缺少编号的消息', () => {
  const frame = { type: 'MESSAGE', conversationId: uuid(3), actorId: uuid(4), sequence: 1, message: { sequence: 1, id: uuid(9), conversationId: uuid(3) } }
  for (const input of [null, '{', 'null', 'false', '{}', JSON.stringify({ ...frame, conversationId: uuid(5) }),
    JSON.stringify({ ...frame, message: { conversationId: uuid(3) } })]) {
    assert.equal(parseChatFrame(input), undefined)
  }
  assert.deepEqual(parseChatFrame(JSON.stringify(frame)), frame)
})

it('已读、在线和输入提示保留原会话编号，忽略无效的会话 UUID', () => {
  for (const type of ['READ', 'PRESENCE', 'TYPING']) {
    const frame = { type, conversationId: uuid(9), userId: uuid(2), actorId: uuid(2), sequence: 12, online: true, typing: false }
    assert.deepEqual(parseChatFrame(JSON.stringify(frame)), frame)
    assert.equal(parseChatFrame(JSON.stringify({ ...frame, conversationId: 1.5 })), undefined)
  }
})
