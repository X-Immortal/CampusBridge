import assert from 'node:assert/strict'
import { it } from 'node:test'
import { discoveryQuery, feedView, followingOnly } from '@/composables/discovery'

it('帖子话题与任务筛选互斥，关注范围独立于类型', () => {
  const query = { q: '借书', scope: 'following', view: 'posts', tag: '社团' }
  const tasks = discoveryQuery(query, 'tasks')
  assert.equal(tasks.tag, undefined)
  assert.equal(tasks.scope, 'following')
  assert.equal(tasks.q, '借书')
  const posts = discoveryQuery({ view: 'tasks', category: 'ERRAND', sort: 'DEADLINE', rewardType: 'FREE' }, 'posts')
  assert.equal(posts.category, undefined)
  assert.equal(posts.rewardType, undefined)
  assert.equal(posts.sort, undefined)
})

it('找人只带关键词，旧关注流链接仍能识别', () => {
  assert.deepEqual(discoveryQuery({ q: '陈', scope: 'following', campus: '仙林', tag: '读书' }, 'people'), { q: '陈', view: 'people' })
  assert.equal(followingOnly({ view: 'following' }), true)
  assert.equal(followingOnly({ view: 'people', scope: 'following' }), false)
  assert.equal(feedView({ tag: '读书' }), 'posts')
})
