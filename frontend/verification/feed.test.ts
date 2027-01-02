import { uuid } from './uuid'
import assert from 'node:assert/strict'
import { beforeEach, describe, it } from 'node:test'
import type { InternalAxiosRequestConfig } from 'axios'
import { createPinia, setActivePinia } from 'pinia'
import { followUser, unfollowUser } from '@/api/account'
import { http } from '@/api/http'
import type { Schema } from '@/api/types'
import { useAction } from '@/composables/useRequest'
import { announceChange } from '@/composables/tabChanges'
import { useDiscoveryFollows } from '@/composables/useDiscoveryFollows'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import { clearFeedMemory, feedRevision, getFeedSnapshot, saveFeedSnapshot } from '@/composables/feedMemory'

const snapshot = { items: [{ id: uuid(1) }, { id: uuid(2) }], total: 6, page: 2, hasMore: true }
beforeEach(() => clearFeedMemory())

function followResponse(config: InternalAxiosRequestConfig) {
  if (config.method === 'delete') return { config, data: '', status: 204, statusText: 'No Content', headers: {} }
  const data: Schema<'ApiResponseVoid'> = {
    code: 'SUCCESS', data: null, message: '成功', meta: { requestId: 'fixture', timestamp: '2026-12-13T12:00:00Z' }
  }
  return { config, data, status: 200, statusText: 'OK', headers: {} }
}

it('关注成功返回显式 null，取消关注的 204 响应没有返回值', async context => {
  const adapter = http.defaults.adapter
  context.after(() => { http.defaults.adapter = adapter })
  http.defaults.adapter = async config => followResponse(config)

  const followed: null = await followUser(uuid(9))
  const unfollowed: undefined = await unfollowUser(uuid(9))
  assert.equal(followed, null)
  assert.equal(unfollowed, undefined)
})

it('关注按作者同步，重复点击只发一次请求，取消关注后覆盖原来的状态', async context => {
  const adapter = http.defaults.adapter
  context.after(() => { http.defaults.adapter = adapter })
  const calls: string[] = []
  http.defaults.adapter = async config => {
    calls.push(`${config.method} ${config.url}`)
    return followResponse(config)
  }
  const follows = useDiscoveryFollows()
  const first = follows.setFollowing(uuid(9), true)
  assert.ok(follows.pending.has(uuid(9)))
  await Promise.all([first, follows.setFollowing(uuid(9), true)])
  assert.equal(follows.pending.size, 0)
  assert.equal(follows.following(uuid(9), false), true)
  assert.equal(follows.following(uuid(8), false), false)
  await follows.setFollowing(uuid(9), false)
  assert.equal(follows.following(uuid(9), true), false)
  assert.deepEqual(calls, [`post /users/${uuid(9)}/follow`, `delete /users/${uuid(9)}/follow`])
})

