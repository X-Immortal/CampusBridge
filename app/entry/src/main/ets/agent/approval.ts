import { category, clock, mode, reward, taskState } from '../business/format'
import { Operation } from '../tasks/workflow'
import type { Approval, ThreadDetail } from './assistantApi'
import { fields, identifier, positiveInteger } from './cards'

export interface Proposal {
  interruptId: string
  reason: string
  surfaceId: string
  approval: Approval
}

export interface ReviewRow {
  label: string
  value: string
}

export interface ReviewTarget {
  taskId?: string
  draftId?: string
  applicationId?: string
  proofId?: string
  negotiationId?: string
  postId?: string
  replyId?: string
}

export function proposal(detail: ThreadDetail): Proposal | undefined {
  const pending = detail.pendingInterrupt
  const approval = detail.pendingApproval
  if (!pending?.interruptId || pending.reason === 'ask_user' || !approval?.approvalId ||
    !approval.summary || pending.approvalId !== approval.approvalId ||
    pending.surfaceId !== 'panel_' + approval.approvalId) return
  return { interruptId: pending.interruptId, reason: pending.reason, surfaceId: pending.surfaceId, approval }
}

export function matches(value: Proposal | undefined, surface: string, interrupt?: string, id?: string): boolean {
  return !!value && value.surfaceId === surface && value.interruptId === interrupt && value.approval.approvalId === id
}

export function sameProposal(value: Proposal, latest?: Proposal): boolean {
  if (!latest || !matches(latest, value.surfaceId, value.interruptId, value.approval.approvalId)) return false
  const a = value.approval
  const b = latest.approval
  return value.reason === latest.reason && a.actionName === b.actionName && a.riskSummary === b.riskSummary &&
    Object.keys(a.summary).length === Object.keys(b.summary).length &&
    Object.keys(a.summary).every(k => JSON.stringify(a.summary[k]) === JSON.stringify(b.summary[k]))
}

export function reviewTarget(value: Approval): ReviewTarget {
  const data = value.summary
  return {
    taskId: identifier(data.taskId), draftId: identifier(data.draftId), applicationId: identifier(data.applicationId),
    negotiationId: identifier(data.negotiationId), proofId: identifier(data.proofId),
    postId: identifier(data.postId), replyId: identifier(data.parentReplyId)
  }
}

export function fulfillmentOp(value: Approval): Operation | undefined {
  const { action, mode } = value.summary
  switch (value.actionName) {
    case 'extend_task_deadline': return Operation.Extend
    case 'request_task_release': return Operation.Release
    case 'handle_task_release':
      if (action === 'ACCEPT') return Operation.Agree
      if (action === 'REJECT') return Operation.Decline
      if (action === 'WITHDRAW') return Operation.Withdraw
      return
    case 'submit_completion_proof': return Operation.Deliver
    case 'handle_completion_proof':
      if (action === 'confirm') return Operation.Confirm
      if (action === 'reject') return Operation.Reject
      return
    case 'manage_task_dispute':
      if (mode === 'open') return Operation.Dispute
      if (mode === 'add_evidence') return Operation.Evidence
      return
    case 'submit_fulfillment_review': return Operation.Review
  }
}

const titles: Record<string, string> = {
  publish_task: '发布任务', delete_task_draft: '删除草稿', edit_task: '修改任务', cancel_task: '取消招募',
  accept_task_directly: '直接接单', submit_task_application: '申请接单',
  select_task_applicant: '选定接单人', withdraw_task_application: '撤回接单申请'
}

export function reviewTitle(value: Approval): string {
  if (value.actionName === 'publish_community_post') {
    if (value.summary.mode === 'post') return '发布帖子'
    if (value.summary.mode === 'reply') return value.summary.parentReplyId ? '回复评论' : '评论帖子'
    return ''
  }
  return fulfillmentOp(value) ?? (Object.keys(titles).includes(value.actionName) ? titles[value.actionName] : '')
}

const labels: Record<string, string> = {
  publish_task: '确认发布', delete_task_draft: '确认删除', edit_task: '确认修改', cancel_task: '确认取消招募',
  accept_task_directly: '确认接单', submit_task_application: '确认申请', select_task_applicant: '确认选人',
  withdraw_task_application: '确认撤回', submit_completion_proof: '确认提交', submit_fulfillment_review: '确认评价',
  extend_task_deadline: '确认延期'
}

export function confirmLabel(value: Approval): string {
  if (Object.keys(labels).includes(value.actionName)) return labels[value.actionName]
  if (value.actionName === 'publish_community_post') return value.summary.mode === 'post' ? '确认发布' : '确认发送'
  const op = fulfillmentOp(value)
  if (op === Operation.Confirm) return '确认验收'
  if (op === Operation.Reject) return '确认退回'
  if (op === Operation.Release) return '确认申请取消'
  if (op === Operation.Dispute || op === Operation.Evidence) return '确认提交'
  return '确认' + reviewTitle(value)
}

