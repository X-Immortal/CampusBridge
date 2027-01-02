import { uuid } from './uuid'
import assert from 'node:assert/strict'
import { taskDetail } from './fixtures'
import { describe, it } from 'node:test'
import type { Schema } from '@/api/types'
import { draftFields, toCreateTaskRequest, toDraftRequest } from '@/composables/task/taskForm'
import {
  canEditTask, collaborationPeer, collaborationStage, collaborationDeadline, deadlineInFuture, deliveryTimeError, disputePause,
  pendingRelease, releaseEffect, resubmissionDeadline, settlementNote, taskActions, taskRemark
} from '@/composables/task/taskState'
import {
  draftRecordQuery, isCollaborationLocation, recordItem, recordSelection, roleRecord, selectedRecord, taskDestination,
  taskNoticeDestination, taskPeer, taskProgress, taskRecordQuery, taskSchedule
} from '@/composables/task/taskOverview'
import { acceptApplication, acceptDirect, confirmCompletion, createApplication, createReview, editTask, extendTask,
  getTaskDetail, handleNegotiation, listReviews, proposeNegotiation, rejectCompletion, submitCompletion, openDispute,
  deleteTaskDraft, pageTaskDrafts, publishTaskDraft, updateTaskDraft } from '@/api/task'
import { listMyTasks, listPendingTasks } from '@/api/account'
import { http } from '@/api/http'
import { formatDateTime } from '@/composables/presentation'
import { applicationStatuses, rewardTypes, taskCategories, taskStatuses } from '@/constants/task'

const baseDraft = {
  title: ' 代取材料 ', description: ' 在服务台领取 ', campus: '仙林', location: '图书馆',
  completionStandard: '送到服务台', category: 'ERRAND', rewardType: 'ONLINE', rewardAmount: 10,
  deadline: '2098-08-24T21:35:00', deliveryDeadline: '2098-08-25T21:35:00'
} satisfies Schema<'SaveTaskDraftRequest'>

