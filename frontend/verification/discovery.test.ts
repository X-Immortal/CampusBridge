import assert from 'node:assert/strict'
import { it } from 'node:test'
import { contentFilters, discoveryQuery, feedView, followingOnly, relatedPeople, searchTerm } from '@/composables/discovery'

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

it('同学列表需要有效关键词，空白输入回到内容流', () => {
  assert.equal(searchTerm({ q: '  陈月  ' }), '陈月')
  assert.equal(feedView({ view: 'people', q: '陈月' }), 'people')
  assert.equal(feedView({ view: 'people', q: '  ' }), 'latest')
  assert.equal(feedView({ view: 'people', q: ['陈', '月'] }), 'latest')
})

it('任务优先按截止时间排列，切换类型只使用对应筛选项', () => {
  const query = { q: '  书 ', scope: 'following', view: 'tasks', tag: '读书', campus: '仙林', category: 'ERRAND', rewardType: 'FREE' }
  assert.deepEqual(contentFilters(query), {
    itemTypes: ['TASK'], keyword: '书', followingOnly: true, sortBy: 'DEADLINE',
    campus: '仙林', category: 'ERRAND', rewardType: 'FREE'
  })
  const latest = contentFilters({ ...query, sort: 'CREATED_AT', campus: '过期选项' })
  assert.equal(latest.sortBy, 'CREATED_AT')
  assert.equal(latest.campus, undefined)
  assert.deepEqual(contentFilters({ ...query, view: 'posts' }), {
    itemTypes: ['POST'], keyword: '书', followingOnly: true, sortBy: 'CREATED_AT', tag: '读书'
  })
})

it('综合搜索优先展示同名同学，只有部分匹配时给内容留出位置', () => {
  const people = ['陈月', '月明', '陈月', '月白'].map((nickname, userId) => ({ nickname, userId }))
  assert.deepEqual(relatedPeople(people, '陈月', true), [people[0], people[2]])
  assert.deepEqual(relatedPeople(people, '月', true), [])
  assert.deepEqual(relatedPeople(people, '月', false), people.slice(0, 3))
})
