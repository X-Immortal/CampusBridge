import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import type { Schema } from '@/api/types'
import { draftFields, toCreateTaskRequest, toDraftRequest } from '@/composables/task/taskForm'
import { deadlineInFuture, fulfillmentActions, withdrawalCostsCredit, automaticAcceptanceAt } from '@/composables/task/taskState'
import { formatDateTime } from '@/composables/presentation'
import { applicationStatuses, fulfillmentStatuses, rewardTypes, taskCategories, taskStatuses } from '@/constants/task'

const baseDraft: Schema<'SaveTaskDraftRequest'> = {
  title: ' 代取材料 ', description: ' 在服务台领取 ', campus: '仙林', location: '图书馆',
  completionStandard: '送到服务台', category: 'ERRAND', rewardType: 'ONLINE', rewardAmount: 10,
  deadline: '2098-08-24T21:35:00'
}

describe('1.0 任务契约', () => {
  it('枚举区分任务、履约和申请记录', () => {
    assert.deepEqual(Object.keys(taskCategories).sort(), ['AGENCY', 'ERRAND', 'TUTORING'])
    assert.deepEqual(Object.keys(rewardTypes).sort(), ['FREE', 'OFFLINE', 'ONLINE'])
    assert.deepEqual(Object.keys(taskStatuses).sort(), [
      'CANCELLED', 'COMPLETED', 'IN_PROGRESS', 'OPEN', 'PENDING_REVIEW', 'REJECTED', 'TERMINATED'
    ])
    assert.ok(fulfillmentStatuses.WITHDRAWN)
    assert.ok(applicationStatuses.CANCELLED)
  })

  it('草稿允许缺项，发布请求补充默认接单方式并保留完整字段', () => {
    assert.equal(toDraftRequest({ title: ' 阶段草稿 ' }).title, '阶段草稿')
    assert.equal(toCreateTaskRequest({ title: '阶段草稿' }), undefined)
    const publish = toCreateTaskRequest(baseDraft)
    assert.ok(publish)
    assert.equal(publish.title, '代取材料')
    assert.equal(publish.rewardAmount, 10)
    assert.equal(publish.matchingMode, 'DIRECT_ACCEPT')
    assert.equal(publish.deadline, '2098-08-24T21:35:00')
    assert.equal(publish.completionStandard, '送到服务台')
    const offline = toCreateTaskRequest({ ...baseDraft, rewardType: 'OFFLINE', rewardDescription: '  现场报酬  ' })
    assert.equal(offline?.rewardAmount, undefined)
    assert.equal(offline?.rewardDescription, '现场报酬')
  })

  it('再来一单沿用需求与报酬，重新填写招募截止时间', () => {
    const next = draftFields(baseDraft, true)
    assert.equal(next.deadline, undefined)
    assert.equal(next.title, baseDraft.title)
    assert.equal(next.rewardAmount, 10)
  })

  it('按北京时间解析招募截止，恰好到期即关闭入口', (context) => {
    const deadline = '2098-08-24T21:35:00'
    const instant = Date.parse('2098-08-24T13:35:00Z')
    let now = instant - 1
    context.mock.method(Date, 'now', () => now)
    assert.equal(deadlineInFuture(deadline), true)
    now = instant
    assert.equal(deadlineInFuture(deadline), false)
    assert.equal(formatDateTime(deadline), formatDateTime('2098-08-24T13:35:00Z'))
  })

  it('冷静期按秒计算且超过五分钟才扣分', () => {
    const acceptedAt = '2098-08-24T21:35:00'
    const boundary = Date.parse('2098-08-24T13:40:00Z')
    assert.equal(withdrawalCostsCredit(acceptedAt, boundary), false)
    assert.equal(withdrawalCostsCredit(acceptedAt, boundary + 999), false)
    assert.equal(withdrawalCostsCredit(acceptedAt, boundary + 1000), true)
  })

  it('自动验收以实际提醒时间计算，退回或争议不显示旧期限', () => {
    const pending = { status: 'PENDING_CONFIRMATION', submittedAt: '2098-08-24T21:35:00' } as const
    assert.equal(automaticAcceptanceAt(pending), undefined)
    const reminded = { ...pending, confirmationTimeoutRemindedAt: '2098-08-26T09:00:00' }
    assert.equal(automaticAcceptanceAt(reminded), '2098-08-27T01:00:00.000Z')
    assert.equal(automaticAcceptanceAt({ ...reminded, status: 'DISPUTED' }), undefined)
    assert.equal(automaticAcceptanceAt({ ...reminded, status: 'IN_PROGRESS' }), undefined)
  })

  it('验收由发布者执行，退出由接单者执行，争议状态暂停普通动作', () => {
    const awaiting = { requesterId: 2, providerId: 3, status: 'PENDING_CONFIRMATION' } as const
    const requester = fulfillmentActions(awaiting, 2)
    const provider = fulfillmentActions(awaiting, 3)
    assert.ok(requester.confirm && requester.reject && requester.dispute)
    assert.ok(!provider.confirm && !provider.reject && provider.dispute)
    const inProgress = fulfillmentActions({ ...awaiting, status: 'IN_PROGRESS' }, 3)
    assert.ok(inProgress.submit && inProgress.withdraw)
    const disputed = fulfillmentActions({ ...awaiting, status: 'DISPUTED' }, 3)
    assert.ok(!disputed.submit && !disputed.withdraw)
    assert.equal(fulfillmentActions({ ...awaiting, status: 'DISPUTE_COMPLETED' }, 2).review, true)
    assert.equal(fulfillmentActions({ ...awaiting, status: 'DISPUTE_COMPLETED' }, 4).review, false)
  })
})
