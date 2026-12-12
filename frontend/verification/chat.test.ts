import assert from 'node:assert/strict'
import { setImmediate } from 'node:timers/promises'
import { it } from 'node:test'
import { effectScope, ref } from 'vue'
import { http } from '@/api/http'
import type { Schema } from '@/api/types'
import { useChatTitles } from '@/composables/useChatTitles'
import { messageDay } from '@/composables/presentation'

it('私信按校园日期分组，跨年保留年份', () => {
  assert.equal(messageDay('2022-02-03T23:59:00'), '2022年2月3日')
  assert.equal(messageDay('2022-02-03T16:00:00Z'), '2022年2月4日')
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
