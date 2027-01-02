import { uuid } from './uuid'
import * as sample from './fixtures'
import assert from 'node:assert/strict'
import test from 'node:test'
import { profilePost, profileTask, reputation } from '../../entry/src/main/ets/account/publications'
import { canInteract, updateReaction } from '../../entry/src/main/ets/community/posts'

test('公开发单只在招募中展示截止时间，其他状态仍能查看履约信息', () => {
  const task = { id: uuid(14), deadline: '2027-01-01', rewardAmount: 16, title: '发单' }
  assert.equal(profileTask({ ...sample.publicTaskSummary, ...task, status: 'OPEN' }).card?.deadline, task.deadline)
  const item = profileTask({ ...sample.publicTaskSummary, ...task, status: 'IN_PROGRESS' })
  assert.equal(item.card?.deadline, undefined)
  assert.equal(item.card?.rewardAmount, 16)
  assert.equal(item.status, 'IN_PROGRESS')
})

test('仅已发布和关闭评论的帖子显示互动，取消收藏同步更新原帖且不修改同编号的任务', () => {
  assert.deepEqual(['PUBLISHED', 'CLOSED', 'PENDING_REVIEW', 'HIDDEN', 'REJECTED'].map(canInteract),
    [true, true, false, false, false])
  const item = profilePost({ ...sample.post, id: uuid(1), markCount: 5, coverUrl: '/cover', tags: [] }, true)
  const task = profileTask({ ...sample.publicTaskSummary, id: uuid(1), status: 'OPEN' })
  assert.equal(item.card?.viewerMarked, true)
  assert.deepEqual(item.card?.images, ['/cover'])
  const cancel = { postId: uuid(1), active: false, like: false, count: 4 }
  updateReaction(item.card, cancel)
  updateReaction(task.card, cancel)
  assert.equal(item.card?.viewerMarked, false)
  assert.equal(item.card?.markCount, 4)
  assert.equal(task.card?.viewerMarked, undefined)
  updateReaction(item.card, { ...cancel, active: true, like: true, count: 2 })
  assert.equal(item.card?.likeCount, 2)
  assert.equal(item.card?.viewerMarked, false)
})

test('合作评价按角色分开，零好评与未收到评价分开显示', () => {
  const [publisher, provider] = reputation({ requesterCompletedCount: 5, requesterReviewCount: 2,
    requesterPositiveRate: 0, requesterBreachCount: 1, providerCompletedCount: 3, providerPositiveRate: 0 })
  assert.equal(publisher.rate, '0%')
  assert.equal(publisher.breaches, 1)
  assert.equal(provider.completed, 3)
  assert.equal(provider.rate, '')
  assert.equal(provider.breaches, 0)
})
