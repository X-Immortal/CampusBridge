import { uuid } from './uuid'
import * as sample from './fixtures'
import test from 'node:test'
import assert from 'node:assert/strict'
import type { TaskDetailView, TaskDraftView } from '../../entry/src/main/ets/business/api'
import type { Services } from '../../entry/src/main/ets/business/session'
import type { Approval, ThreadDetail } from '../../entry/src/main/ets/agent/assistantApi'
import { confirmLabel, matches, proposal, receipt, reviewRows, sameProposal } from '../../entry/src/main/ets/agent/approval'
import { inspectApproval } from '../../entry/src/main/ets/agent/inspection'

const now = Date.parse('2026-12-18T08:00:00+08:00')
const end = '2026-12-19T20:00:00'
const later = '2026-12-20T20:00:00'
const update = '2026-12-18T07:30:00'
const terms = {
  category: 'TUTORING', matchingMode: 'APPLICATION', title: '打印复习笔记', campus: '仙林',
  description: '把笔记整理后双面打印', completionStandard: '正反面清晰', location: '图书馆',
  deadline: end, deliveryDeadline: later, requiresProof: false, rewardType: 'ONLINE', rewardAmount: 12
} as const
const saved = { ...sample.taskDraft, ...terms, id: uuid(8), requesterId: uuid(1), draftVersion: 2, updatedAt: update, routeHint: '私密交付提示' }
const open: TaskDetailView = { ...sample.taskDetail, ...terms, id: uuid(3), termsVersion: 4, requesterId: uuid(1), status: 'OPEN', candidateCount: 1 }
const task: TaskDetailView = { ...open, myRole: 'REQUESTER', providerId: uuid(7), status: 'IN_PROGRESS', cancellationAt: later }
const applicant = { applicationId: uuid(6), applicantId: uuid(7), nickname: '同学甲', message: '晚上有空' }

function approval(actionName: string, summary: Record<string, unknown>): Approval {
  return { approvalId: 'a', actionName, summary, riskSummary: '核对后继续' }
}

function api(current: TaskDetailView = task, draft: TaskDraftView = saved, applicationId = uuid(6)) {
  const reply = (data: unknown) => Promise.resolve({ data: { data } })
  return {
    tasks: { getTaskDetail: () => reply(current), getTaskDraft: () => reply(draft) },
    applications: {
      listApplications: () => reply([{ ...applicant, status: 'PENDING', applicationId }]),
      pageMyApplications: () => reply({ items: [{ task: open,
        application: { id: applicationId, taskId: uuid(3), applicantId: uuid(7), message: '留言', status: 'PENDING' } }], total: 1 })
    },
    points: { account: () => reply({ balance: 20 }) },
    reviews: { listReviews: () => reply([{ reviewerId: uuid(1) }]) },
    disputes: { detail: () => reply({ dispute: { taskId: uuid(3) } }) },
    posts: { getPostDetail: () => reply({ post: { id: uuid(8), status: 'CLOSED' } }) }
  } as unknown as Services
}

const locked = approval('publish_task', {
  ...terms, draftId: uuid(8), draftVersion: 2, draftUpdatedAt: update, routeHintAvailable: true
})

test('中断、审批、卡片和锁定内容必须同时吻合，普通提问或同名旧卡无权确认', () => {
  const pendingInterrupt = { interruptId: 'i', reason: 'tool_approval', surfaceId: 'panel_a', approvalId: 'a' } as const
  const detail = { pendingApproval: locked, pendingInterrupt } as unknown as ThreadDetail
  const value = proposal(detail)!
  assert.ok(matches(value, 'panel_a', 'i', 'a'))
  assert.ok(!matches(value, 'panel_a', 'old', 'a'))
  assert.ok(!matches(value, 'copy', 'i', 'a'))
  assert.ok(sameProposal(value, proposal(detail)))
  assert.ok(!sameProposal(value, { ...value, approval: { ...locked, summary: { ...locked.summary, rewardAmount: 99 } } }))
  assert.ok(!proposal({ ...detail, pendingInterrupt: null }))
  assert.ok(!proposal({ ...detail, pendingInterrupt: { ...pendingInterrupt, message: '', reason: 'ask_user' } }))
  assert.ok(!proposal({ ...detail, pendingApproval: { ...locked, approvalId: 'other' } }))
  assert.equal(confirmLabel(locked), '确认发布')
})

test('写入结果仅使用本轮对应工具的成功返回，错误或其他任务不能产生已办提示', () => {
  const response = JSON.stringify({ id: uuid(21), status: 'PENDING_REVIEW', rewardType: 'ONLINE', rewardAmount: 12 })
  assert.deepEqual(receipt(locked, 'publish_task', response),
    { text: '待审核 · 已冻结 12 积分', label: '查看任务', target: { taskId: uuid(21) } })
  assert.equal(receipt(locked, 'get_task_detail', response), undefined)
  assert.equal(receipt(locked, 'publish_task', '{"code":"WRITE_ALREADY_ATTEMPTED"}'), undefined)
  const picked = approval('select_task_applicant', { applicationId: uuid(6), taskId: uuid(9) })
  assert.equal(receipt(picked, 'select_task_applicant', JSON.stringify({ id: uuid(6), status: 'ACCEPTED', taskId: uuid(10) })), undefined)
  assert.equal(receipt(picked, 'select_task_applicant', JSON.stringify({ id: uuid(6), status: 'ACCEPTED', taskId: uuid(9) }))?.target.taskId, uuid(9))
})

