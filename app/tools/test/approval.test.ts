import { toolResult } from '../../entry/src/main/ets/agent/results'
import * as sample from './fixtures'
import test from 'node:test'
import assert from 'node:assert/strict'
import type { TaskDetailView, TaskDraftView } from '../../entry/src/main/ets/business/api'
import type { Services } from '../../entry/src/main/ets/business/session'
import type { Approval, ThreadDetail } from '../../entry/src/main/ets/agent/assistantApi'
import { confirmLabel, proposal, reviewRows, sameProposal } from '../../entry/src/main/ets/agent/approval'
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
const saved = { ...sample.taskDraft, ...terms, id: 8, requesterId: 1, draftVersion: 2, updatedAt: update, routeHint: '私密交付提示' }
const open: TaskDetailView = { ...sample.taskDetail, ...terms, id: 3, termsVersion: 4, requesterId: 1, status: 'OPEN', candidateCount: 1 }
const task: TaskDetailView = { ...open, myRole: 'REQUESTER', providerId: 7, status: 'IN_PROGRESS', cancellationAt: later }
const applicant = { applicationId: 6, applicantId: 7, nickname: '同学甲', message: '晚上有空' }

function approval(actionName: string, summary: Record<string, unknown>): Approval {
  return { toolCallId: 'a', actionTitle: '发布任务', actionName, summary, riskSummary: '核对后继续' }
}

function api(current: TaskDetailView = task, draft: TaskDraftView = saved, applicationId = 6) {
  const reply = (data: unknown) => Promise.resolve({ data: { data } })
  return {
    tasks: { getTaskDetail: () => reply(current), getTaskDraft: () => reply(draft) },
    applications: {
      listApplications: () => reply([{ ...applicant, status: 'PENDING', applicationId }]),
      pageMyApplications: () => reply({ items: [{ task: open,
        application: { id: applicationId, taskId: 3, applicantId: 7, message: '留言', status: 'PENDING' } }], total: 1 })
    },
    points: { account: () => reply({ balance: 20 }) },
    reviews: { listReviews: () => reply([{ reviewerId: 1 }]) },
    disputes: { detail: () => reply({ dispute: { taskId: 3 } }) },
    posts: { getPostDetail: () => reply({ post: { id: 8, status: 'CLOSED' } }) }
  } as unknown as Services
}

const locked = approval('publish_task_draft', {
  ...terms, draftId: 8, draftVersion: 2
})

test('审批核对中断、工具调用和原始参数，普通提问不能确认操作', () => {
  const item = { interruptId: 'i', reason: 'tool_approval', message: '', approval: locked } as const
  const detail = { pendingInterrupts: [item] } as unknown as ThreadDetail
  const value = proposal(detail, 'i')!
  assert.ok(sameProposal(value, proposal(detail, 'i')))
  assert.ok(!sameProposal(value, { ...value, approval: { ...locked, summary: { ...locked.summary, rewardAmount: 99 } } }))
  assert.ok(!proposal(detail, 'old'))
  assert.ok(!proposal({ ...detail, pendingInterrupts: [{ ...item, reason: 'ask_user' }] }, 'i'))
  assert.ok(!sameProposal(value, { ...value, approval: { ...locked, toolCallId: 'other' } }))
  assert.equal(confirmLabel(locked), '确认发布')
})

test('使用实际回执展示发布结果，结果不明时提示先查询', () => {
  const response = JSON.stringify({ id: 21, status: 'PENDING_REVIEW', rewardType: 'ONLINE', rewardAmount: 12 })
  assert.deepEqual(toolResult(api(), 'publish_task_draft', response, false), { text: '待审核 · 已冻结 12 积分', taskId: 21 })
  assert.equal(toolResult(api(), 'publish_task', response, true).failed, true)
  assert.match(toolResult(api(), 'publish_task', '{"outcome":"unknown"}', false).text, /可能已生效/)
  assert.equal(toolResult(api(), 'select_task_applicant', '{"status":"ACCEPTED","taskId":9}', false).taskId, 9)
  assert.equal(reviewRows({ ...locked, summary: { deadline: '2027-01-01T21:00:00Z' } })
    .find(row => row.label === '招募截止')?.value, '2027-01-02 05:00')
})

test('核对发布时拒绝换稿、版本变更、或过期，确认面板展示实际提交内容', async () => {
  assert.equal((await inspectApproval(api(), locked, 1, now)).stale, '')
  for (const change of [{ draftVersion: 3 }, { id: 99 }]) {
    assert.ok((await inspectApproval(api(task, { ...saved, ...change }), locked, 1, now)).stale)
  }
  assert.ok((await inspectApproval(api(), locked, 1, now + 3 * 86400000)).stale)
  const lines = reviewRows({ ...locked, summary: { ...locked.summary, routeHint: '门牌', proofUrl: 'file.png' } })
  assert.ok(lines.some(line => line.value === terms.completionStandard))
  assert.match(JSON.stringify(lines), /门牌/)
  assert.doesNotMatch(JSON.stringify(lines), /file.png/)
  assert.equal((await inspectApproval(api(), { ...locked, summary: { ...locked.summary, rewardAmount: 15 } }, 1, now)).stale, '')
})

