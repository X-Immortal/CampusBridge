import type { DisputeView, NegotiationView, TaskDetailView } from '../business/api'
import { clock, localTime, moment, taskState, timestamp } from '../business/format'
import type { UploadFile } from '../business/multipart'
import type { Services } from '../business/session'

export enum Operation {
  Deliver = '提交完成说明', Confirm = '确认验收', Reject = '退回补交', Extend = '延长交付期限',
  Release = '申请取消任务', Agree = '同意取消', Decline = '拒绝取消', Withdraw = '撤回取消申请',
  Dispute = '申请平台介入', Evidence = '补充材料', Review = '评价对方'
}

export const completion: Record<Operation, string> = {
  [Operation.Deliver]: '已提交，等待对方验收',
  [Operation.Confirm]: '已验收，任务完成',
  [Operation.Reject]: '已退回，等待对方补交',
  [Operation.Extend]: '已延长交付期限',
  [Operation.Release]: '已申请取消任务，等待对方答复',
  [Operation.Agree]: '任务已取消',
  [Operation.Decline]: '已拒绝取消，任务继续',
  [Operation.Withdraw]: '已撤回取消申请',
  [Operation.Dispute]: '已申请平台介入',
  [Operation.Evidence]: '材料已提交',
  [Operation.Review]: '评价已提交'
}

export function pending(task: TaskDetailView, now = Date.now()): NegotiationView | undefined {
  return task.negotiations?.find(n => n.status === 'PENDING' && timestamp(n.expiresAt) > now)
}

export function operations(task: TaskDetailView, user: number, reviewed: boolean, now = Date.now()): Operation[] {
  const provider = task.myRole === 'PROVIDER' && user === task.providerId
  const owner = task.myRole === 'REQUESTER' && user === task.requesterId
  if (!user || !task.providerId || (!provider && !owner)) return []
  const ops: Operation[] = []
  const negotiation = pending(task, now)
  if (task.status === 'IN_PROGRESS' && timestamp(task.cancellationAt) > now) {
    if (provider) ops.push(Operation.Deliver)
    if (negotiation) {
      if (negotiation.initiatorId === user) ops.push(Operation.Withdraw)
      else ops.push(Operation.Agree, Operation.Decline)
    }
    if (owner) ops.push(Operation.Extend)
    if (!negotiation) ops.push(Operation.Release)
    if (!task.dispute) ops.push(Operation.Dispute)
  }
  if (task.status === 'PENDING_CONFIRMATION' && timestamp(task.autoConfirmAt) > now) {
    if (owner && task.submissions?.[0]?.proof?.id && !task.submissions[0].proof.rejectedAt) {
      ops.push(Operation.Confirm)
      if (task.submissions.length < 3) ops.push(Operation.Reject)
    }
    if (!task.dispute) ops.push(Operation.Dispute)
  }
  if (task.status === 'DISPUTED' && task.dispute?.status === 'OPEN') ops.push(Operation.Evidence)
  if (task.status === 'COMPLETED' && !reviewed) ops.push(Operation.Review)
  return ops
}

export function reasonLimit(op: Operation): number {
  switch (op) {
    case Operation.Deliver: return 1000
    case Operation.Dispute:
    case Operation.Review: return 500
    case Operation.Evidence:
    case Operation.Release:
    case Operation.Reject:
    case Operation.Decline: return 300
    default: return 0
  }
}

export function withFiles(op: Operation): boolean {
  return op === Operation.Deliver || op === Operation.Evidence || op === Operation.Dispute
}

export interface DisputeMaterial {
  user?: number
  time?: string
  note?: string
  files: number[]
}

