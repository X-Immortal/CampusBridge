import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import type { Schema } from '@/api/types'
import { draftFields, toCreateTaskRequest, toDraftRequest } from '@/composables/task/taskForm'
import { collaborationStage, collaborationTiming, settlementCredits, fulfillmentPeer, settlementNote, deadlineInFuture, fulfillmentActions, deliveryTimeError, deliveryCancellation, releaseEffect, automaticAcceptanceAt } from '@/composables/task/taskState'
import { isCollaborationLocation, taskDestination, taskNoticeDestination, publishedItem, historyItem, applicationDestination, taskPeer, taskProgress, taskSchedule } from '@/composables/task/taskOverview'
import { formatDateTime } from '@/composables/presentation'
import { applicationStatuses, fulfillmentStatuses, rewardTypes, taskCategories, taskStatuses } from '@/constants/task'

const baseDraft: Schema<'SaveTaskDraftRequest'> = {
  title: ' 代取材料 ', description: ' 在服务台领取 ', campus: '仙林', location: '图书馆',
  completionStandard: '送到服务台', category: 'ERRAND', rewardType: 'ONLINE', rewardAmount: 10,
  deadline: '2098-08-24T21:35:00', deliveryDeadline: '2098-08-25T21:35:00'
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

  it('答复协商仍展示交付期限，逾期满七天时不再引导接单者提交', () => {
    const pending: Schema<'TaskOverviewItem'> = { fulfillmentStatus: 'IN_PROGRESS', nextAction: 'RESPOND',
      dueAt: '2098-08-24T21:35:00', deliveryDeadline: '2098-08-25T21:35:00' }
    assert.match(taskSchedule(pending).deadline ?? '', /21:35 前答复/)
    assert.match(taskSchedule(pending).context ?? '', /21:35 前交付/)
    const expired = historyItem({ myRole: 'PROVIDER',
      fulfillment: { status: 'IN_PROGRESS', deliveryDeadline: '2000-01-01T12:00:00' } })
    assert.equal(expired.nextAction, undefined)
    assert.equal(taskProgress(expired), '正在取消')
    assert.equal(taskSchedule(expired).deadline, '交付逾期已满 7 天')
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
    assert.equal(publish.deliveryDeadline, baseDraft.deliveryDeadline)
    assert.equal(toCreateTaskRequest({ ...baseDraft, deliveryDeadline: undefined }), undefined)
    assert.equal(publish.completionStandard, '送到服务台')
    const offline = toCreateTaskRequest({ ...baseDraft, rewardType: 'OFFLINE', rewardDescription: '  现场报酬  ' })
    assert.equal(offline?.rewardAmount, undefined)
    assert.equal(offline?.rewardDescription, '现场报酬')
  })

  it('再来一单沿用需求与报酬，重新填写招募截止时间', () => {
    const next = draftFields(baseDraft, true)
    assert.equal(next.deadline, undefined)
    assert.equal(next.deliveryDeadline, undefined)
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

  it('发单和延期共用三十天上限，交付到秒判定，解除以招募截止为界', context => {
    const start = '2098-08-01T11:00:00'
    const due = '2098-08-31T11:00:00'
    const end = Date.parse('2098-08-31T03:00:00Z')
    context.mock.method(Date, 'now', () => Date.parse('2098-08-01T03:00:00Z'))
    assert.ok(deliveryTimeError(start, start))
    assert.ok(deliveryTimeError(due, due))
    assert.equal(deliveryTimeError(due, start), undefined)
    assert.equal(deliveryTimeError(due, start, start), undefined)
    assert.ok(deliveryTimeError('2098-08-31T11:00:01', start, start))
    assert.equal(deliveryCancellation(due, end), undefined)
    assert.equal(deliveryCancellation(due, end + 1000), '2098-09-07T03:00:00.000Z')
    const task = { rewardType: 'ONLINE' as const, deadline: due }
    assert.match(releaseEffect(task, end - 1), /继续冻结/)
    assert.match(releaseEffect(task, end), /原路退回/)
  })

  it('自动验收以实际提醒时间计算，退回或争议不显示旧期限', () => {
    const pending = { status: 'PENDING_CONFIRMATION', submittedAt: '2098-08-24T21:35:00' } as const
    assert.equal(automaticAcceptanceAt(pending), undefined)
    const reminded = { ...pending, confirmationTimeoutRemindedAt: '2098-08-26T09:00:00' }
    assert.equal(automaticAcceptanceAt(reminded), '2098-08-27T01:00:00.000Z')
    assert.equal(automaticAcceptanceAt({ ...reminded, status: 'DISPUTED' }), undefined)
    assert.equal(automaticAcceptanceAt({ ...reminded, status: 'IN_PROGRESS' }), undefined)
  })

  it('验收由发布者执行，协商由双方发起，争议状态暂停普通动作', () => {
    const awaiting = { requesterId: 2, providerId: 3, status: 'PENDING_CONFIRMATION' } as const
    const requester = fulfillmentActions(awaiting, 2)
    const provider = fulfillmentActions(awaiting, 3)
    assert.ok(requester.confirm && requester.reject && requester.dispute)
    assert.ok(!provider.confirm && !provider.reject && provider.dispute)
    const inProgress = fulfillmentActions({ ...awaiting, status: 'IN_PROGRESS' }, 3)
    assert.ok(inProgress.submit && inProgress.negotiate)
    const disputed = fulfillmentActions({ ...awaiting, status: 'DISPUTED' }, 3)
    assert.ok(!disputed.submit && !disputed.negotiate)
    assert.equal(fulfillmentActions({ ...awaiting, status: 'COMPLETED' }, 2).review, true)
    assert.equal(fulfillmentActions({ ...awaiting, status: 'COMPLETED' }, 4).review, false)
  })
})

describe('我的任务与协作详情', () => {
  it('发布列表区分选人、验收和争议，过期的申请不再提示选人', () => {
    const task = { id: 10, candidateCount: 2, deadline: '2098-12-20T12:00:00' }
    const selecting = publishedItem(task)
    assert.equal(selecting.nextAction, 'SELECT_PROVIDER')
    assert.equal(taskProgress(selecting), '2 人待选')
    assert.equal(taskSchedule(selecting).context, undefined)
    assert.match(taskSchedule(selecting).deadline ?? '', /12:00 停止招募/)
    assert.equal(publishedItem({ ...task, deadline: '2000-01-01T12:00:00' }).nextAction, undefined)
    assert.equal(publishedItem({ fulfillmentStatus: 'PENDING_CONFIRMATION' }).nextAction, 'CONFIRM')
    assert.equal(taskProgress(publishedItem({ fulfillmentStatus: 'DISPUTED' })), '等待裁决')
  })

  it('区分待本人处理的事项和等待对方的进展', () => {
    const delivery = { fulfillmentStatus: 'IN_PROGRESS' } as const
    assert.equal(taskProgress(delivery), '等待交付')
    assert.equal(taskProgress({ ...delivery, nextAction: 'SUBMIT' }), '待我交付')
    assert.equal(taskProgress({ ...delivery, nextAction: 'RESPOND' }), '待我答复')
    assert.equal(taskProgress({ fulfillmentStatus: 'PENDING_CONFIRMATION', nextAction: 'CONFIRM' }), '待我验收')
  })

  it('双方看到提交时间，提醒后才有自动验收时间', () => {
    const waiting: Schema<'TaskOverviewItem'> = {
      myRole: 'PROVIDER', peerName: '陈月', submittedAt: '2098-08-24T21:35:00', fulfillmentStatus: 'PENDING_CONFIRMATION'
    }
    assert.equal(taskPeer(waiting), '发布人 陈月')
    assert.equal(taskProgress(waiting), '等待验收')
    assert.match(taskSchedule(waiting).context ?? '', /21:35 提交/)
    assert.equal(taskSchedule(waiting).deadline, undefined)
    const provider = taskSchedule({ ...waiting, confirmationTimeoutRemindedAt: '2098-08-26T09:00:00' })
    const requester = taskSchedule({ ...waiting, myRole: 'REQUESTER', nextAction: 'CONFIRM', dueAt: '2098-08-27T09:00:00' })
    assert.deepEqual(provider, requester)
    assert.equal(provider.deadline, '8/27 09:00 起可能自动验收')
  })

  it('交付逾期仍能提交，另有协商时分别提示取消和答复时间', () => {
    const item: Schema<'TaskOverviewItem'> = {
      fulfillmentStatus: 'IN_PROGRESS', nextAction: 'SUBMIT', deliveryDeadline: new Date(Date.now() - 3600000).toISOString()
    }
    const overdue = taskSchedule(item)
    assert.equal(overdue.context, '已过交付时间')
    assert.match(overdue.deadline ?? '', /自动取消/)
    const negotiating = taskSchedule({ ...item, nextAction: 'RESPOND', dueAt: '2098-08-27T09:00:00' })
    assert.equal(negotiating.context, '已过交付时间，' + overdue.deadline)
    assert.match(negotiating.deadline ?? '', /前答复/)
  })

  it('退回后双方分别看到重交操作和等待状态', () => {
    const record: Schema<'MyFulfillmentView'> = {
      fulfillment: { id: 7, status: 'IN_PROGRESS', providerId: 3 }, submittedAt: '2026-12-12T12:00:00'
    }
    const provider = historyItem({ ...record, myRole: 'PROVIDER' })
    assert.equal(provider.nextAction, 'RESUBMIT')
    assert.equal(taskProgress(provider), '待我补交')
    assert.equal(taskSchedule(provider).context, '上次提交已退回')
    const owner = historyItem({ ...record, myRole: 'REQUESTER', peerName: '陈月' })
    assert.equal(owner.nextAction, undefined)
    assert.equal(taskPeer(owner), '接单人 陈月')
    assert.equal(taskProgress(owner), '等待补交')
  })

  it('换人后旧申请和协作记录不会指向新接单者', () => {
    const task = { id: 1, providerId: 4, currentFulfillmentId: 9, providerReputation: { creditScore: 99 } }
    assert.equal(applicationDestination({ task, application: { status: 'ACCEPTED', applicantId: 3 } })?.name, 'task-detail')
    const record = { requesterId: 2, providerId: 3, providerName: '梁帆' }
    const peer = fulfillmentPeer(record, task, 2)
    assert.equal(peer?.id, 3)
    assert.equal(peer?.reputation, undefined)
    assert.equal(fulfillmentPeer(record, task, 4), undefined)
  })

  it('结算说明按本次履约和支付方式展示', () => {
    const task = { rewardType: 'ONLINE' as const, rewardAmount: 12 }
    assert.equal(settlementNote(task, 'DISPUTED'), '已托管 12 积分')
    assert.equal(settlementNote(task, 'COMPLETED'), '已结算给接单者 12 积分')
    assert.equal(settlementNote(task, 'TERMINATED'), '已退回发布者 12 积分')
    assert.equal(settlementNote(task, 'WITHDRAWN'), undefined)
    assert.equal(settlementNote({ rewardType: 'OFFLINE' }, 'COMPLETED'), undefined)
  })

  it('从原任务或评价返回时只匹配同一次协作，保留列表筛选条件', () => {
    const inline = { name: 'my-tasks', query: { board: 'history', role: 'REQUESTER', page: '2', collaboration: '12' }, params: {} }
    const page = { name: 'fulfillment-detail', query: { focus: 'delivery' }, params: { fulfillmentId: '12' } }
    for (const route of [inline, page]) {
      assert.ok(isCollaborationLocation(route, 12))
      assert.ok(!isCollaborationLocation(route, 7))
      assert.ok(!isCollaborationLocation(route, undefined))
    }
    assert.ok(!isCollaborationLocation({ ...inline, name: 'task-detail' }, 12))
    assert.ok(!isCollaborationLocation({ ...inline, query: {} }, 12))
  })

  it('协作按当前交付、补交和答复期限提示，待验收改用最新提交时间', () => {
    const fulfillment = { status: 'IN_PROGRESS', deliveryDeadline: '2098-08-25T19:00:00' } as const
    const revision = { fulfillment, submissions: [{ proof: { rejectedAt: '2098-08-22T12:00:00' } }] }
    const pending = { ...revision, negotiations: [{ status: 'PENDING' as const, initiatorId: 3, expiresAt: '2098-08-24T17:30:00' }] }
    assert.match(collaborationTiming({ fulfillment }).deadline ?? '', /19:00 前交付/)
    assert.match(collaborationTiming(revision).deadline ?? '', /19:00 前补交/)
    assert.match(collaborationTiming(pending, 2).deadline ?? '', /17:30 前答复/)
    assert.match(collaborationTiming(pending, 3).deadline ?? '', /17:30 申请到期/)
    const checking = { ...pending, fulfillment: { status: 'PENDING_CONFIRMATION' as const },
      submissions: [{ proof: { submittedAt: '2098-08-24T16:05:00' } }, ...revision.submissions] }
    assert.match(collaborationTiming(checking).time ?? '', /16:05 提交/)
    assert.deepEqual(collaborationTiming({ ...checking, fulfillment: { status: 'COMPLETED' } }), {})
  })

  it('我发布的列表中原定交付时间不能当作延期后的协作期限', () => {
    const published = publishedItem({ currentFulfillmentId: 10, fulfillmentStatus: 'IN_PROGRESS', deliveryDeadline: '2000-01-01T18:30:00' })
    assert.equal(taskSchedule(published).deadline, undefined)
    assert.equal(taskProgress(published), '等待交付')
  })

  it('列表标题与履约通知打开同一次协作，通知按内容定位', () => {
    const row = taskDestination(4, 12)
    const notice = { relatedType: 'FULFILLMENT', relatedId: 12 } as const
    for (const [type, focus] of [
      ['PROOF_SUBMITTED', 'delivery'], ['CONFIRMATION_TIMEOUT_REMINDER', 'delivery'],
      ['COMPLETION_REJECTED', 'revision'], ['REVIEW_RECEIVED', 'reviews']
    ] as const) {
      assert.deepEqual(taskNoticeDestination({ ...notice, type }), { ...row, query: { negotiation: undefined, focus } })
    }
    assert.deepEqual(taskNoticeDestination({ ...notice, negotiationId: 30 }), { ...row, query: { negotiation: 30, focus: undefined } })
    assert.equal(taskNoticeDestination({ ...notice, targetUnavailable: true }), undefined)
  })

  it('新申请通知定位到申请人，招募时点任务标题先看任务', () => {
    assert.deepEqual(taskDestination(4), { name: 'task-detail', params: { taskId: 4 } })
    assert.deepEqual(taskNoticeDestination({ relatedType: 'TASK', relatedId: 4, type: 'APPLICATION_CREATED', actor: { id: 9 } }),
      { name: 'task-candidates', params: { taskId: 4 }, query: { applicant: 9 } })
    assert.deepEqual(taskNoticeDestination({ relatedType: 'TASK', relatedId: 4, type: 'APPLICATION_REJECTED' }), taskDestination(4))
  })

  it('协作按当前状态和访问者区分答复、补交与验收，旧协商不覆盖新进展', () => {
    const now = Date.now()
    const fulfillment = { status: 'IN_PROGRESS', requesterId: 2, providerId: 3 } as const
    const revision = { fulfillment, submissions: [{ proof: { rejectedAt: '2026-11-06T12:00:00' } }] }
    const pending = { ...revision, negotiations: [{ status: 'PENDING' as const, initiatorId: 3 }] }
    assert.equal(collaborationStage(revision, 3, now), '待我补交')
    assert.equal(collaborationStage(pending, 2, now), '待我答复')
    assert.equal(collaborationStage(pending, 3, now), '等对方答复')
    assert.equal(collaborationStage({ ...revision, negotiations: [{ status: 'ACCEPTED' }] }, 2, now), '等对方补交')
    const checking = { ...pending, fulfillment: { ...fulfillment, status: 'PENDING_CONFIRMATION' as const } }
    assert.equal(collaborationStage(checking, 2, now), '待我验收')
    assert.equal(collaborationStage(checking, 3, now), '等对方验收')
    assert.equal(collaborationStage({ ...pending, fulfillment: { status: 'DISPUTED' } }, 2, now), '等待裁决')
    assert.equal(collaborationStage({ ...pending, fulfillment: { status: 'COMPLETED' } }, 3, now), '已完成')
  })

  it('交付逾期满七天后，协作先提示正在取消，再展示实际取消结果', () => {
    const fulfillment = { status: 'IN_PROGRESS', deliveryDeadline: '2000-01-01T12:00:00' } as const
    assert.match(collaborationTiming({ fulfillment }, 3, Date.parse('2000-01-02T00:00:00+08:00')).deadline ?? '', /自动取消/)
    assert.equal(collaborationTiming({ fulfillment }, 3).deadline, '交付逾期已满 7 天')
    assert.equal(collaborationStage({ fulfillment }, 3, Date.now()), '正在取消')
    assert.equal(collaborationStage({
      fulfillment: { status: 'TERMINATED' }, history: [{ eventType: 'DELIVERY_TIMEOUT_CANCELLED', toStatus: 'TERMINATED' }]
    }, 3, Date.now()), '超时取消')
  })

  it('仅显示对应履约或争议的结算信用变动，排除同号评价和其他协作', () => {
    const entries: Schema<'CreditHistoryView'>[] = [
      { sourceType: 'FULFILLMENT', sourceId: 4, changeValue: 2 },
      { sourceType: 'DISPUTE', sourceId: 9, changeValue: -15 },
      { sourceType: 'REVIEW', sourceId: 4, changeValue: -2 },
      { sourceType: 'FULFILLMENT', sourceId: 9, changeValue: 4 },
      { sourceType: 'DISPUTE', sourceId: 4, changeValue: -15 }
    ]
    assert.deepEqual(settlementCredits(entries, 4), entries.slice(0, 1))
    assert.deepEqual(settlementCredits(entries, 4, 9), entries.slice(0, 2))
    assert.deepEqual(settlementCredits(entries, 12), [])
  })
})