test('选人及撤回只针对原申请，撤回后同一人重新申请也不能沿用旧确认', async () => {
  const select = approval('select_task_applicant', { taskId: 3, termsVersion: 4, applicationId: 6 })
  const withdraw = approval('withdraw_task_application', { applicationId: 6 })
  assert.equal((await inspectApproval(api(open), select, 1, now)).stale, '')
  assert.equal((await inspectApproval(api(open), withdraw, 7, now)).target.taskId, 3)
  assert.ok((await inspectApproval(api(open, saved, 12), select, 1, now)).stale)
  assert.ok((await inspectApproval(api(open, saved, 12), withdraw, 7, now)).stale)
  assert.ok((await inspectApproval(api({ ...open, termsVersion: 5 }), select, 1, now)).stale)
  assert.ok((await inspectApproval(api(open), select, 7, now)).stale)
})

test('验收须匹配原凭证和图片数量，已验收、退回、补交后面板均失效', async () => {
  const proof = { ...sample.completionProof, id: 17, taskId: 3, description: '打印好了', submittedAt: update, deliveryDeadline: later }
  const current: TaskDetailView = { ...task, status: 'PENDING_CONFIRMATION', autoConfirmAt: later,
    submissions: [{ proof, attachments: [{ ...sample.file, id: 9 }] }] }
  const review = approval('confirm_completion', { taskId: 3, proofId: 17 })
  assert.equal((await inspectApproval(api(current), review, 1, now)).stale, '')
  assert.equal((await inspectApproval(api(current), review, 1, now)).attachmentCount, 1)
  assert.equal(confirmLabel(review), '确认验收')
  for (const submissions of [[{ proof: { ...proof, id: 18 }, attachments: [{ ...sample.file, id: 9 }] }]]) {
    assert.ok((await inspectApproval(api({ ...current, submissions }), review, 1, now)).stale)
  }
  assert.match((await inspectApproval(api(), review, 1, now)).stale, /退回/)
  assert.match((await inspectApproval(api({ ...current, status: 'COMPLETED' }), review, 1, now)).stale, /已验收/)
  assert.ok((await inspectApproval(api(current), review, 7, now)).stale)
})

test('延期、解除、争议、评价及社区回复均核对实际状态', async () => {
  const extend = approval('extend_task_deadline', { taskId: 3, deliveryDeadline: '2026-12-22T12:00:00' })
  assert.equal((await inspectApproval(api(), extend, 1, now)).stale, '')
  assert.notDeepEqual(await inspectApproval(api({ ...task, deliveryDeadline: end }), extend, 1, now), await inspectApproval(api(), extend, 1, now))
  const request = { ...sample.negotiation, id: 7, initiatorId: 7, reason: '临时有事', expiresAt: later, status: 'PENDING' as const }
  const decision = approval('handle_task_release', { taskId: 3, action: 'ACCEPT', negotiationId: 7 })
  assert.equal((await inspectApproval(api({ ...task, negotiations: [request] }), decision, 1, now)).stale, '')
  assert.ok((await inspectApproval(api({ ...task, negotiations: [{ ...request, id: 8 }] }), decision, 1, now)).stale)
  const disputed = api({ ...task, status: 'DISPUTED', dispute: { ...sample.taskDispute, id: 4, status: 'OPEN' } })
  const evidence = approval('add_dispute_evidence', { id: 4, note: '新说明' })
  assert.equal((await inspectApproval(disputed, evidence, 1, now)).stale, '')
  const review = approval('submit_fulfillment_review', { taskId: 3, rating: 5 })
  assert.ok((await inspectApproval(api({ ...task, status: 'COMPLETED' }), review, 1, now)).stale)
  const reply = approval('reply_to_post', { postId: 8, content: '已收到' })
  assert.ok((await inspectApproval(api(), reply, 1, now)).stale)
  assert.ok((await inspectApproval(api(), approval('unknown', { taskId: 3 }), 1, now)).stale)
})

test('无正文的成功回执、审核驳回、结果不明和文件错误分别展示', () => {
  const result = toolResult(api(), 'confirm_completion', '{"code":"SUCCESS"}', false, { taskId: 42 })
  assert.equal(result.text, '已验收')
  assert.equal(result.taskId, 42)
  assert.ok(!result.failed)
  assert.equal(toolResult(api(), 'publish_community_post', '{"id":3,"status":"REJECTED"}', false).text, '帖子审核驳回')
  const unknown = '{"outcome":"unknown","code":"SERVICE_UNAVAILABLE"}'
  assert.equal(toolResult(api(), 'cancel_task', unknown, true, { taskId: 9 }).taskId, 9)
  assert.equal(toolResult(api(), 'publish_task_draft', unknown, true, { draftId: 23 }).records, 'published')
  assert.equal(toolResult(api(), 'read_file', '资料已移除', true).text, '资料已移除')
})
