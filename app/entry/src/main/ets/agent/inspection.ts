import type { TaskDetailView } from '../business/api'
import { clock, taskState, timestamp } from '../business/format'
import type { Services } from '../business/session'
import { discussion } from '../community/discussion'
import { draft, fromTask, validation } from '../tasks/form'
import { checkResponse, Operation, operations, pending } from '../tasks/workflow'
import type { Approval } from './assistantApi'
import { fulfillmentOp, ReviewRow, reviewTarget, ReviewTarget, reviewRows, word } from './approval'
import { identifier } from './cards'

export interface Inspection {
  target: ReviewTarget
  context: ReviewRow[]
  attachmentCount?: number
  stale: string
}

const changed = '操作对象或内容已变化，请重新核对'
const termsChanged = '任务约定已变化，请重新核对'
const unavailable = '当前无法办理这项操作'

async function publishCheck(api: Services, value: Approval, now: number): Promise<string> {
  const data = value.summary
  const balance = data.rewardType === 'ONLINE' ? (await api.points.account()).data.data?.balance : undefined
  return validation(draft(fromTask(data)), false, balance, undefined, now)?.message ?? ''
}

async function draftCheck(api: Services, result: Inspection, value: Approval, id: number, user: number, now: number): Promise<string> {
  const item = (await api.tasks.getTaskDraft(id)).data.data
  if (!item || item.requesterId !== user || item.id !== id) return '草稿已发布或删除'
  if (!item.draftVersion || item.draftVersion !== value.summary.draftVersion) return '草稿已更新，请核对最新版'
  result.context.push({ label: '原草稿', value: item.title || '未命名草稿' })
  if (value.actionName === 'delete_task_draft') return ''
  return publishCheck(api, value, now)
}

async function withdrawal(api: Services, item: Inspection, user: number): Promise<string> {
  const id = item.target.applicationId
  if (!id) return changed
  let page = 1
  while (true) {
    const result = (await api.applications.pageMyApplications('PENDING', undefined, undefined, 'NEWEST', page, 30)).data.data
    const entry = result?.items?.find(row => row.application?.id === id)
    if (entry?.application?.status === 'PENDING' && entry.application.applicantId === user && entry.task?.id &&
      entry.task.id === entry.application.taskId && entry.task.status === 'OPEN') {
      item.target.taskId = entry.task.id
      item.context.push({ label: '任务', value: entry.task.title ?? '' },
        { label: '申请留言', value: entry.application.message ?? '' })
      return ''
    }
    if (!result?.items?.length || page * 30 >= (result.total ?? 0)) return '这份接单申请已结束'
    page++
  }
}

async function community(api: Services, item: Inspection, value: Approval): Promise<string> {
  const data = value.summary
  if (!word(data.content).trim()) return changed
  if (value.actionName === 'publish_community_post') return word(data.title).trim() ? '' : changed
  const id = item.target.postId
  if (!id) return changed
  const detail = (await api.posts.getPostDetail(id)).data.data
  if (!detail?.post || detail.post.id !== id || detail.post.status !== 'PUBLISHED') return '帖子已无法回复'
  item.context.push({ label: '帖子', value: detail.post.title ?? '' })
  if (item.target.replyId) {
    const reply = (await discussion(api.posts, id, detail.pinnedReply ?? undefined, 1, item.target.replyId)).target
    if (!reply || reply.id !== item.target.replyId || !reply.content) return '原评论已不可见'
    item.context.push({ label: '回复对象', value: reply.authorName ?? '' }, { label: '原评论', value: reply.content })
  }
  return ''
}

async function recruitment(api: Services, item: Inspection, value: Approval, task: TaskDetailView, user: number, now: number): Promise<string> {
  const data = value.summary
  const name = value.actionName
  const id = task.id
  if (!id || (name !== 'cancel_task' && (!task.termsVersion || data.termsVersion !== task.termsVersion))) return termsChanged
  const owner = user === task.requesterId
  if (name === 'edit_task') {
    if (!owner || task.status !== 'OPEN' || task.candidateCount !== 0) return '已有申请或招募已结束，暂时无法修改'
    if (data.rewardType !== task.rewardType || (data.rewardAmount ?? null) !== (task.rewardAmount ?? null)) return termsChanged
    return validation(draft(fromTask(data)), false, undefined, task.createdAt, now)?.message ?? ''
  }
  item.context.push(...reviewRows({ ...value, summary: { ...task, routeHint: undefined } }))
  if (name === 'cancel_task') {
    if (!owner || (task.status !== 'OPEN' && task.status !== 'PENDING_REVIEW')) return '招募状态或申请人数已变化'
    return ''
  }
  if (task.status !== 'OPEN' || !(timestamp(task.deadline) > now)) return '任务已结束招募'
  if (name === 'accept_task_directly') return !owner && task.matchingMode === 'DIRECT_ACCEPT' ? '' : unavailable
  if (task.matchingMode !== 'APPLICATION') return termsChanged
  if (name === 'submit_task_application' && !owner && word(data.message).trim()) {
    const rows = (await api.applications.pageMyApplications('PENDING', id, undefined, 'NEWEST', 1, 1)).data.data
    return rows?.items?.length ? '你已提交过申请' : ''
  }
  if (name !== 'select_task_applicant' || !owner || !identifier(data.applicationId)) return unavailable
  const list = (await api.applications.listApplications(id)).data.data
  const person = list?.find(row => row.applicationId === data.applicationId)
  if (!person || person.status !== 'PENDING') return '原申请已变化，请重新选择申请人'
  item.context.push({ label: '申请人', value: person.nickname ?? '' }, { label: '申请留言', value: person.message ?? '' })
  return ''
}

