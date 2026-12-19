import assert from 'node:assert/strict'
import { beforeEach, describe, it } from 'node:test'
import { createPinia, setActivePinia } from 'pinia'
import { http } from '@/api/http'
import { useDiscoveryFollows } from '@/composables/useDiscoveryFollows'
import { useInfiniteFeed } from '@/composables/useInfiniteFeed'
import { clearFeedMemory, feedRevision, getFeedSnapshot, saveFeedSnapshot } from '@/composables/feedMemory'

const snapshot = { items: [{ id: 1 }, { id: 2 }], total: 6, page: 2, hasMore: true }
beforeEach(clearFeedMemory)

it('关注按作者同步，重复点击只发一次请求，取消关注后覆盖原来的状态', async context => {
  const adapter = http.defaults.adapter
  context.after(() => { http.defaults.adapter = adapter })
  const calls: string[] = []
  http.defaults.adapter = async config => {
    calls.push(`${config.method} ${config.url}`)
    return { config, data: null, status: 204, statusText: 'No Content', headers: {} }
  }
  const follows = useDiscoveryFollows()
  const first = follows.setFollowing(9, true)
  assert.ok(follows.pending.has(9))
  await Promise.all([first, follows.setFollowing(9, true)])
  assert.equal(follows.pending.size, 0)
  assert.equal(follows.following(9, false), true)
  assert.equal(follows.following(8, false), false)
  await follows.setFollowing(9, false)
  assert.equal(follows.following(9, true), false)
  assert.deepEqual(calls, ['post /users/9/follow', 'delete /users/9/follow'])
})

describe('浏览列表恢复', () => {
  it('关注后加载下一页不会把第一页的旧关注状态写回缓存', async () => {
    setActivePinia(createPinia())
    let following = false
    const feed = useInfiniteFeed<{ id: number; following: boolean }>({
      cacheKey: () => 'discovery',
      getKey: item => item.id,
      fetchPage: async page => ({ items: [{ id: page, following }], total: 2 })
    })
    await feed.restore()
    following = true
    clearFeedMemory()
    await feed.loadMore()
    assert.equal(feed.items.value.length, 2)
    await feed.restore()
    assert.deepEqual(feed.items.value, [{ id: 1, following: true }])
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
