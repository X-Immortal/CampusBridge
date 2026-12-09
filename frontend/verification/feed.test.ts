import assert from 'node:assert/strict'
import { beforeEach, describe, it } from 'node:test'
import { clearFeedMemory, feedRevision, getFeedSnapshot, saveFeedSnapshot } from '../src/composables/feedMemory'

const snapshot = { items: [{ id: 1 }, { id: 2 }], total: 6, page: 2, hasMore: true }
beforeEach(clearFeedMemory)
describe('浏览列表恢复', () => {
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
