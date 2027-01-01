import { Bell, ClipboardCheck, ClipboardList, FilePenLine, FileX2, Hand, MessageSquare, Newspaper, UserRound } from '@lucide/vue'
import type { RouteLocationRaw } from 'vue-router'

export type Reference = { label?: string } & (
  | { type: 'task'; taskId: number; termsVersion?: number }
  | { type: 'draft'; draftId: number; draftVersion?: number }
  | { type: 'post'; postId: number }
  | { type: 'user'; userId: number }
  | { type: 'notification'; notificationId: number }
  | { type: 'reply'; postId: number; replyId: number }
  | { type: 'application'; taskId: number; applicationId: number }
  | { type: 'proof'; taskId: number; proofId: number }
  | { type: 'negotiation'; taskId: number; negotiationId: number }
)

export const referenceKinds = {
  task: { icon: ClipboardList, name: '任务', hint: '搜索校园任务' },
  post: { icon: Newspaper, name: '帖子', hint: '搜索社区帖子' },
  user: { icon: UserRound, name: '同学', hint: '按昵称查找同学' },
  notification: { icon: Bell, name: '通知', hint: '从我的通知中选择' },
  draft: { icon: FilePenLine, name: '任务草稿', hint: '选择已保存的草稿' },
  reply: { icon: MessageSquare, name: '帖子回复', hint: '先选帖子，再选回复' },
  application: { icon: Hand, name: '接单申请', hint: '选择收到或发出的申请' },
  proof: { icon: ClipboardCheck, name: '交付凭证', hint: '从任务提交记录中选择' },
  negotiation: { icon: FileX2, name: '解除申请', hint: '选择任务的解除申请' }
}

export function parseReferenceLink(href: string): Reference | undefined {
  const match = /^cb:\/\/([a-z]+)\/([1-9]\d*)(?:\/([1-9]\d*))?(?:\?version=([1-9]\d*))?$/.exec(href)
  if (!match) return
  const [, type, parent, child, versionText] = match
  const id = Number(parent)
  if (!Number.isSafeInteger(id)) return
  if (versionText) {
    const version = Number(versionText)
    if (child || !Number.isSafeInteger(version)) return
    if (type === 'task') return { type, taskId: id, termsVersion: version }
    if (type === 'draft') return { type, draftId: id, draftVersion: version }
    return
  }
  if (child) {
    const childId = Number(child)
    if (!Number.isSafeInteger(childId)) return
    switch (type) {
      case 'reply': return { type, postId: id, replyId: childId }
      case 'application': return { type, taskId: id, applicationId: childId }
      case 'proof': return { type, taskId: id, proofId: childId }
      case 'negotiation': return { type, taskId: id, negotiationId: childId }
    }
    return
  }
  switch (type) {
    case 'task': return { type, taskId: id }
    case 'draft': return { type, draftId: id }
    case 'post': return { type, postId: id }
    case 'user': return { type, userId: id }
    case 'notification': return { type, notificationId: id }
  }
}

export function referenceKey(item: Reference) {
  switch (item.type) {
    case 'task': return 'task/' + item.taskId + (item.termsVersion ? '?version=' + item.termsVersion : '')
    case 'draft': return 'draft/' + item.draftId + (item.draftVersion ? '?version=' + item.draftVersion : '')
    case 'application': return 'application/' + item.taskId + '/' + item.applicationId
    case 'proof': return 'proof/' + item.taskId + '/' + item.proofId
    case 'negotiation': return 'negotiation/' + item.taskId + '/' + item.negotiationId
    case 'post': return 'post/' + item.postId
    case 'reply': return 'reply/' + item.postId + '/' + item.replyId
    case 'user': return 'user/' + item.userId
    case 'notification': return 'notification/' + item.notificationId
  }
}

export function referenceMarkdown(item: Reference) {
  const label = referenceLabel(item).replace(/[\\[\]]/g, '\\$&')
  return '[' + label + '](cb://' + referenceKey(item) + ')'
}

export function referenceParts(text: string): (string | Reference)[] {
  const parts: (string | Reference)[] = []
  let start = 0
  for (const match of text.matchAll(/\[((?:\\.|[^[\]\\\n])*)\]\((cb:\/\/[^\s)]+)\)/g)) {
    const item = parseReferenceLink(match[2])
    if (!item) continue
    if (match.index > start) parts.push(text.slice(start, match.index))
    parts.push(namedReference(item, match[1].replace(/\\([\\[\]])/g, '$1')))
    start = match.index + match[0].length
  }
  if (start < text.length) parts.push(text.slice(start))
  return parts
}

export function namedReference(item: Reference, title?: string | null): Reference {
  const text = Array.from(title?.trim().replace(/\s+/g, ' ') || '')
  if (!text.length) return item
  const label = text.length > 80 ? text.slice(0, 79).join('') + '…' : text.join('')
  return { ...item, label }
}

export function referenceLabel(item: Reference) {
  return item.label || referenceKinds[item.type].name
}

export function referenceRoute(item: Exclude<Reference, { type: 'notification' }>): RouteLocationRaw {
  switch (item.type) {
    case 'task': return { name: 'task-detail', params: { taskId: item.taskId } }
    case 'draft': return { name: 'task-draft-edit', params: { draftId: item.draftId } }
    case 'application': return { name: 'task-detail', params: { taskId: item.taskId }, query: { application: item.applicationId } }
    case 'proof': return { name: 'task-detail', params: { taskId: item.taskId }, query: { proof: item.proofId } }
    case 'negotiation': return { name: 'task-detail', params: { taskId: item.taskId }, query: { negotiation: item.negotiationId } }
    case 'post': return { name: 'post-detail', params: { postId: item.postId } }
    case 'reply': return { name: 'post-detail', params: { postId: item.postId }, query: { reply: item.replyId } }
    case 'user': return { name: 'user-profile', params: { userId: item.userId } }
  }
}
