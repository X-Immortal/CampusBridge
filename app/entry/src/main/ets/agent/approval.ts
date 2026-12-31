import { category, clock, localTime, timestamp, mode, reward, taskState } from '../business/format'
import { Operation } from '../tasks/workflow'
import type { Approval, ThreadDetail } from './assistantApi'
import { identifier } from './cards'

export interface Proposal {
  interruptId: string
  approval: Approval
}

export interface ReviewRow {
  label: string
  value: string
}

export interface ReviewTarget {
  taskId?: number
  draftId?: number
  applicationId?: number
  proofId?: number
  negotiationId?: number
  postId?: number
  replyId?: number
}

export function proposal(detail: ThreadDetail, id: string): Proposal | undefined {
  const pending = detail.pendingInterrupts.find(item => item.interruptId === id)
  const approval = pending?.approval
  if (pending?.reason !== 'tool_approval' || !approval?.toolCallId || !approval.summary || !approval.actionTitle) return
  return { interruptId: id, approval }
}

export function sameProposal(value: Proposal, latest?: Proposal): boolean {
  if (!latest || latest.interruptId !== value.interruptId) return false
  const a = value.approval
  const b = latest.approval
  return a.toolCallId === b.toolCallId && a.actionTitle === b.actionTitle &&
    a.actionName === b.actionName && a.riskSummary === b.riskSummary &&
    JSON.stringify(a.allowedDecisions) === JSON.stringify(b.allowedDecisions) &&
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
  const { action } = value.summary
  switch (value.actionName) {
    case 'extend_task_deadline': return Operation.Extend
    case 'request_task_release': return Operation.Release
    case 'handle_task_release':
      if (action === 'ACCEPT') return Operation.Agree
      if (action === 'REJECT') return Operation.Decline
      if (action === 'WITHDRAW') return Operation.Withdraw
      return
    case 'submit_completion_proof': return Operation.Deliver
    case 'confirm_completion': return Operation.Confirm
    case 'reject_completion': return Operation.Reject
    case 'open_task_dispute': return Operation.Dispute
    case 'add_dispute_evidence': return Operation.Evidence
    case 'submit_fulfillment_review': return Operation.Review
  }
}

const labels: Record<string, string> = {
  publish_task_draft: '确认发布', publish_task: '确认发布', delete_task_draft: '确认删除', edit_task: '确认修改', cancel_task: '确认取消招募',
  accept_task_directly: '确认接单', submit_task_application: '确认申请', select_task_applicant: '确认选人',
  withdraw_task_application: '确认撤回', submit_completion_proof: '确认提交', submit_fulfillment_review: '确认评价',
  extend_task_deadline: '确认延期'
}

export function confirmLabel(value: Approval): string {
  if (Object.keys(labels).includes(value.actionName)) return labels[value.actionName]
  if (value.actionName === 'publish_community_post') return '确认发布'
  if (value.actionName === 'reply_to_post') return '确认发送'
  const op = fulfillmentOp(value)
  if (op === Operation.Confirm) return '确认验收'
  if (op === Operation.Reject) return '确认退回'
  if (op === Operation.Release) return '确认申请取消'
  if (op === Operation.Dispute || op === Operation.Evidence) return '确认提交'
  return '确认' + value.actionTitle
}

function businessTime(value: unknown): string {
  const instant = timestamp(word(value))
  return Number.isFinite(instant) ? clock(localTime(instant)) : ''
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
  const proof = value.actionName === 'submit_completion_proof' || value.actionName === 'confirm_completion' || value.actionName === 'reject_completion'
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
  put('接单后可见的备注', data.routeHint)
  put('招募截止', businessTime(data.deadline))
  put('原交付截止', businessTime(data.originalDeadline))
  put(data.originalDeadline ? '新交付截止' : '交付截止', businessTime(data.deliveryDeadline))
  if (data.rewardType) {
    const amount = identifier(data.rewardAmount)
    put('任务报酬', reward(word(data.rewardType), amount) +
      (amount && data.rewardType === 'ONLINE' ? '（' + amount + ' 积分）' : ''))
  }
  put('报酬说明', data.rewardDescription)
  if (data.prefillNewDraft) put('另存草稿', '取消后另存一份新草稿')
  if (proof) put('完成说明', data.description)
  put('提交时间', businessTime(data.submittedAt))
  if (identifier(data.attachmentCount)) put('凭证图片', data.attachmentCount + ' 张，在履约详情中查看')
  put(proof ? '退回原因' : value.actionName === 'open_task_dispute' ? '介入原因' : '解除原因', data.reason)
  put('答复截止', businessTime(data.expiresAt))
  put('拒绝理由', data.rejectionReason)
  put('补充材料', data.note)
  if (identifier(data.rating)) put('我的评分', data.rating + ' 星')
  put('评语', data.comment)
  put(value.actionName === 'publish_community_post' ? '正文' : '回复内容', data.content)
  if (Array.isArray(data.tags)) put('话题', data.tags.map((name: unknown) => '#' + word(name)).join('  '))
  return rows
}
