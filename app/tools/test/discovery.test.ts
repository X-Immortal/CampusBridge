import { uuid } from './uuid'
import * as sample from './fixtures'
import assert from 'node:assert/strict'
import test from 'node:test'
import type { DiscoveryApi, ProfileApi } from '../../entry/src/main/ets/business/api'
import { Feed, Query } from '../../entry/src/main/ets/discovery/query'
import { exactPerson, recentPublications, suggestedPosts, suggestedTasks } from '../../entry/src/main/ets/discovery/suggestions'

test('仅唯一完整昵称命中可补最近发布，按任务和帖子共同的发布时间取前两条', async () => {
  const people = [{ ...sample.userSearch, userId: uuid(4), nickname: 'Li' }]
  assert.equal(exactPerson(people, 1, 'li'), uuid(4))
  assert.equal(exactPerson(people, 2, 'Li'), '')
  assert.equal(exactPerson(people, 1, 'L'), '')
  const api = {
    async publicPosts() { return { data: { data: { items: [
      { id: uuid(2), title: '旧帖', createdAt: '2026-12-17T13:00:00' },
      { id: uuid(3), title: '新帖', createdAt: '2026-12-18T13:00:00' }
    ] } } } },
    async publicTasks() { return { data: { data: { items: [
      { id: uuid(3), title: '任务', createdAt: '2026-12-18T14:00:00' }
    ] } } } }
  } as unknown as ProfileApi
  assert.deepEqual((await recentPublications(api, uuid(4))).map(item => item.title), ['任务', '新帖'])
})

test('即将截止仅推荐一天内仍可报名的任务，排除首屏同类型重复项', async () => {
  const now = Date.parse('2026-12-17T03:00:00Z')
  const api = {
    async listContent(...args: Parameters<DiscoveryApi['listContent']>) {
      assert.equal(args[7], 'DEADLINE')
      return { data: { data: { items: [-1, 0, 1, 2, 24, 25].map(hours => ({
        sourceId: uuid(hours + 5), title: '任务', deadline: new Date(now + hours * 3600000).toISOString()
      })) } } }
    }
  } as unknown as DiscoveryApi
  const rows = await suggestedTasks(api, new Query(), [{ ...sample.contentItem, tags: [], itemType: 'TASK', sourceId: uuid(6) },
    { ...sample.contentItem, tags: [], itemType: 'POST', sourceId: uuid(7) }], now)
  assert.deepEqual(rows.map(item => item.id), [uuid(7), uuid(29)])
})

test('话题与关注范围内的帖子沿用筛选，重置任务筛选保留栏目及排序', async () => {
  const api = {
    async listContent(...args: Parameters<DiscoveryApi['listContent']>) {
      assert.deepEqual(args.slice(1, 4), ['考研', ['POST'], true])
      return { data: { data: { items: [{ sourceId: uuid(1), title: '已展示' }, { sourceId: uuid(2), title: '备考' }] } } }
    },
    async getRecommendations() { return { data: { data: { hotPosts: [{ id: uuid(3), title: '全站热帖' }] } } } }
  } as unknown as DiscoveryApi
  const posts = new Query().select(Feed.Posts)
  posts.tag = '考研'
  posts.following = true
  assert.deepEqual((await suggestedPosts(api, posts, [{ ...sample.contentItem, tags: [], itemType: 'POST', sourceId: uuid(1) }])).map(row => row.id), [uuid(2)])
  assert.deepEqual((await suggestedPosts(api, new Query(), [])).map(row => row.id), [uuid(3)])
  const tasks = posts.select(Feed.Tasks)
  tasks.latest = true
  tasks.campus = '浦口'
  const cleared = tasks.clearFilters()
  assert.equal(cleared.section, Feed.Tasks)
  assert.equal(cleared.latest, true)
  assert.equal(cleared.filtered, false)
  assert.equal(tasks.campus, '浦口')
})