describe('浏览列表恢复', () => {
  it('签到和普通操作保留列表，帖子互动只使帖子和混合列表失效', async () => {
    saveFeedSnapshot('posts', snapshot, 'POST')
    saveFeedSnapshot('tasks', snapshot, 'TASK')
    saveFeedSnapshot('all', snapshot)
    const before = feedRevision()
    await useAction().run(async () => {})
    announceChange({ kind: 'check-in' })
    assert.equal(feedRevision(), before)
    const tasks = feedRevision('TASK')
    announceChange({ kind: 'reaction', postId: uuid(1), type: 'MARK', active: true, count: 1 })
    assert.equal(getFeedSnapshot('posts'), undefined)
    assert.equal(getFeedSnapshot('all'), undefined)
    assert.equal(feedRevision('TASK'), tasks)
    assert.equal(getFeedSnapshot('tasks'), snapshot)
    announceChange({ kind: 'task', taskId: uuid(1), action: 'updated' })
    assert.equal(getFeedSnapshot('tasks'), undefined)
  })

  it('关注后加载下一页不会把第一页的旧关注状态写回缓存', async () => {
    setActivePinia(createPinia())
    let following = false
    const feed = useInfiniteFeed<{ id: string; following: boolean }>({
      cacheKey: () => 'discovery',
      getKey: item => item.id,
      fetchPage: async page => ({ items: [{ id: uuid(page), following }], total: 2 })
    })
    await feed.restore()
    following = true
    clearFeedMemory()
    await feed.loadMore()
    assert.equal(feed.items.value.length, 2)
    await feed.restore()
    assert.deepEqual(feed.items.value, [{ id: uuid(1), following: true }])
  })
  it('已加载页与筛选独立保留，用户会话不串用', () => {
    saveFeedSnapshot('user-a:tasks:free', snapshot)
    assert.deepEqual(getFeedSnapshot('user-a:tasks:free'), snapshot)
    assert.equal(getFeedSnapshot('user-a:tasks:online'), undefined)
    assert.equal(getFeedSnapshot('user-b:tasks:free'), undefined)
  })
  it('业务操作使旧列表失效，也使在途请求不能保存旧代次', () => {
    saveFeedSnapshot('tasks', snapshot)
    const before = feedRevision()
    clearFeedMemory()
    assert.equal(getFeedSnapshot('tasks'), undefined)
    assert.notEqual(feedRevision(), before)
  })
  it('过期内容不再恢复', context => {
    let now = 0
    context.mock.method(Date, 'now', () => now)
    saveFeedSnapshot('tasks', snapshot)
    now = 16 * 60 * 1000
    assert.equal(getFeedSnapshot('tasks'), undefined)
  })
  it('保留最近浏览的八个列表，淘汰旧筛选', () => {
    for (let i = 0; i < 8; i++) saveFeedSnapshot(String(i), snapshot)
    getFeedSnapshot('0')
    saveFeedSnapshot('8', snapshot)
    assert.deepEqual(getFeedSnapshot('0'), snapshot)
    assert.equal(getFeedSnapshot('1'), undefined)
  })
})

it('跨页更新保留已读范围，超过接口单次上限时分批取回并继续加载下一页', async () => {
  setActivePinia(createPinia())
  const rows = Array.from({ length: 160 }, (_, index) => index)
  const calls: number[][] = []
  const feed = useInfiniteFeed<number>({
    pageSize: 12, getKey: item => item,
    fetchPage: async (page, size) => {
      calls.push([page, size])
      return { items: rows.slice((page - 1) * size, page * size), total: rows.length }
    }
  })
  await feed.reload()
  for (let i = 1; i < 9; i++) await feed.loadMore()
  calls.length = 0
  rows.shift()
  const refreshing = feed.refresh()
  assert.equal(feed.loading.value, false)
  assert.equal(feed.items.value.length, 108)
  await refreshing
  assert.deepEqual(calls, [[1, 100], [2, 100]])
  assert.deepEqual(feed.items.value, rows.slice(0, 108))
  await feed.loadMore()
  assert.deepEqual(feed.items.value, rows.slice(0, 120))
})

it('同步响应晚于筛选切换时保留新结果，刷新失败后仍能在原处重试', async () => {
  setActivePinia(createPinia())
  let result = Promise.resolve({ items: [1], total: 1 })
  const feed = useInfiniteFeed<number>({ getKey: n => n, fetchPage: () => result })
  await feed.reload()
  let resolve!: (data: { items: number[]; total: number }) => void
  result = new Promise(done => { resolve = done })
  const refreshing = feed.refresh()
  result = Promise.resolve({ items: [2], total: 1 })
  await feed.reload()
  resolve({ items: [1, 3], total: 2 })
  await refreshing
  assert.deepEqual(feed.items.value, [2])
  result = Promise.reject(new Error('网络暂不可用'))
  await feed.refresh()
  assert.deepEqual(feed.items.value, [2])
  assert.ok(feed.loadMoreError.value)
  result = Promise.resolve({ items: [4], total: 1 })
  await feed.loadMore()
  assert.deepEqual(feed.items.value, [4])
})
