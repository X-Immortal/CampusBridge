import assert from 'node:assert/strict'
import { it } from 'node:test'
import { contentFilters, discoveryQuery, feedView, followingOnly, relatedPeople, searchExcerpt, searchTerm, selectFilter } from '@/composables/discovery'

it('帖子话题与任务筛选互斥，关注范围独立于类型', () => {
  const query = { q: '借书', scope: 'following', tab: 'posts', tag: '社团' }
  const tasks = discoveryQuery(query, 'tasks')
  assert.equal(tasks.tag, undefined)
  assert.equal(tasks.scope, 'following')
  assert.equal(tasks.q, '借书')
  const posts = discoveryQuery({ tab: 'tasks', category: 'ERRAND', sort: 'DEADLINE', rewardType: 'FREE' }, 'posts')
  assert.equal(posts.category, undefined)
  assert.equal(posts.rewardType, undefined)
  assert.equal(posts.sort, undefined)
})

it('找人只带关键词，关注范围独立于栏目', () => {
  assert.deepEqual(discoveryQuery({ q: '陈', scope: 'following', campus: '仙林', tag: '读书' }, 'people'), { q: '陈', tab: 'people' })
  assert.equal(followingOnly({ tab: 'posts', scope: 'following' }), true)
  assert.equal(followingOnly({ tab: 'people', scope: 'following' }), false)
  assert.equal(feedView({ tag: '读书' }), 'posts')
})

it('同学列表需要有效关键词，空白输入回到内容流', () => {
  assert.equal(searchTerm({ q: '  陈月  ' }), '陈月')
  assert.equal(feedView({ tab: 'people', q: '陈月' }), 'people')
  assert.equal(feedView({ tab: 'people', q: '  ' }), 'latest')
  assert.equal(feedView({ tab: 'people', q: ['陈', '月'] }), 'latest')
})

it('任务优先按截止时间排列，切换类型只使用对应筛选项', () => {
  const query = { q: '  书 ', scope: 'following', tab: 'tasks', tag: '读书', campus: '仙林', category: 'ERRAND', rewardType: 'FREE' }
  assert.deepEqual(contentFilters(query), {
    itemTypes: ['TASK'], keyword: '书', followingOnly: true, sortBy: 'DEADLINE',
    campus: '仙林', category: 'ERRAND', rewardType: 'FREE'
  })
  const latest = contentFilters({ ...query, sort: 'CREATED_AT', campus: '过期选项' })
  assert.equal(latest.sortBy, 'CREATED_AT')
  assert.equal(latest.campus, undefined)
  assert.deepEqual(contentFilters({ ...query, tab: 'posts' }), {
    itemTypes: ['POST'], keyword: '书', followingOnly: true, sortBy: 'CREATED_AT', tag: '读书'
  })
})

it('再次选择同一筛选项取消该条件，排序保持选中', () => {
  const query = { q: '书', scope: 'following', tab: 'tasks', campus: '仙林', sort: 'CREATED_AT' }
  assert.deepEqual(selectFilter(query, 'campus', '仙林'), { ...query, campus: undefined })
  assert.deepEqual(selectFilter(query, 'campus', '鼓楼'), { ...query, campus: '鼓楼' })
  assert.deepEqual(selectFilter(query, 'sort', 'CREATED_AT'), query)
  assert.equal(selectFilter({ tab: 'posts', tag: '社团' }, 'tag', '社团').tag, undefined)
})

it('综合搜索按接口顺序预览两位同学，可展开至五位再收起', () => {
  const people = ['月', '月明', '陈月', '月白', '小月', '五月'].map((nickname, userId) => ({ nickname, userId }))
  assert.deepEqual(relatedPeople(people, false), people.slice(0, 2))
  assert.deepEqual(relatedPeople(people, true), people.slice(0, 5))
  assert.deepEqual(relatedPeople(people.slice(0, 1), true), [people[0]])
  assert.deepEqual(relatedPeople([], false), [])
})

it('搜索摘要保留匹配处的上下文，不截断短句或无匹配的摘要', () => {
  const prefix = '活动介绍'.repeat(10)
  assert.equal(searchExcerpt(prefix + '。请在东门等。', '东门'), '请在东门等。')
  assert.equal(searchExcerpt('📖'.repeat(18) + 'Vue', 'vue'), '…' + '📖'.repeat(15) + 'Vue')
  assert.equal(searchExcerpt('快递到了，一起去东门吧。', '东门'), '快递到了，一起去东门吧。')
  assert.equal(searchExcerpt(prefix, '东门'), prefix)
})