async function fulfillment(api: Services, item: Inspection, value: Approval, op: Operation,
  task: TaskDetailView, user: number, now: number): Promise<string> {
  const data = value.summary
  const mine = op === Operation.Review && (await api.reviews.listReviews(task.id!)).data.data?.some(r => r.reviewerId === user)
  if (!operations(task, user, !!mine, now).includes(op)) {
    if (mine) return '你已提交评价'
    if (task.status === 'COMPLETED') return '任务已验收完成'
    if (item.target.proofId && task.status === 'IN_PROGRESS') return '凭证已退回，等待补交'
    return '当前进展已变化' + (task.status ? ' · ' + taskState(task.status) : '')
  }
  if (data.title && task.title !== data.title) return termsChanged
  if (!data.title) item.context.push({ label: '任务', value: task.title ?? '' })
  if (op === Operation.Deliver || op === Operation.Confirm || op === Operation.Reject) {
    item.context.push({ label: '验收要求', value: task.completionStandard ?? '' })
  }
  if (op === Operation.Review) {
    const name = task.providerId === user ? task.requesterName : task.providerName
    item.context.push({ label: '评价对象', value: name ?? '' })
  }
  if (op === Operation.Confirm || op === Operation.Reject) {
    const entry = task.submissions?.[0]
    const proof = entry?.proof
    if (!proof?.id || proof.id !== data.proofId || proof.taskId !== task.id) return '已收到其他轮次的凭证，请核对最新提交'
    item.attachmentCount = entry?.attachments?.length ?? 0
    item.context.push(...reviewRows({ ...value, summary: { description: proof.description, submittedAt: proof.submittedAt,
      attachmentCount: item.attachmentCount, rewardType: task.rewardType, rewardAmount: task.rewardAmount } }))
  }
  if (op === Operation.Extend) item.context.push({ label: '原交付截止', value: clock(task.deliveryDeadline) })
  if (value.actionName === 'handle_task_release') {
    const request = pending(task, now)
    if (!request?.id || request.id !== data.negotiationId) return '解除申请已变化'
    item.context.push({ label: '解除原因', value: request.reason ?? '' }, { label: '答复截止', value: clock(request.expiresAt) })
  }
  if (op === Operation.Evidence && task.dispute?.id !== data.id) return '平台处理记录已变化'
  if (op === Operation.Deliver || op === Operation.Release) {
    item.context.push({ label: '交付截止', value: clock(task.deliveryDeadline) })
  }
  const text = op === Operation.Deliver ? data.description : op === Operation.Decline ? data.rejectionReason :
    op === Operation.Review ? data.comment : op === Operation.Dispute ? data.reason : op === Operation.Evidence ? data.note :
    op === Operation.Reject || op === Operation.Release ? data.reason : ''
  return checkResponse(task, op, {
    text: word(text), rating: identifier(data.rating) ?? 0, deadline: word(data.deliveryDeadline), pictures: 0
  }, now)
}

export async function inspectApproval(api: Services, value: Approval, user: number, now = Date.now()): Promise<Inspection> {
  const item: Inspection = { target: reviewTarget(value), context: [], stale: '' }
  const target = item.target
  if (!user || (!fulfillmentOp(value) && !['publish_task', 'publish_task_draft', 'delete_task_draft', 'edit_task',
    'cancel_task', 'submit_task_application', 'withdraw_task_application', 'select_task_applicant', 'accept_task_directly',
    'publish_community_post', 'reply_to_post'].includes(value.actionName))) item.stale = unavailable
  else if (value.actionName === 'publish_task') item.stale = await publishCheck(api, value, now)
  else if (value.actionName === 'publish_community_post' || value.actionName === 'reply_to_post') item.stale = await community(api, item, value)
  else if (value.actionName === 'withdraw_task_application') item.stale = await withdrawal(api, item, user)
  else if (target.draftId) item.stale = await draftCheck(api, item, value, target.draftId, user, now)
  else {
    const op = fulfillmentOp(value)
    const disputeId = identifier(value.summary.id)
    if (op === Operation.Evidence && disputeId) {
      target.taskId = (await api.disputes.detail(disputeId)).data.data?.dispute?.taskId
    }
    const task = target.taskId ? (await api.tasks.getTaskDetail(target.taskId)).data.data : undefined
    if (!task || task.id !== target.taskId) item.stale = changed
    else if (op) item.stale = await fulfillment(api, item, value, op, task, user, now)
    else item.stale = await recruitment(api, item, value, task, user, now)
  }
  return item
}