export function materials(detail: DisputeView): DisputeMaterial[] {
  const result: DisputeMaterial[] = []
  for (const event of detail.history ?? []) {
    if (event.eventType === 'DISPUTE_EVIDENCE_ADDED' && event.note) {
      result.push({ user: event.operatorId, time: event.createdAt, note: event.note, files: [] })
    }
  }
  // 同一次补证的图片与进度记录共用提交人、提交时间和说明。
  for (const image of detail.images ?? []) {
    if (!image.file?.id) continue
    const note = image.note || undefined
    const submission = result.find(item => item.user === image.uploaderId &&
      item.time === image.createdAt && item.note === note)
    if (submission) submission.files.push(image.file.id)
    else result.push({ user: image.uploaderId, time: image.createdAt, note, files: [image.file.id] })
  }
  return result.sort((a, b) => timestamp(b.time) - timestamp(a.time))
}

export function disputePause(task: TaskDetailView): string {
  const latest = task.submissions?.[0]?.proof
  const reviewing = task.status === 'PENDING_CONFIRMATION' || (task.status === 'DISPUTED' && latest && !latest.rejectedAt)
  const paused = reviewing ? '自动验收' : '自动取消'
  return '处理期间暂停' + paused + (task.rewardType === 'ONLINE' ? '和积分结算。' : '。')
}

export function warning(task: TaskDetailView, op: Operation, now = Date.now()): string {
  const paid = task.rewardType === 'ONLINE'
  switch (op) {
    case Operation.Deliver: return pending(task, now) ? '提交后，当前的取消申请将失效。' : '请对照验收要求说明完成情况。'
    case Operation.Confirm: return paid ? '验收后任务完成，' + task.rewardAmount + ' 积分将结算给接单人。' : '验收后任务完成，双方可以互评。'
    case Operation.Reject: {
      const left = 3 - (task.submissions?.length ?? 1)
      const end = Math.max(timestamp(task.deliveryDeadline), now + 86400000)
      return '还可退回 ' + left + ' 次。补交截止不早于 ' + clock(localTime(end)) + '，以提交时计算为准。'
    }
    case Operation.Extend: return '当前交付截止为 ' + clock(task.deliveryDeadline) + '，最长可延至发单后 30 天。'
    case Operation.Release: return '对方有 24 小时答复，交付截止时间不变。提交完成说明或申请平台介入后，本次申请失效。' +
      '如涉及物品，请先确认交接。双方同意后，任务将取消，' + (paid ? '冻结积分退还给发布人，' : '') + '双方不能互评。'
    case Operation.Agree: return '请确认已完成物品交接。任务将取消，' + (paid ? '冻结积分将退还给发布人，' : '') + '双方不能互评。'
    case Operation.Decline: return '拒绝后任务按原约定继续。'
    case Operation.Withdraw: return '撤回后任务按原约定继续。'
    case Operation.Dispute: return (pending(task, now) ? '提交后，当前的取消申请将失效。' : '') +
      disputePause(task) + '每项任务只能申请一次平台介入。'
    case Operation.Evidence: return '补充材料会提交给平台和任务对方。可填写说明或附图。'
    case Operation.Review: return '评价提交后无法修改或删除。'
  }
}

export interface ResponseFields {
  text: string
  rating: number
  deadline: string
  pictures: number
}

function extensionLimit(task: TaskDetailView, now: number): number {
  return (task.createdAt ? timestamp(task.createdAt) : now) + 30 * 86400000
}

export function canExtend(task: TaskDetailView, now = Date.now()): boolean {
  const latestMinute = Math.floor(extensionLimit(task, now) / 60000) * 60000
  return task.myRole === 'REQUESTER' && Math.max(now, timestamp(task.deliveryDeadline)) < latestMinute
}