test('核对发布时拒绝换稿、版本变更、内容不一致或过期，锁定摘要不展示私密备注', async () => {
  assert.equal((await inspectApproval(api(), locked, uuid(1), now)).stale, '')
  for (const change of [{ draftVersion: 3 }, { id: uuid(99) }, { title: '新标题' }, { rewardAmount: 60 }, { routeHint: '' }]) {
    assert.ok((await inspectApproval(api(task, { ...saved, ...change }), locked, uuid(1), now)).stale)
  }
  assert.ok((await inspectApproval(api(), locked, uuid(1), now + 3 * 86400000)).stale)
  const lines = reviewRows({ ...locked, summary: { ...locked.summary, routeHint: '门牌', proofUrl: 'file.png' } })
  assert.ok(lines.some(line => line.value === terms.completionStandard))
  assert.doesNotMatch(JSON.stringify(lines), /门牌|file.png/)
})

test('选人及撤回只针对原申请，撤回后同一人重新申请也不能沿用旧确认', async () => {
  const select = approval('select_task_applicant', { ...terms, taskId: uuid(3), termsVersion: 4, ...applicant })
  const withdraw = approval('withdraw_task_application', { applicationId: uuid(6) })
  assert.equal((await inspectApproval(api(open), select, uuid(1), now)).stale, '')
  assert.equal((await inspectApproval(api(open), withdraw, uuid(7), now)).target.taskId, uuid(3))
  assert.ok((await inspectApproval(api(open, saved, uuid(12)), select, uuid(1), now)).stale)
  assert.ok((await inspectApproval(api(open, saved, uuid(12)), withdraw, uuid(7), now)).stale)
  assert.ok((await inspectApproval(api({ ...open, termsVersion: 5 }), select, uuid(1), now)).stale)
  assert.ok((await inspectApproval(api(open), select, uuid(7), now)).stale)
})

test('验收须匹配原凭证和图片数量，已验收、退回、补交后面板均失效', async () => {
  const proof = { ...sample.completionProof, id: uuid(17), taskId: uuid(3), description: '打印好了', submittedAt: update, deliveryDeadline: later }
  const current: TaskDetailView = { ...task, status: 'PENDING_CONFIRMATION', autoConfirmAt: later,
    submissions: [{ proof, attachments: [{ ...sample.file, id: uuid(9) }] }] }
  const review = approval('handle_completion_proof', { ...proof, proofId: uuid(17), attachmentCount: 1,
    action: 'confirm', title: task.title, rewardType: 'ONLINE', rewardAmount: 12 })
  assert.equal((await inspectApproval(api(current), review, uuid(1), now)).stale, '')
  assert.equal(confirmLabel(review), '确认验收')
  for (const submissions of [[{ proof: { ...proof, id: uuid(18) }, attachments: [{ ...sample.file, id: uuid(9) }] }], [{ proof, attachments: [] }]]) {
    assert.ok((await inspectApproval(api({ ...current, submissions }), review, uuid(1), now)).stale)
  }
  assert.match((await inspectApproval(api(), review, uuid(1), now)).stale, /退回/)
  assert.match((await inspectApproval(api({ ...current, status: 'COMPLETED' }), review, uuid(1), now)).stale, /已验收/)
  assert.ok((await inspectApproval(api(current), review, uuid(7), now)).stale)
})

test('延期、解除、争议、评价及社区回复均核对实际状态', async () => {
  const extend = approval('extend_task_deadline', { taskId: uuid(3), originalDeadline: later, deliveryDeadline: '2026-12-22T12:00:00' })
  assert.equal((await inspectApproval(api(), extend, uuid(1), now)).stale, '')
  assert.ok((await inspectApproval(api({ ...task, deliveryDeadline: end }), extend, uuid(1), now)).stale)
  const request = { ...sample.negotiation, id: uuid(7), initiatorId: uuid(7), reason: '临时有事', expiresAt: later, status: 'PENDING' as const }
  const decision = approval('handle_task_release', { ...request, taskId: uuid(3), action: 'ACCEPT', negotiationId: uuid(7), deliveryDeadline: later })
  assert.equal((await inspectApproval(api({ ...task, negotiations: [request] }), decision, uuid(1), now)).stale, '')
  assert.ok((await inspectApproval(api({ ...task, negotiations: [{ ...request, id: uuid(8) }] }), decision, uuid(1), now)).stale)
  const disputed = api({ ...task, status: 'DISPUTED', dispute: { ...sample.taskDispute, id: uuid(4), status: 'OPEN' } })
  const evidence = approval('manage_task_dispute', { mode: 'add_evidence', disputeId: uuid(4), text: '新说明' })
  assert.equal((await inspectApproval(disputed, evidence, uuid(1), now)).stale, '')
  const review = approval('submit_fulfillment_review', { taskId: uuid(3), rating: 5 })
  assert.ok((await inspectApproval(api({ ...task, status: 'COMPLETED' }), review, uuid(1), now)).stale)
  const reply = approval('publish_community_post', { postId: uuid(8), mode: 'reply', content: '已收到' })
  assert.ok((await inspectApproval(api(), reply, uuid(1), now)).stale)
  assert.ok((await inspectApproval(api(), approval('unknown', { taskId: uuid(3) }), uuid(1), now)).stale)
})
