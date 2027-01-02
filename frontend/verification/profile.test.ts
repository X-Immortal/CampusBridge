import { uuid } from './uuid'
import assert from 'node:assert/strict'
import { it } from 'node:test'
import { mergeProfile, profileFields } from '@/composables/profileForm'
import { profilePost, profileReviewSummary, profileTask } from '@/composables/profile'

it('资料合并保留手动清空的字段，标签独立编辑，同值修改不冲突', () => {
  const base = profileFields({ nickname: '小陈', bio: '简介', skillTags: ['算法'] })
  const draft = { ...base, nickname: '陈月', bio: '' }
  const remote = { ...base, nickname: '陈月', college: '软件学院', skillTags: ['绘画'] }
  const { values, base: updated, conflicts } = mergeProfile(base, draft, remote)
  assert.deepEqual(conflicts, [])
  assert.equal(values.bio, '')
  assert.equal(values.college, '软件学院')
  assert.equal(updated.nickname, '陈月')
  values.skillTags?.push('速写')
  assert.deepEqual(updated.skillTags, ['绘画'])
  assert.deepEqual(remote.skillTags, ['绘画'])
})

it('更换头像等后续刷新不会掩盖同一字段的编辑冲突', () => {
  const base = profileFields({ nickname: '小陈' })
  const draft = { ...base, nickname: '本页' }
  const remote = { nickname: '另一页' }
  const first = mergeProfile(base, draft, remote)
  const refreshed = { ...remote, avatarUrl: 'avatar.png' }
  const next = mergeProfile(first.base, first.values, refreshed)
  assert.deepEqual(next.conflicts, ['昵称'])
  assert.equal(next.values.nickname, '本页')
  assert.equal(next.base.nickname, '小陈')
})

const emptySummary = {
  averageRating: 0,
  requesterCompletedCount: 0, requesterBreachCount: 0, requesterReviewCount: 0, requesterPositiveRate: 0,
  providerCompletedCount: 0, providerBreachCount: 0, providerReviewCount: 0, providerPositiveRate: 0
}

it('合作记录按主页用户的角色分别统计，未收到评价时仍显示完成和违约次数', () => {
  const summary = profileReviewSummary({
    ...emptySummary,
    averageRating: 4,
    requesterCompletedCount: 2, requesterBreachCount: 1, requesterReviewCount: 0, requesterPositiveRate: 0,
    providerCompletedCount: 5, providerReviewCount: 3, providerPositiveRate: 2 / 3
  })
  assert.equal(summary.averageRating, '4.0')
  assert.equal(summary.reviewCount, 3)
  assert.deepEqual(summary.roles, [
    { role: '发布人', completed: 2, reviews: 0, positiveRate: undefined, breaches: 1 },
    { role: '接单人', completed: 5, reviews: 3, positiveRate: '67%', breaches: 0 }
  ])
})

it('有评价且没有好评时显示 0%，与暂无评价区分', () => {
  const { roles } = profileReviewSummary({ ...emptySummary, requesterReviewCount: 1, requesterPositiveRate: 0 })
  assert.equal(roles[0].positiveRate, '0%')
  assert.equal(roles[1].positiveRate, undefined)
})

it('合作评价合计两个角色收到的评价，平均分沿用全部评价的平均星级', () => {
  const summary = profileReviewSummary({
    ...emptySummary,
    averageRating: 4.25, requesterReviewCount: 1, requesterPositiveRate: 0,
    providerReviewCount: 3, providerPositiveRate: 1
  })
  assert.equal(summary.averageRating, '4.3')
  assert.equal(summary.reviewCount, 4)
})

it('尚未收到评价时不展示零分，保留已经完成的任务数', () => {
  const summary = profileReviewSummary({ ...emptySummary, requesterCompletedCount: 1 })
  assert.equal(summary.reviewCount, 0)
  assert.equal(summary.averageRating, undefined)
  assert.equal(summary.roles[0].completed, 1)
  assert.ok(summary.roles.every(role => role.positiveRate === undefined))
})

it('主页任务保留首页的摘要、路线和接单方式，仅招募中的任务显示招募截止时间', () => {
  const task = {
    id: uuid(10), title: '送书', summary: '送三本书到交换摊。', category: 'ERRAND', matchingMode: 'DIRECT_ACCEPT',
    campus: '仙林', location: '文学院资料室', deliveryLocation: '图书馆西连廊',
    createdAt: '2026-12-27T16:00:00', deadline: '2026-12-29T16:00:00', deliveryDeadline: '2026-12-30T16:00:00',
    rewardType: 'ONLINE', rewardAmount: 10, rewardDescription: null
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
    id: uuid(7), title: '工具借用', content: '已经归还', tags: ['维修'], status: 'CLOSED',
    authorId: uuid(2), authorName: '小陈', authorAvatarUrl: null, imageCount: 1, pinnedReplyId: null,
    createdAt: '2026-12-13T12:00:00', updatedAt: '2026-12-13T12:00:00',
    coverUrl: '/cover.png', viewerLiked: false, viewerMarked: true, replyCount: 3, likeCount: 2, markCount: 10
  })
  assert.equal(card.sourceId, uuid(7))
  assert.equal(card.summary, '已经归还')
  assert.deepEqual(card.images, ['/cover.png'])
  assert.equal(card.status, 'CLOSED')
  assert.equal(card.replyCount, 3)
  assert.equal(card.likeCount, 2)
  assert.equal(card.markCount, 10)
  assert.equal(card.viewerLiked, false)
  assert.equal(card.viewerMarked, true)
})