export function checkResponse(task: TaskDetailView, op: Operation, form: ResponseFields, now = Date.now()): string {
  if (op === Operation.Extend) {
    const end = timestamp(form.deadline)
    if (!(end > Math.max(now, timestamp(task.deliveryDeadline)))) return '请选择晚于当前交付期限的新时间'
    if (end > extensionLimit(task, now)) return '交付截止不能超过发单后 30 天'
  }
  if (form.text.trim().length > reasonLimit(op)) return '最多可填写 ' + reasonLimit(op) + ' 字'
  if (op === Operation.Review) {
    if (!Number.isInteger(form.rating) || form.rating < 1 || form.rating > 5) return '请选择星级'
    if (form.rating < 3 && !form.text.trim()) return '请填写具体原因'
  } else if (op === Operation.Evidence) {
    if (!form.text.trim() && !form.pictures) return '请填写说明或添加图片'
  } else if (op !== Operation.Decline && reasonLimit(op) && !form.text.trim()) {
    return op === Operation.Deliver ? '请填写完成说明' : '请填写原因'
  }
  return ''
}

export async function execute(api: Services, task: TaskDetailView, op: Operation, form: ResponseFields,
  files: UploadFile[]): Promise<void> {
  const id = task.id!
  const proofId = task.submissions?.[0]?.proof?.id
  const text = form.text.trim()
  switch (op) {
    case Operation.Deliver:
      await api.tasks.submitCompletionWithImages(id, { description: text }, files)
      break
    case Operation.Confirm:
      await api.tasks.confirmCompletion(id, { proofId: proofId! })
      break
    case Operation.Reject:
      await api.tasks.rejectCompletion(id, { proofId: proofId!, reason: text })
      break
    case Operation.Release:
      await api.tasks.proposeNegotiation(id, { reason: text })
      break
    case Operation.Agree:
    case Operation.Decline:
    case Operation.Withdraw:
      await api.tasks.handleNegotiation(id, pending(task)!.id!, {
        action: op === Operation.Agree ? 'ACCEPT' : op === Operation.Decline ? 'REJECT' : 'WITHDRAW',
        rejectionReason: op === Operation.Decline ? text || undefined : undefined
      })
      break
    case Operation.Extend:
      await api.tasks.extendTask(id, { deliveryDeadline: form.deadline })
      break
    case Operation.Dispute:
      await api.disputes.openWithImages(id, { reason: text }, files)
      break
    case Operation.Evidence:
      if (files.length) await api.disputes.evidenceWithImages(task.dispute!.id!, files, text || undefined)
      else await api.disputes.evidence(task.dispute!.id!, { note: text })
      break
    case Operation.Review:
      await api.reviews.createReview(id, { rating: form.rating, comment: text || undefined })
  }
}

const events: Record<string, string> = {
  CREATED: '发布任务', EDITED: '修改约定', APPROVED: '审核通过', REJECTED: '审核驳回', CANCELLED: '任务取消',
  EXTENDED: '延长交付期限', DIRECT_ACCEPTED: '直接接单', APPLICATION_ACCEPTED: '确认接单人',
  PROOF_SUBMITTED: '提交完成说明', COMPLETION_REJECTED: '退回补交', COMPLETION_CONFIRMED: '确认验收',
  CONFIRMATION_TIMEOUT_COMPLETED: '系统自动验收', NEGOTIATION_REQUESTED: '申请取消任务',
  NEGOTIATION_ACCEPTED: '同意取消任务', NEGOTIATION_REJECTED: '拒绝取消任务', NEGOTIATION_WITHDRAWN: '撤回取消申请',
  NEGOTIATION_EXPIRED: '取消申请已失效', DISPUTE_OPENED: '申请平台介入', DISPUTE_EVIDENCE_ADDED: '补充材料',
  DISPUTE_RESOLVED: '平台已处理'
}
const outcomes: Record<string, string> = {
  FROZEN: '积分已冻结', SETTLED: '积分已结算', REFUNDED: '积分已退回', REQUESTER_CANCELLED: '发布人取消招募',
  REVIEW_WITHDRAWN: '撤回待审任务', RECRUITMENT_TIMEOUT: '招募超时', DELIVERY_TIMEOUT: '交付超时',
  MUTUAL_RELEASE: '双方同意取消', NO_FAULT_RELEASE: '平台判定双方无过错', BREACH_REFUND: '违约退款',
  REPORT: '举报处理', FAVOR_PROVIDER: '接单人已完成任务', PROVIDER_BREACH: '接单人违约，任务已取消',
  REQUESTER_BREACH_SETTLED: '发布人违约，接单人已完成任务', REQUESTER_BREACH_REFUNDED: '发布人违约，任务已取消',
  PENDING: '待答复', REJECTED: '已拒绝', ACCEPTED: '已同意', EXPIRED: '已失效', WITHDRAWN: '已撤回',
  TIMEOUT: '超过答复期限', SUBMITTED: '接单人已提交完成说明', DISPUTED: '平台已介入', CANCELLED: '任务已取消'
}

