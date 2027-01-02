import type { NegotiationView, TaskDetailView, TaskHistoryView } from '../business/api'
import { clock } from '../business/format'
import { outcome } from './workflow'

const events: Record<TaskHistoryView['eventType'], string> = {
  CREATED: '发布任务', EDITED: '修改约定', APPROVED: '审核通过', REJECTED: '审核驳回', CANCELLED: '任务取消',
  EXTENDED: '延长交付期限', DIRECT_ACCEPTED: '直接接单', APPLICATION_ACCEPTED: '确认接单人',
  PROOF_SUBMITTED: '提交了完成说明', COMPLETION_REJECTED: '退回修改', COMPLETION_CONFIRMED: '验收通过',
  CONFIRMATION_TIMEOUT_COMPLETED: '系统自动验收', NEGOTIATION_REQUESTED: '申请取消任务',
  NEGOTIATION_ACCEPTED: '同意取消任务', NEGOTIATION_REJECTED: '拒绝取消任务', NEGOTIATION_WITHDRAWN: '撤回取消申请',
  NEGOTIATION_EXPIRED: '取消申请已失效', DISPUTE_OPENED: '申请平台介入', DISPUTE_EVIDENCE_ADDED: '补充材料',
  DISPUTE_RESOLVED: '平台已处理'
}

export interface HistoryRow {
  id?: string
  title: string
  time: string
  detail: string
  negotiationId?: string
}

export interface TaskHistory {
  earlier: number
  rows: HistoryRow[]
}

function note(entry: TaskHistoryView, request?: NegotiationView): string {
  const text = entry.note ?? ''
  switch (entry.eventType) {
    case 'CANCELLED':
    case 'DISPUTE_RESOLVED':
      return outcome(text)
    case 'NEGOTIATION_EXPIRED':
      return outcome(request?.expiryReason ?? text)
    case 'NEGOTIATION_REJECTED': {
      const reason = request?.rejectionReason || text
      return reason ? '拒绝理由 · ' + reason : ''
    }
    case 'NEGOTIATION_REQUESTED':
      return request?.reason || text
    case 'EXTENDED':
      return entry.originalDeadline && entry.newDeadline ? '' : text
    default:
      return text
  }
}

export function taskHistory(task: TaskDetailView, all: boolean, target?: string): TaskHistory {
  const entries = task.history ?? []
  const linked = target && entries.some(entry => entry.negotiationId === target)
  const earlier = !all && !linked && entries.length > 5 ? entries.length - 4 : 0
  const requests = new Map(task.negotiations?.map(item => [item.id, item]))
  const visible = entries.slice(earlier)
  const shown = new Set(visible.filter(entry => entry.eventType === 'NEGOTIATION_REQUESTED').map(e => e.negotiationId))
  const rows = visible.map((entry): HistoryRow => {
    const request = entry.negotiationId ? requests.get(entry.negotiationId) : undefined
    const title = entry.eventType === 'CREATED' && entry.toStatus === 'PENDING_REVIEW' ? '提交审核' :
      events[entry.eventType] ?? '任务更新'
    const details: string[] = []
    if (request?.reason && !shown.has(entry.negotiationId)) details.push('取消原因 · ' + request.reason)
    if (entry.originalDeadline && entry.newDeadline) {
      details.push('交付截止由 ' + clock(entry.originalDeadline) + ' 改为 ' + clock(entry.newDeadline))
    }
    const text = note(entry, request)
    if (text) details.push(text)
    return {
      id: entry.id, title, time: clock(entry.createdAt), detail: details.join('\n'),
      negotiationId: entry.eventType !== 'NEGOTIATION_REQUESTED' ? entry.negotiationId ?? undefined : undefined
    }
  })
  return { earlier, rows }
}