export interface Receipt {
  text: string
  label: string
  target: ReviewTarget
}

export function receipt(value: Approval, tool: string, content: string): Receipt | undefined {
  if (tool !== value.actionName) return
  const result = fields(content)
  if (result.code || result.error) return
  const id = identifier(result.id)
  const taskId = identifier(result.taskId)
  if (tool === 'publish_task' && id && (result.status === 'OPEN' || result.status === 'PENDING_REVIEW')) {
    const amount = positiveInteger(result.rewardAmount)
    const payment = result.rewardType === 'ONLINE' && amount ? ' · 已冻结 ' + amount + ' 积分' : ''
    return { text: taskState(result.status) + payment, label: '查看任务', target: { taskId: id } }
  }
  if (tool === 'publish_community_post' && id) {
    if (value.summary.mode === 'post' && (result.status === 'PUBLISHED' || result.status === 'PENDING_REVIEW')) {
      return { text: result.status === 'PUBLISHED' ? '帖子已发布' : '帖子待审核', label: '查看帖子', target: { postId: id } }
    }
    const postId = identifier(result.postId)
    if (value.summary.mode === 'reply' && postId && postId === value.summary.postId) {
      return { text: '回复已提交', label: '查看回复', target: { postId, replyId: id } }
    }
  }
  if (!taskId || taskId !== value.summary.taskId) return
  if ((tool === 'select_task_applicant' && id && id === value.summary.applicationId && result.status === 'ACCEPTED') ||
    (tool === 'accept_task_directly' && result.status === 'IN_PROGRESS')) {
    return { text: '任务已开始', label: '查看履约详情', target: { taskId } }
  }
  if (tool === 'handle_completion_proof' && result.action === value.summary.action) {
    return { text: result.action === 'confirm' ? '已验收' : '已退回补交', label: '查看履约详情', target: { taskId } }
  }
}

export function word(value: unknown): string {
  return typeof value === 'string' ? value : ''
}

// 逐项展示服务端锁定的提交值。实时读取的任务仅用于核对，不替换原提议。
export function reviewRows(value: Approval): ReviewRow[] {
  const data = value.summary
  const rows: ReviewRow[] = []
  function put(label: string, raw: unknown): void {
    const text = word(raw)
    if (text) rows.push({ label, value: text })
  }
  const proof = value.actionName === 'submit_completion_proof' || value.actionName === 'handle_completion_proof'
  put(value.actionName === 'publish_community_post' ? '标题' : '任务', data.title)
  put('申请人', data.nickname)
  put('申请留言', data.message)
  if (data.status) put('任务状态', taskState(word(data.status)))
  if (typeof data.candidateCount === 'number') put('有效申请', data.candidateCount + ' 份')
  put('任务类型', category(word(data.category)))
  if (data.matchingMode) put('接单方式', mode(word(data.matchingMode)))
  put('任务说明', proof ? '' : data.description)
  put('验收要求', data.completionStandard)
  if (typeof data.requiresProof === 'boolean') put('交付图片', data.requiresProof ? '建议附图' : '按需附图')
  put('任务地点', [word(data.campus), word(data.location), word(data.deliveryLocation)].filter(Boolean).join(' · '))
  if (data.routeHintAvailable) put('私密备注', '请在原生页面核对')
  put('招募截止', clock(word(data.deadline)))
  put('原交付截止', clock(word(data.originalDeadline)))
  put(data.originalDeadline ? '新交付截止' : '交付截止', clock(word(data.deliveryDeadline)))
  if (data.rewardType) {
    const amount = positiveInteger(data.rewardAmount)
    put('任务报酬', reward(word(data.rewardType), amount) +
      (amount && data.rewardType === 'ONLINE' ? '（' + amount + ' 积分）' : ''))
  }
  put('报酬说明', data.rewardDescription)
  if (data.prefillNewDraft) put('另存草稿', '取消后另存一份新草稿')
  if (proof) put('完成说明', data.description)
  put('提交时间', clock(word(data.submittedAt)))
  if (positiveInteger(data.attachmentCount)) put('凭证图片', data.attachmentCount + ' 张，在履约详情中查看')
  put(proof ? '退回原因' : '取消原因', data.reason)
  put('答复截止', clock(word(data.expiresAt)))
  put('拒绝理由', data.rejectionReason)
  put(data.mode === 'add_evidence' ? '补充材料' : '介入原因', data.text)
  if (positiveInteger(data.rating)) put('我的评分', data.rating + ' 星')
  put('评语', data.comment)
  put(data.mode === 'post' ? '正文' : '回复内容', data.content)
  if (Array.isArray(data.tags)) put('话题', data.tags.map((name: unknown) => '#' + word(name)).join('  '))
  return rows
}
