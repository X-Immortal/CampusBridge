import assert from 'node:assert/strict'
import { setImmediate } from 'node:timers/promises'
import { it } from 'node:test'
import { createPinia } from 'pinia'
import { effectScope, ref } from 'vue'
import { http } from '@/api/http'
import type { Schema } from '@/api/types'
import { useChatTitles } from '@/composables/useChatTitles'
import { useNotificationStore } from '@/stores/notification'
import { chatTimeDivider, noticeTime } from '@/composables/presentation'

it('从通知详情返回时恢复剩余圆点和位置，重新进入时只标记新一批', async t => {
  const store = useNotificationStore(createPinia())
  const adapter = http.defaults.adapter
  t.after(() => { http.defaults.adapter = adapter })
  let reads = 0
  http.defaults.adapter = async config => {
    assert.equal(config.url, '/notifications/read-all')
    assert.equal(config.method, 'post')
    const updatedIds = ++reads === 1 ? [18, 21, 23] : [24]
    const data = { updatedIds, updatedCount: updatedIds.length }
    return { config, data: { code: 'SUCCESS', data }, status: 200, headers: {}, statusText: 'OK' }
  }

  const visit = await store.openList(2)
  visit.highlights.delete(21)
  store.rememberList({ ...visit, top: 315 })
  const restored = await store.openList(2)
  assert.equal(restored.top, 315)
  assert.deepEqual([...restored.highlights], [18, 23])
  assert.equal(reads, 1)

  const next = await store.openList(2)
  assert.equal(next.top, 0)
  assert.deepEqual([...next.highlights], [24])
  store.rememberList(next)
  await store.openList(4)
  assert.equal(reads, 3)
  store.rememberList(next)
  store.stop()
  await store.openList(2)
  assert.equal(reads, 4)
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
  const messages = ref<Schema<'MessageView'>[]>([
    { contextType: 'TASK', contextId: 7 }, { contextType: 'TASK', contextId: 7 },
    { contextType: 'TASK', contextId: 8 }, { contextType: 'POST', contextId: 7 }
  ])
  const calls: unknown[] = []
  http.defaults.adapter = async config => {
    calls.push(config.params)
    const data = [{ type: 'POST', id: 7, title: '旧书交流' }, { type: 'TASK', id: 7, title: '取回旧书' }]
    return { config, data: { code: 'SUCCESS', data }, status: 200, headers: {}, statusText: 'OK' }
  }
  const titleFor = scope.run(() => useChatTitles(messages, ref({ type: 'TASK', id: 7 })))!
  await setImmediate()
  assert.equal(titleFor('TASK', 7), '取回旧书')
  assert.equal(titleFor('POST', 7), '旧书交流')
  assert.equal(titleFor('TASK', 8), null)
  messages.value = [...messages.value, { contextType: 'POST', contextId: 7 }]
  await setImmediate()
  assert.deepEqual(calls, [{ taskIds: [7, 8], postIds: [7] }])
})
