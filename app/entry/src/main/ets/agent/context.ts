import type { Content, Reference } from './messages'
import type { TaskDetailView, TaskDraftView } from '../business/api'
import type { ThreadSource } from './assistantApi'

export function taskSource(task: TaskDetailView, displayed?: ReadonlySet<number>): ThreadSource {
  const submission = task.myRole && task.status === 'PENDING_CONFIRMATION' ? task.submissions?.[0] : undefined
  const ready = !submission?.attachments?.some(file => !file.id || !displayed?.has(file.id))
  return { title: task.title, taskId: task.id, termsVersion: task.termsVersion,
    proofId: ready ? submission?.proof?.id : undefined }
}

export function draftSource(item: TaskDraftView): ThreadSource {
  return { title: item.title || '未命名草稿', draftId: item.id, draftVersion: item.draftVersion }
}

export function sourcePrompts(focus?: string, source?: ThreadSource): string[] {
  const type = source?.attachments?.[0]?.reference.type
  if (type === 'post' || type === 'reply') return ['帮我梳理讨论要点', '有哪些信息需要核实？', '帮我起草一条回复']
  if (type === 'user') return ['帮我看看这位同学的合作记录', '这位同学发布过哪些任务？', '合作前适合先问什么？']
  if (type === 'notification') return ['这条通知需要我做什么？', '帮我查看相关进展', '有没有需要留意的期限？']
  if (focus === 'draft') return ['帮我检查这份草稿还缺什么', '帮我把任务说明写得更清楚', '怎样写验收要求？']
  if (focus === 'applicants') return ['帮我比较这些申请人', '整理大家的申请留言', '选人前还有哪些信息需要确认？']
  if (focus === 'fulfillment') return ['我接下来需要做什么？', '帮我核对交付和验收要求', '提醒我这项任务的关键时间']
  return ['帮我梳理这项任务的要求', '这项任务的时间和报酬是怎么约定的？', '接单前需要确认什么？']
}

export interface Attachment {
  label: string
  reference: Reference
}

export function sources(source?: ThreadSource): Attachment[] {
  if (!source) return []
  const { draftId, draftVersion, taskId, termsVersion, proofId, title } = source
  if (source.attachments) return source.attachments.slice()
  const refs: Reference[] = []
  if (draftId) refs.push({ type: 'draft', draftId, draftVersion })
  if (taskId) refs.push({ type: 'task', taskId, termsVersion })
  if (taskId && proofId) refs.push({ type: 'proof', taskId, proofId })
  return refs.map(reference => attachment(reference, title))
}

export function attachment(reference: Reference, title?: string): Attachment {
  const labels = { task: '任务', draft: '草稿', application: '申请', proof: '凭证', negotiation: '解除申请',
    post: '帖子', reply: '回复', user: '用户', notification: '通知' }
  const id = referenceId(reference)
  return { label: labels[reference.type] + ' · ' + (title || '#' + id), reference }
}

export function referenceId(ref: Reference): number {
  switch (ref.type) {
    case 'task': return ref.taskId
    case 'draft': return ref.draftId
    case 'application': return ref.applicationId
    case 'proof': return ref.proofId
    case 'negotiation': return ref.negotiationId
    case 'post': return ref.postId
    case 'reply': return ref.replyId
    case 'user': return ref.userId
    case 'notification': return ref.notificationId
  }
}

export interface DisplayBlock {
  text?: string
  image?: string
}

export function blocks(content: Content): DisplayBlock[] {
  if (typeof content === 'string') return [{ text: content }]
  return content.map(block => {
    if (block.type === 'text') return { text: block.text }
    const src = block.source
    if (src?.type !== 'data' || !/^image\/[a-z0-9.+-]+$/i.test(src.mimeType)) return { text: '图片不可用' }
    return { image: 'data:' + src.mimeType + ';base64,' + src.value }
  })
}
