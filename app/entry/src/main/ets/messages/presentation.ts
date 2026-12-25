import type { NotificationView } from '../business/api'
import { localTime, timestamp } from '../business/format'

const day = 86400000
function messageTime(instant: number, chat: boolean, now: number): string {
  if (!Number.isFinite(instant)) return ''
  const stamp = localTime(instant)
  const date = stamp.slice(0, 10)
  const time = stamp.slice(11, 16)
  const today = localTime(now).slice(0, 10)
  if (date === today) return chat ? time : '今天 ' + time
  if (date === localTime(now - day).slice(0, 10)) return '昨天 ' + time
  if (chat && date < today && date > localTime(now - 7 * day).slice(0, 10)) {
    return '星期' + '日一二三四五六'[new Date(instant + 8 * 3600000).getUTCDay()] + ' ' + time
  }
  const year = date.slice(0, 4) === today.slice(0, 4) ? '' : date.slice(0, 4) + '年'
  return year + Number(date.slice(5, 7)) + '月' + Number(date.slice(8, 10)) + '日 ' + time
}

export function divider(value?: string, previous?: string, now = Date.now()): string {
  const instant = timestamp(value)
  const before = timestamp(previous)
  if (!Number.isFinite(instant)) return ''
  if (Number.isFinite(before) && instant - before < 300000 &&
    localTime(instant).slice(0, 10) === localTime(before).slice(0, 10)) return ''
  return messageTime(instant, true, now)
}

export function preferredChannel(chats: number, alerts: number): number {
  return chats === 0 && alerts > 0 ? 1 : 0
}

export const categories = ['TASK', 'SOCIAL', 'SYSTEM'] as const
const activity: Record<string, string> = {
  USER_FOLLOWED: '关注了你', REPLY_PINNED: '置顶了你的评论',
  APPLICATION_CREATED: '申请了你的任务', APPLICATION_ACCEPTED: '选中了你的申请',
  APPLICATION_REJECTED: '这次没有选中你的申请', DIRECT_ACCEPTED: '接下了你的任务',
  PROOF_SUBMITTED: '已提交完成说明，请验收', COMPLETION_CONFIRMED: '已验收，任务完成',
  COMPLETION_REJECTED: '退回了你的提交，请修改后补交', DELIVERY_EXTENDED: '延长了交付期限',
  DISPUTE_OPENED: '申请了平台介入', NEGOTIATION_REQUESTED: '申请取消任务',
  NEGOTIATION_ACCEPTED: '同意了你的申请，任务已取消', NEGOTIATION_REJECTED: '拒绝了你的取消申请',
  NEGOTIATION_WITHDRAWN: '撤回了取消申请', REVIEW_RECEIVED: '评价了这次合作'
}

function title(notice: NotificationView): string {
  const text = notice.title ?? ''
  switch (notice.type) {
    case 'CONFIRMATION_TIMEOUT_COMPLETED': return notice.subjectTitle ? '《' + notice.subjectTitle + '》已自动验收' : text
    case 'CONFIRMATION_TIMEOUT_REMINDER': return '请及时验收。提交满 48 小时后，系统会自动验收'
    case 'NEGOTIATION_EXPIRED': return '取消申请已失效'
    case 'DELIVERY_REMINDER': return text.replace(/前提交凭证$/, '前提交完成说明')
    case 'DELIVERY_OVERDUE': return text.replace(/^交付已逾期，未提交将在 /, '任务已逾期。若仍未提交，任务将在 ')
    default: return text
  }
}

function link(notice: NotificationView): string {
  if (!notice.relatedId || notice.targetUnavailable || ['WELCOME', 'ACCOUNT_DISABLED', 'ACCOUNT_ENABLED'].includes(notice.type ?? '')) return ''
  switch (notice.relatedType) {
    case 'USER': return '查看主页'
    case 'POST': return notice.type === 'CONTENT_REVIEWED' ? '查看审核结果' : notice.reply?.canReply ? '回复' : '查看讨论'
    case 'TASK':
      if (notice.type === 'CONTENT_REVIEWED') return '查看审核结果'
      return notice.type === 'APPLICATION_CREATED' ? '查看申请人' : '查看任务'
    case 'DISPUTE': return notice.type === 'DISPUTE_RESOLVED' ? '查看处理结果' : '查看处理进度'
    case 'REPORT': return '查看处理结果'
    case 'VERIFICATION': return '查看审核结果'
    default: return ''
  }
}

export interface NoticeLine {
  notice: NotificationView
  time: string
  heading: string
  action: string
  body: string
  source: string
  link: string
}

export function noticeLine(notice: NotificationView, now = Date.now()): NoticeLine {
  const { actor, reply, type, subjectTitle, content, relatedType } = notice
  const task = relatedType === 'TASK' || relatedType === 'DISPUTE'
  const automatic = type === 'CONFIRMATION_TIMEOUT_COMPLETED'
  const review = actor && type === 'REVIEW_RECEIVED' && content?.startsWith('对方给出了')
    ? content.replace(/^对方给出了/, '给了你') : ''
  const verb = type === 'POST_REPLY' && reply ? reply.parentId ? '回复了你的评论' : '评论了你的帖子' : activity[type ?? '']
  const action = actor ? review || verb || '' : ''
  const heading = action ? actor?.nickname || '同学' : title(notice)
  let body = content === notice.title ? '' : content ?? ''
  if (automatic) body = '提交满 48 小时，系统已自动验收。'
  else if (reply) body = reply.content ?? ''
  else if (actor && (type === 'USER_FOLLOWED' || review && !subjectTitle)) body = ''
  else if (task && type !== 'CONTENT_REVIEWED' && (type !== 'REVIEW_RECEIVED' || review) && subjectTitle) body = subjectTitle
  const source = reply?.parentId ? reply.parentContent ? '我：' + reply.parentContent : '原评论已不可见' :
    !automatic && subjectTitle !== body ? subjectTitle ?? '' : ''
  return { notice, heading, action, body, source, link: link(notice), time: messageTime(timestamp(notice.createdAt), false, now) }
}

// 进入栏目后批量已读只影响服务端未读数。本次访问仍要区分点开过和未点开的条目。
export function addVisitMarks(marks: Map<number, boolean>, ids: number[]): void {
  for (const id of ids) if (!marks.has(id)) marks.set(id, true)
}

export function needsRead(notice: NotificationView, marks: Map<number, boolean>): boolean {
  return !!notice.id && !notice.readAt && !marks.has(notice.id)
}

export function highlighted(notice: NotificationView, marks: Map<number, boolean>): boolean {
  return !!notice.id && (marks.get(notice.id) ?? !notice.readAt)
}