export function eventName(type = ''): string {
  return events[type] ?? '任务更新'
}

export function outcome(code = ''): string {
  return outcomes[code] ?? ''
}

export function negotiationActions(ops: Operation[]): Operation[] {
  return [Operation.Withdraw, Operation.Decline, Operation.Agree].filter(op => ops.includes(op))
}

export function primary(ops: Operation[]): Operation[] {
  if (ops.includes(Operation.Confirm)) return ops.includes(Operation.Reject)
    ? [Operation.Reject, Operation.Confirm] : [Operation.Confirm]
  return ops.filter(op => op === Operation.Deliver || op === Operation.Review || op === Operation.Evidence)
}

export function stage(task: TaskDetailView, user: number, now: number): string {
  const owner = task.myRole === 'REQUESTER'
  const negotiation = pending(task, now)
  if (task.status === 'IN_PROGRESS') {
    if (timestamp(task.cancellationAt) <= now) return '正在取消'
    if (negotiation) return negotiation.initiatorId === user ? '等待对方答复' : '待处理取消申请'
    if (task.submissions?.[0]?.proof?.rejectedAt) return owner ? '等对方补交' : '待我补交'
    return owner ? '等待对方提交' : '待我完成'
  }
  if (task.status === 'PENDING_CONFIRMATION') {
    if (timestamp(task.autoConfirmAt) <= now) return '正在自动验收'
    return owner ? '待我验收' : '等待对方确认'
  }
  if (task.cancellationReason === 'DELIVERY_TIMEOUT') return '超时取消'
  return taskState(task.status)
}

export function timing(task: TaskDetailView, user: number, now: number): string {
  const latest = task.submissions?.[0]?.proof
  if (task.status === 'IN_PROGRESS') {
    if (timestamp(task.cancellationAt) <= now) return '交付逾期已满 24 小时'
    const negotiation = pending(task, now)
    if (negotiation) {
      const due = timestamp(task.cancellationAt) < timestamp(negotiation.expiresAt) ? task.cancellationAt : negotiation.expiresAt
      return moment(due, now) + (negotiation.initiatorId === user ? ' 取消申请到期' : ' 前答复')
    }
    if (timestamp(task.deliveryDeadline) < now) return moment(task.cancellationAt, now) + ' 自动取消'
    return moment(task.deliveryDeadline, now) + (latest?.rejectedAt ? ' 前补交' : ' 前交付')
  }
  if (task.status === 'PENDING_CONFIRMATION' && latest?.submittedAt) return moment(latest.submittedAt, now) + ' 提交'
  return moment(task.completedAt ?? task.cancelledAt ?? task.dispute?.createdAt, now)
}

export function settlement(task: TaskDetailView): string {
  if (task.rewardType !== 'ONLINE' || task.rewardAmount == null || !task.myRole) return ''
  const amount = task.rewardAmount + ' 积分'
  if (task.escrowStatus === 'SETTLED') return task.myRole === 'PROVIDER' ? '已收到 ' + amount : '已向接单人支付 ' + amount
  if (task.escrowStatus === 'REFUNDED') return amount + (task.myRole === 'REQUESTER' ? '已退回你的账户' : '已退回发布人')
  return ''
}
