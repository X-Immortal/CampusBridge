import { listMyTasks, searchUsers } from '@/api/account'
import type { Reference } from '@/composables/references'
import { listReplies, listReplyChildren } from '@/api/community'
import { listContent } from '@/api/discovery'
import { listNotifications } from '@/api/notification'
import { getTaskDetail, listApplications, pageMyApplications, pageTaskDrafts } from '@/api/task'
import { formatDateTime } from '@/composables/presentation'

export type ReferenceOption = {
  target: Reference
  title: string
  detail?: string | null
  children?: number
  avatar?: string | null
}

export type ReferenceScope = 'campus' | 'mine' | 'received' | 'sent'

type Page<T> = { items: T[]; total: number; page: number; size: number }

function options<T>(result: Page<T>, project: (item: T) => ReferenceOption): Page<ReferenceOption> {
  return { ...result, items: result.items.map(project) }
}

function records(items: ReferenceOption[]): Page<ReferenceOption> {
  return { items, total: items.length, page: 1, size: items.length || 1 }
}

export async function referenceOptions(
  kind: Reference['type'], parent: Reference | undefined, scope: ReferenceScope,
  params: { page: number; size: number; keyword?: string }
): Promise<Page<ReferenceOption>> {
  if (parent?.type === 'task') {
    const { taskId } = parent
    if (kind === 'application') {
      const candidates = await listApplications(taskId)
      return records(candidates.map(item => ({
        target: { type: 'application', taskId, applicationId: item.applicationId },
        title: item.nickname || '申请人', detail: item.message, avatar: item.avatarUrl
      })))
    }
    const task = await getTaskDetail(taskId)
    if (kind === 'proof') {
      return records((task.submissions ?? []).map(({ proof }) => ({
        target: { type: 'proof', taskId, proofId: proof.id },
        title: proof.description || '交付凭证', detail: formatDateTime(proof.submittedAt)
      })))
    }
    return records((task.negotiations ?? []).map(item => ({
      target: { type: 'negotiation', taskId, negotiationId: item.id },
      title: item.reason, detail: formatDateTime(item.createdAt)
    })))
  }
  if (parent?.type === 'post' || parent?.type === 'reply') {
    const { postId } = parent
    const paging = { page: params.page, size: params.size }
    const result = parent.type === 'post'
      ? await listReplies(postId, paging)
      : await listReplyChildren(postId, parent.replyId, paging)
    return options(result, item => ({
      target: { type: 'reply', postId, replyId: item.id },
      title: item.content, detail: item.authorName, children: parent.type === 'post' ? item.childCount : 0
    }))
  }
  if ((kind === 'task' && scope === 'mine') || kind === 'proof' || kind === 'negotiation' ||
      (kind === 'application' && scope === 'received')) {
    return options(await listMyTasks({ ...params, role: kind === 'application' ? 'REQUESTER' : undefined }), item => ({
      target: { type: 'task', taskId: item.id, termsVersion: item.termsVersion },
      title: item.title, detail: kind === 'application' ? (item.candidateCount ?? 0) + ' 份有效申请' : formatDateTime(item.createdAt)
    }))
  }
  switch (kind) {
    case 'task':
    case 'post':
    case 'reply': {
      const result = await listContent({ ...params, itemTypes: [kind === 'task' ? 'TASK' : 'POST'] })
      return options(result, item => ({
        target: item.itemType === 'TASK' ? { type: 'task', taskId: item.sourceId } : { type: 'post', postId: item.sourceId },
        title: item.title, detail: item.authorName
      }))
    }
    case 'user':
      return options(await searchUsers(params), item => ({
        target: { type: 'user', userId: item.userId }, title: item.nickname, avatar: item.avatarUrl,
        detail: [item.college, item.campus].filter(Boolean).join(' · ')
      }))
    case 'draft':
      return options(await pageTaskDrafts(params), item => ({
        target: { type: 'draft', draftId: item.id, draftVersion: item.draftVersion },
        title: item.title || '未命名草稿', detail: formatDateTime(item.updatedAt)
      }))
    case 'notification':
      return options(await listNotifications(params), item => ({
        target: { type: 'notification', notificationId: item.id },
        title: item.title, detail: item.subjectTitle || item.content
      }))
    case 'application':
      return options(await pageMyApplications(params), ({ application, task }) => ({
        target: { type: 'application', taskId: application.taskId, applicationId: application.id },
        title: task?.title || '我的接单申请', detail: application.message
      }))
  }
}

export type ReferenceGroup = { kind: Reference['type']; items: ReferenceOption[]; failed: boolean }

export async function searchReferences(
  query: string, kinds: readonly Reference['type'][] = ['task', 'post', 'user', 'notification', 'draft']
): Promise<ReferenceGroup[]> {
  const results = await Promise.allSettled(kinds.map(kind =>
    referenceOptions(kind, undefined, 'campus', { page: 1, size: 2, keyword: query })
  ))
  return results.map((result, i) => ({
    kind: kinds[i],
    items: result.status === 'fulfilled' ? result.value.items : [],
    failed: result.status === 'rejected'
  }))
}
