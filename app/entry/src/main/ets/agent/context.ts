import type { TaskDetailView, TaskDraftView } from '../business/api'
import type { ThreadDetail, ThreadSource } from './assistantApi'

export function taskSource(task: TaskDetailView, displayed?: ReadonlySet<number>): ThreadSource {
  const submission = task.myRole && task.status === 'PENDING_CONFIRMATION' ? task.submissions?.[0] : undefined
  const ready = !submission?.attachments?.some(file => !file.id || !displayed?.has(file.id))
  return { title: task.title, taskId: task.id, termsVersion: task.termsVersion,
    proofId: ready ? submission?.proof?.id : undefined }
}

export function draftSource(item: TaskDraftView): ThreadSource {
  return { title: item.title || '未命名草稿', draftId: item.id, draftVersion: item.draftVersion }
}

export function sourcePrompts(focus?: string): string[] {
  if (focus === 'draft') return ['帮我检查这份草稿还缺什么', '帮我把任务说明写得更清楚', '怎样写验收要求？']
  if (focus === 'applicants') return ['帮我比较这些申请人', '整理大家的申请留言', '选人前还有哪些信息需要确认？']
  if (focus === 'fulfillment') return ['我接下来需要做什么？', '帮我核对交付和验收要求', '提醒我这项任务的关键时间']
  return ['帮我梳理这项任务的要求', '这项任务的时间和报酬是怎么约定的？', '接单前需要确认什么？']
}

export function stillRelevant(source: ThreadSource, thread: ThreadDetail): boolean {
  if (source.draftId) return thread.activeDraftId === source.draftId
  return !!source.taskId && thread.activeTaskContext?.taskId === source.taskId
}