describe('1.0 任务契约', () => {
  it('任务使用八个状态，申请单独记录结果', () => {
    assert.deepEqual(Object.keys(taskCategories).sort(), ['AGENCY', 'ERRAND', 'TUTORING'])
    assert.deepEqual(Object.keys(rewardTypes).sort(), ['FREE', 'OFFLINE', 'ONLINE'])
    assert.deepEqual(Object.keys(taskStatuses).sort(), [
      'CANCELLED', 'COMPLETED', 'DISPUTED', 'IN_PROGRESS', 'OPEN', 'PENDING_CONFIRMATION', 'PENDING_REVIEW', 'REJECTED'
    ])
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
    assert.equal(publish.deliveryDeadline, baseDraft.deliveryDeadline)
    assert.equal(toCreateTaskRequest({ ...baseDraft, deliveryDeadline: undefined }), undefined)
    assert.equal(publish.completionStandard, '送到服务台')
    const offline = toCreateTaskRequest({ ...baseDraft, rewardType: 'OFFLINE', rewardDescription: '  现场报酬  ' })
    assert.equal(offline?.rewardAmount, undefined)
    assert.equal(offline?.rewardDescription, '现场报酬')
  })

  it('再发类似任务时保留约定并清空两个截止时间', () => {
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

  it('发单、编辑和延期共用首次提交后三十天的上限', context => {
    const start = '2098-08-01T11:00:00'
    const due = '2098-08-31T11:00:00'
    const end = Date.parse('2098-08-31T03:00:00Z')
    context.mock.method(Date, 'now', () => Date.parse('2098-08-01T03:00:00Z'))
    assert.ok(deliveryTimeError(start, start))
    assert.ok(deliveryTimeError(due, due))
    assert.equal(deliveryTimeError(due, start), undefined)
    assert.equal(deliveryTimeError(due, start, start), undefined)
    assert.ok(deliveryTimeError('2098-08-31T11:00:01', start, start))
    assert.equal(resubmissionDeadline(due), new Date(end).toISOString())
    assert.equal(resubmissionDeadline(start), '2098-08-02T03:00:00.000Z')
  })

  it('只有发布者可以在招募截止前且无有效申请时修改约定', () => {
    const open = taskDetail({ myRole: 'REQUESTER', deadline: baseDraft.deadline })
    assert.ok(canEditTask(open))
    assert.ok(!canEditTask({ ...open, myRole: null }))
    assert.ok(!canEditTask({ ...open, status: 'REJECTED' }))
    assert.ok(!canEditTask({ ...open, candidateCount: 1 }))
    assert.ok(!canEditTask(open, Date.parse('2098-08-24T13:35:00Z')))
  })
})

describe('我的任务列表与详情', () => {
  it('草稿独立选中，保留搜索和分页，重新查询时清除选择', () => {
    const filters = { tab: 'drafts', q: '旧书', page: '2', sort: 'OLDEST' }
    const query = { ...filters, draft: uuid(7) }
    assert.equal(recordSelection(query, 'draft'), uuid(7))
    assert.equal(recordSelection(query), undefined)
    assert.equal(recordSelection({ draft: ['7', '8'] }, 'draft'), undefined)
    assert.deepEqual(draftRecordQuery({ ...filters, expandedTask: uuid(7), application: uuid(9) }, uuid(8)),
      { ...filters, draft: uuid(8), expandedTask: undefined, application: undefined })
    assert.deepEqual(taskRecordQuery(query), { ...filters, expandedTask: undefined, application: undefined })
  })

  it('按任务编号恢复选择，刷新待办或改变顺序时不会误选下一项', () => {
    const first = { item: { taskId: uuid(12) } }
    const other = { item: { taskId: uuid(21) } }
    const query = { page: '2', expandedTask: uuid(12) }
    assert.equal(selectedRecord([other, first], query), first)
    assert.equal(selectedRecord([other], query), undefined)
    assert.equal(recordSelection(query), uuid(12))
    assert.deepEqual(taskRecordQuery(query, other), { page: '2', expandedTask: uuid(21), application: undefined })
    for (const expandedTask of ['0', '-1', '3.5', '1e2', '9007199254740992', ['12', '21'], null]) {
      assert.equal(recordSelection({ expandedTask }), undefined)
    }
  })

  it('同一任务的不同申请分别选中，清除选中项时保留列表条件', () => {
    const item = { taskId: uuid(8) }
    const recent = { item, application: { id: uuid(41) } }
    const previous = { item, application: { id: uuid(40) } }
    const filters = { tab: 'accepted', panel: 'applications', q: '版面', sort: 'OLDEST', page: '2' }
    const query = { ...filters, expandedTask: uuid(8), application: uuid(40) }
    assert.equal(selectedRecord([recent, previous], query), previous)
    assert.equal(selectedRecord([recent], query), undefined)
    assert.deepEqual(taskRecordQuery(query, recent), { ...filters, expandedTask: uuid(8), application: uuid(41) })
    assert.deepEqual(taskRecordQuery(query), { ...filters, expandedTask: undefined, application: undefined })
  })

  it('最近的接单与发布显示各自的对方和时间，不推导待办动作', () => {
    const task = taskDetail({
      id: uuid(10), requesterName: '陈月', providerName: '梁帆', status: 'PENDING_CONFIRMATION',
      createdAt: '2026-12-18T08:00:00', acceptedAt: '2026-12-18T09:00:00'
    })
    const accepted = roleRecord(task, 'PROVIDER')
    const published = roleRecord(task, 'REQUESTER')
    assert.equal(accepted.item.peerName, '陈月')
    assert.match(accepted.time ?? '', /接单$/)
    assert.equal(published.item.peerName, '梁帆')
    assert.match(published.time ?? '', /发布$/)
    assert.equal(taskProgress(accepted.item), '待验收')
    assert.equal(taskProgress(published.item), '待验收')
    assert.equal(accepted.item.nextAction, undefined)
  })
})

describe('任务进展与时限', () => {
  const now = Date.parse('2026-12-18T08:00:00Z')
  const working = taskDetail({
    id: uuid(10), status: 'IN_PROGRESS', myRole: 'PROVIDER', requesterId: uuid(2), providerId: uuid(3), providerName: '梁帆',
    createdAt: '2026-12-17T08:00:00', deadline: '2026-12-18T10:00:00', acceptedAt: '2026-12-17T09:00:00',
    deliveryDeadline: '2026-12-18T15:00:00', cancellationAt: '2026-12-19T15:00:00'
  })
  const proof: Schema<'CompletionProofView'> = {
    id: uuid(9), taskId: uuid(10), submitterId: uuid(3), submittedAt: '2026-12-18T16:00:00', description: '材料已送达',
    rejectedAt: null, rejectReason: null, deliveryDeadline: working.deliveryDeadline
  }
  const rejected = { proof: { ...proof, rejectedAt: '2026-12-18T16:30:00', rejectReason: '需要补图' }, attachments: [] }
  const checking = {
    ...working, status: 'PENDING_CONFIRMATION', myRole: 'REQUESTER', autoConfirmAt: '2026-12-20T16:00:00',
    submissions: [{ proof, attachments: [] }]
  } satisfies Schema<'TaskDetailView'>

  it('只有待办提供主要动作，发布和接单记录保留任务状态与对方身份', () => {
    const published = recordItem(checking, 'REQUESTER')
    const accepted = recordItem({ ...checking, requesterName: '陈月' }, 'PROVIDER')
    assert.equal(published.nextAction, undefined)
    assert.equal(taskProgress(published), '待验收')
    assert.equal(taskPeer(published), '接单人 梁帆')
    assert.equal(taskPeer(accepted), '发布人 陈月')
    const pending = { ...published, nextAction: 'CONFIRM' as const, dueAt: checking.autoConfirmAt }
    assert.equal(taskProgress(pending), '待我验收')
    assert.match(taskSchedule(pending).deadline ?? '', /16:00 自动验收/)
    assert.equal(taskProgress({ ...published, nextAction: 'SELECT_PROVIDER', candidateCount: 2 }), '待我选人')
    assert.equal(recordItem({ ...working, candidateCount: 2, status: 'OPEN' }, 'REQUESTER').nextAction, undefined)
  })

  it('答复解除申请仍保留交付入口、补交期限和自动取消时间', context => {
    context.mock.method(Date, 'now', () => now)
    const pending: Schema<'TaskOverviewItem'> = {
      taskId: working.id, title: working.title, taskStatus: 'IN_PROGRESS', myRole: 'PROVIDER',
      peerId: uuid(2), peerName: working.requesterName, candidateCount: 0, updatedAt: working.updatedAt,
      deadline: working.deadline, rewardType: working.rewardType, rewardAmount: null, rewardDescription: null,
      submittedAt: null, cancellationAt: null, negotiationId: uuid(5), proofId: null,
      nextAction: 'RESPOND', dueAt: '2026-12-18T21:35:00',
      deliveryDeadline: '2026-12-19T10:00:00'
    }
    assert.match(taskSchedule(pending).deadline ?? '', /21:35 前答复/)
    assert.match(taskSchedule(pending).context ?? '', /10:00 前交付/)
    const overdue = taskSchedule({ ...pending, deliveryDeadline: working.deliveryDeadline, cancellationAt: working.cancellationAt })
    assert.match(overdue.context ?? '', /15:00 自动取消/)
    const revision = { ...working, submissions: [rejected] }
    const request: Schema<'TaskDetailView'> = { ...revision, negotiations: [{
      id: uuid(5), status: 'PENDING', initiatorId: uuid(2), expiresAt: pending.dueAt, reason: '行程变更',
      createdAt: '2026-12-18T12:00:00', expiryReason: null, handledAt: null, handlerId: null, rejectionReason: null
    }] }
    assert.equal(collaborationStage(request, uuid(3), now), '待处理取消申请')
    assert.equal(collaborationStage(request, uuid(2), now), '等待对方答复')
    assert.ok(taskActions(request, now).submit)
    assert.ok(!taskActions(request, now).extend)
    assert.ok(taskActions({ ...request, myRole: 'REQUESTER' }, now).extend)
    const later = Date.parse('2026-12-18T22:00:00+08:00')
    assert.equal(pendingRelease(request, later), undefined)
    assert.equal(collaborationStage(request, uuid(3), later), '待我补交')
    assert.match(collaborationDeadline(request, uuid(3), later) ?? '', /15:00 自动取消/)
    assert.match(releaseEffect({ rewardType: 'ONLINE', rewardAmount: null, myRole: 'PROVIDER' }), /任务将取消.*退回/)
    assert.equal(releaseEffect(working), '任务将取消，双方不能互评。')
  })

  it('交付逾期满 24 小时即关闭交付、延期、解除和争议入口', () => {
    const cutoff = Date.parse('2026-12-19T15:00:00+08:00')
    assert.ok(taskActions(working, cutoff - 1).submit)
    assert.ok(!taskActions(working, cutoff).submit)
    assert.ok(!taskActions(working, cutoff).negotiate)
    assert.ok(!taskActions(working, cutoff).dispute)
    assert.ok(!taskActions({ ...working, myRole: 'REQUESTER' }, cutoff).extend)
    assert.equal(collaborationStage(working, uuid(3), cutoff), '正在取消')
    assert.equal(collaborationStage({ ...working, status: 'CANCELLED', cancellationReason: 'DELIVERY_TIMEOUT' }, uuid(3), cutoff), '超时取消')
  })

  it('验收以服务端自动验收时点为界，争议期间停止交付与结算', context => {
    context.mock.method(Date, 'now', () => now)
    const cutoff = Date.parse('2026-12-20T16:00:00+08:00')
    assert.ok(taskActions(checking, cutoff - 1).confirm)
    assert.ok(!taskActions(checking, cutoff).confirm)
    assert.ok(!taskActions({ ...checking, myRole: 'PROVIDER' }, now).confirm)
    assert.ok(taskActions({ ...checking, myRole: 'PROVIDER' }, now).dispute)
    assert.equal(collaborationStage(checking, uuid(2), now), '待我验收')
    assert.match(collaborationDeadline(checking, uuid(2), now) ?? '', /12\/20 16:00 自动验收/)
    const disputed = { ...checking, status: 'DISPUTED' as const }
    assert.equal(collaborationStage(disputed, uuid(2), now), '平台处理中')
    assert.ok(!Object.values(taskActions(disputed, now)).some(Boolean))
    assert.equal(collaborationDeadline(disputed), undefined)
  })

  it('平台介入只提示当前阶段和报酬方式实际涉及的暂停事项', () => {
    assert.equal(disputePause({ ...working, rewardType: 'FREE' }), '处理期间，任务不会自动取消。')
    assert.equal(disputePause({ ...checking, rewardType: 'ONLINE' }), '处理期间暂停自动验收和积分结算。')
    assert.equal(disputePause({ ...checking, status: 'DISPUTED', rewardType: 'OFFLINE' }), '处理期间，任务不会自动验收。')
    assert.equal(disputePause({ ...working, status: 'DISPUTED', rewardType: 'ONLINE',
      submissions: [rejected] }), '处理期间暂停自动取消和积分结算。')
  })

  it('任务备注只给发布人和已接单的同学查看，取消后仅发布人可查', () => {
    const task = { ...working, routeHint: '到资料室报交换摊' }
    assert.equal(taskRemark(task), task.routeHint)
    assert.equal(taskRemark({ ...task, status: 'COMPLETED' }), task.routeHint)
    assert.equal(taskRemark({ ...task, myRole: null }), undefined)
    assert.equal(taskRemark({ ...task, providerId: null }), undefined)
    assert.equal(taskRemark({ ...task, status: 'CANCELLED' }), undefined)
    assert.equal(taskRemark({ ...task, status: 'CANCELLED', myRole: 'REQUESTER' }), task.routeHint)
  })

  it('任务结果只说明已结算或已退回的积分，只有完成任务的双方可评价', () => {
    const task = { ...checking, rewardType: 'ONLINE' as const, rewardAmount: 12, status: 'COMPLETED' as const }
    assert.equal(settlementNote(task), undefined)
    assert.equal(releaseEffect(task), '任务将取消，12 积分退回给你，双方不能互评。')
    assert.equal(releaseEffect({ ...task, myRole: 'PROVIDER' }), '任务将取消，12 积分退回给发布人，双方不能互评。')
    assert.equal(settlementNote({ ...task, escrowStatus: 'FROZEN' }), undefined)
    assert.equal(settlementNote({ ...task, escrowStatus: 'FROZEN', myRole: 'PROVIDER' }), undefined)
    assert.equal(settlementNote({ ...task, escrowStatus: 'SETTLED' }), '已向接单人支付 12 积分')
    assert.equal(settlementNote({ ...task, escrowStatus: 'SETTLED', myRole: 'PROVIDER' }), '已收到 12 积分')
    assert.equal(settlementNote({ ...task, status: 'CANCELLED', escrowStatus: 'REFUNDED' }), '12 积分已退回你的账户')
    assert.equal(settlementNote({ ...task, escrowStatus: 'REFUNDED', myRole: 'PROVIDER' }), '12 积分已退回发布人')
    assert.equal(settlementNote({ ...task, rewardType: 'OFFLINE' }), undefined)
    assert.ok(taskActions(task).review)
    assert.equal(collaborationPeer(task)?.id, uuid(3))
    assert.ok(!taskActions({ ...task, status: 'CANCELLED' }).review)
    assert.ok(!taskActions({ ...task, myRole: null }).review)
    assert.equal(collaborationPeer({ ...task, myRole: null }), undefined)
  })

  it('列表、评价与通知使用任务编号，按申请、凭证或解除申请定位', () => {
    const inline = { name: 'my-tasks', query: { tab: 'accepted', page: '2', expandedTask: uuid(12) }, params: {} }
    const page = { name: 'task-detail', query: {}, params: { taskId: uuid(12) } }
    for (const route of [inline, page, { ...page, name: 'task-candidates' }]) {
      assert.ok(isCollaborationLocation(route, uuid(12)))
      assert.ok(!isCollaborationLocation(route, uuid(7)))
      assert.ok(!isCollaborationLocation(route, undefined))
    }
    const notice: Schema<'NotificationView'> = {
      id: uuid(1), relatedType: 'TASK', relatedId: uuid(12), type: 'DIRECT_ACCEPTED', title: '任务已接单', content: '请查看任务',
      createdAt: '2026-12-18T10:00:00', readAt: null, subjectTitle: null, actor: null, reply: null,
      proofId: null, applicationId: null, negotiationId: null, targetUnavailable: false
    }
    assert.deepEqual(taskNoticeDestination({ ...notice, type: 'APPLICATION_CREATED', applicationId: uuid(32),
      actor: { id: uuid(9), avatarUrl: null, nickname: '梁帆', canFollow: true, following: false, followsYou: false } }),
      { name: 'task-candidates', params: { taskId: uuid(12) }, query: { application: uuid(32) } })
    assert.deepEqual(taskNoticeDestination({ ...notice, type: 'APPLICATION_REJECTED' }), taskDestination(uuid(12)))
    for (const [event, query] of [
      [{ proofId: uuid(45) }, { proof: uuid(45), negotiation: undefined, focus: undefined }],
      [{ negotiationId: uuid(30) }, { proof: undefined, negotiation: uuid(30), focus: undefined }],
      [{ type: 'REVIEW_RECEIVED' }, { proof: undefined, negotiation: undefined, focus: 'reviews' }]
    ] as const) {
      assert.deepEqual(taskNoticeDestination({ ...notice, ...event }), {
        ...taskDestination(uuid(12)), query
      })
    }
    assert.equal(taskNoticeDestination({ ...notice, targetUnavailable: true }), undefined)
  })
})

describe('任务 HTTP 请求', () => {
  it('草稿分页按编辑时间查询，保存、发布和删除使用用户所见的版本', async context => {
    const requests: unknown[] = []
    const adapter = http.defaults.adapter
    context.after(() => { http.defaults.adapter = adapter })
    http.defaults.adapter = async config => {
      requests.push([config.method, http.getUri(config)])
      return { config, data: { code: 'SUCCESS', data: { id: uuid(7), draftVersion: 4 } }, status: 200, statusText: '200', headers: {} }
    }
    await pageTaskDrafts({ page: 2, size: 12, sortBy: 'OLDEST' })
    const saved = await updateTaskDraft(uuid(7), 3, toDraftRequest(baseDraft))
    await publishTaskDraft(uuid(7), saved.draftVersion, toCreateTaskRequest(baseDraft)!)
    await deleteTaskDraft(uuid(9), 2)
    assert.deepEqual(requests, [
      ['get', '/api/v1/task-drafts/page?page=2&size=12&sortBy=OLDEST'],
      ['put', `/api/v1/task-drafts/${uuid(7)}?draftVersion=3`],
      ['post', `/api/v1/task-drafts/${uuid(7)}/publish?draftVersion=4`],
      ['delete', `/api/v1/task-drafts/${uuid(9)}?draftVersion=2`]
    ])
  })

  it('按任务编号读取和写入，发送所见的约定版本与凭证编号', async context => {
    const requests: unknown[] = []
    const adapter = http.defaults.adapter
    context.after(() => { http.defaults.adapter = adapter })
    http.defaults.adapter = async config => {
      requests.push([config.method, http.getUri(config), config.data && JSON.parse(config.data)])
      return { config, data: { code: 'SUCCESS', data: {} }, status: 200, statusText: '200', headers: {} }
    }
    const terms = { ...toCreateTaskRequest(baseDraft)!, termsVersion: 4 }
    await listPendingTasks({ page: 1, size: 12 })
    await listMyTasks({ role: 'PROVIDER', status: 'DISPUTED', sortBy: 'OLDEST' })
    await getTaskDetail(uuid(10))
    await editTask(uuid(10), terms)
    await acceptDirect(uuid(10), { termsVersion: 4 })
    await createApplication(uuid(10), { termsVersion: 4, message: '我可以' })
    await acceptApplication(uuid(10), uuid(31), { termsVersion: 4 })
    await extendTask(uuid(10), { deliveryDeadline: terms.deliveryDeadline })
    await proposeNegotiation(uuid(10), { reason: '协商解除' })
    await handleNegotiation(uuid(10), uuid(77), { action: 'REJECT', rejectionReason: '仍可继续' })
    await submitCompletion(uuid(10), { description: '已送到' })
    await rejectCompletion(uuid(10), { proofId: uuid(6), reason: '请补图' })
    await confirmCompletion(uuid(10), { proofId: uuid(8) })
    await openDispute(uuid(11), { reason: '交接数量不符' })
    await listReviews(uuid(10))
    await createReview(uuid(10), { rating: 5 })
    const url = `/api/v1/tasks/${uuid(10)}`
    assert.deepEqual(requests, [
      ['get', '/api/v1/users/me/tasks/pending?page=1&size=12', undefined],
      ['get', '/api/v1/users/me/tasks?role=PROVIDER&status=DISPUTED&sortBy=OLDEST', undefined],
      ['get', url, undefined],
      ['put', url, JSON.parse(JSON.stringify(terms))],
      ['post', url + '/accept', { termsVersion: 4 }],
      ['post', url + '/applications', { termsVersion: 4, message: '我可以' }],
      ['post', url + `/applications/${uuid(31)}/accept`, { termsVersion: 4 }],
      ['post', url + '/extend', { deliveryDeadline: terms.deliveryDeadline }],
      ['post', url + '/negotiations', { reason: '协商解除' }],
      ['post', url + `/negotiations/${uuid(77)}/decision`, { action: 'REJECT', rejectionReason: '仍可继续' }],
      ['post', url + '/completion', { description: '已送到' }],
      ['post', url + '/completion/reject', { proofId: uuid(6), reason: '请补图' }],
      ['post', url + '/completion/confirm', { proofId: uuid(8) }],
      ['post', `/api/v1/tasks/${uuid(11)}/disputes`, { reason: '交接数量不符' }],
      ['get', url + '/reviews', undefined],
      ['post', url + '/reviews', { rating: 5 }]
    ])
  })
})
