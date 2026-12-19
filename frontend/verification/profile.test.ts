import assert from 'node:assert/strict'
import { it } from 'node:test'
import { cooperationRows, profilePost } from '@/composables/profile'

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
