import assert from 'node:assert/strict'
import { it } from 'node:test'
import { cooperationRows, profilePost, profileTask } from '@/composables/profile'

it('合作记录按主页用户的角色分别统计，未收到评价时仍显示完成和违约次数', () => {
  const rows = cooperationRows({
    requesterCompletedCount: 2, requesterBreachCount: 1, requesterReviewCount: 0, requesterPositiveRate: 0,
    providerCompletedCount: 5, providerReviewCount: 3, providerPositiveRate: 2 / 3
  })
  assert.deepEqual(rows, [
    { role: '发布者', completed: 2, reviews: 0, positive: '—', breaches: 1 },
    { role: '接单者', completed: 5, reviews: 3, positive: '67%', breaches: 0 }
  ])
})

it('有评价且没有好评时显示 0%，与暂无评价区分', () => {
  const rows = cooperationRows({ requesterReviewCount: 1, requesterPositiveRate: 0 })
  assert.equal(rows[0].positive, '0%')
  assert.equal(rows[1].positive, '—')
})

it('主页任务保留首页的摘要、路线和接单方式，仅招募中的任务显示招募截止时间', () => {
  const task = {
    id: 10, title: '送书', summary: '送三本书到交换摊。', category: 'ERRAND', matchingMode: 'DIRECT_ACCEPT',
    campus: '仙林', location: '文学院资料室', deliveryLocation: '图书馆西连廊',
    deadline: '2026-12-29T16:00:00', rewardType: 'ONLINE', rewardAmount: 10
  } as const
  const card = profileTask({ ...task, status: 'OPEN' })
  assert.equal(card.itemType, 'TASK')
  assert.equal(card.sourceId, task.id)
  assert.equal(card.summary, task.summary)
  assert.equal(card.location, task.location)
  assert.equal(card.deliveryLocation, task.deliveryLocation)
  assert.equal(card.matchingMode, task.matchingMode)
  assert.equal(card.rewardAmount, task.rewardAmount)
  assert.equal(card.deadline, task.deadline)
  for (const status of ['IN_PROGRESS', 'COMPLETED'] as const) {
    const item = profileTask({ ...task, status })
    assert.equal(item.status, status)
    assert.equal(item.deadline, undefined)
  }
})

it('关闭评论的公开帖子保留配图、互动计数和当前用户的互动状态', () => {
  const card = profilePost({
    id: 7, title: '工具借用', content: '已经归还', tags: ['维修'], status: 'CLOSED',
    coverUrl: '/cover.png', viewerLiked: false, viewerMarked: true, replyCount: 3, likeCount: 2, markCount: 10
  })
  assert.equal(card.sourceId, 7)
  assert.equal(card.summary, '已经归还')
  assert.deepEqual(card.images, ['/cover.png'])
  assert.equal(card.status, 'CLOSED')
  assert.equal(card.replyCount, 3)
  assert.equal(card.likeCount, 2)
  assert.equal(card.markCount, 10)
  assert.equal(card.viewerLiked, false)
  assert.equal(card.viewerMarked, true)
})
