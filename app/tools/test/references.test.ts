import test from 'node:test'
import assert from 'node:assert/strict'
import type { Services } from '../../entry/src/main/ets/business/session'
import { applicants, search, toggle } from '../../entry/src/main/ets/agent/references'
import { attachment, blocks, sources } from '../../entry/src/main/ets/agent/context'
import { compose } from '../../entry/src/main/ets/agent/messages'
import { toolResult } from '../../entry/src/main/ets/agent/results'

test('按选择顺序引用同一任务的不同申请，移除和重新添加不影响其他类型', () => {
  const people = [{ applicationId: 2, nickname: '甲', message: '隐私' }, { applicationId: 9, nickname: '乙' }]
  const selected = sources(applicants(6, people as Parameters<typeof applicants>[1]))
  const mixed = toggle(selected, attachment({ type: 'post', postId: 2 }, '活动'))
  const reordered = toggle(toggle(mixed, selected[0]), selected[0])
  const body = compose({ text: '比较', references: reordered.map(item => item.reference) }, () => 'u')
  assert.deepEqual(body.forwardedProps?.references, [
    { type: 'application', taskId: 6, applicationId: 9 }, { type: 'post', postId: 2 },
    { type: 'application', taskId: 6, applicationId: 2 }
  ])
  assert.doesNotMatch(JSON.stringify(body), /隐私|活动|甲|乙/)
})

test('选择器使用所见版本，任务的凭证、解除申请和帖子的楼内回复保留父级定位字段', async () => {
  function result(data: object) { return { data: { data } } }
  const api = {
    tasks: {
      listTasks: (keyword: string) => result({ items: [{ id: 6, title: keyword, termsVersion: 7 }], total: 21 }),
      getTaskDetail: () => result({ submissions: [{ proof: { id: 42, description: '交付' } }],
        negotiations: [{ id: 35, reason: '协商' }] }),
      pageTaskDrafts: () => result({ items: [{ id: 5, draftVersion: 4 }] })
    },
    posts: { listChildren: (id: number, root: number) => {
      assert.deepEqual([id, root], [7, 4])
      return result({ items: [{ id: 19, content: '回复', authorName: '甲' }] })
    } }
  } as unknown as Services
  const page = await search(api, '公开任务', ' 取书 ', 1)
  assert.equal(page.more, true)
  assert.equal(page.items[0].label, '任务 · 取书')
  assert.deepEqual(page.items[0].reference, { type: 'task', taskId: 6, termsVersion: 7 })
  const nested = await search(api, '公开任务', '', 1, page.items[0].reference)
  assert.deepEqual(nested.items.map(item => item.reference), [
    { type: 'proof', taskId: 6, proofId: 42 }, { type: 'negotiation', taskId: 6, negotiationId: 35 }
  ])
  assert.deepEqual((await search(api, '草稿', '', 1)).items[0].reference, { type: 'draft', draftId: 5, draftVersion: 4 })
  const reply = await search(api, '帖子', '', 1, { type: 'reply', postId: 7, replyId: 4 })
  assert.deepEqual(reply.items[0].reference, { type: 'reply', postId: 7, replyId: 19 })
})

test('用户图文保留原顺序，点击业务图片回执才按当前权限读图', async () => {
  assert.deepEqual(blocks([{ type: 'text', text: '前' }, { type: 'image', source: {
    type: 'data', mimeType: 'image/png', value: 'YQ==' } }, { type: 'text', text: '后' }]),
    [{ text: '前' }, { image: 'data:image/png;base64,YQ==' }, { text: '后' }])
  const calls: number[][] = []
  const api = { tasks: { readCompletionImage: (...ids: number[]) => {
    calls.push(ids)
    throw new Error('图片已失效')
  } } } as unknown as Services
  const result = toolResult(api, 'read_completion_image', JSON.stringify({
    message: '已查看凭证图片', taskId: 3, proofId: 4, fileId: 5
  }), false)
  assert.equal(calls.length, 0)
  await assert.rejects(result.read!(), /图片已失效/)
  assert.deepEqual(calls, [[3, 4, 5]])
  assert.equal(result.text, '已查看凭证图片')
})
