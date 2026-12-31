import type { Services } from '../business/session'
import type { TaskCandidateView } from '../business/api'
import type { ThreadSource } from './assistantApi'
import { attachment, type Attachment, referenceId } from './context'
import type { Reference } from './messages'

export const categories = ['公开任务', '我的任务', '草稿', '帖子', '用户', '通知']
export interface Choices {
  items: Attachment[]
  more: boolean
}

export function key(item: Attachment): string {
  return item.reference.type + ':' + referenceId(item.reference)
}

export function toggle(selected: Attachment[], item: Attachment): Attachment[] {
  return selected.some(other => key(other) === key(item))
    ? selected.filter(other => key(other) !== key(item)) : selected.concat(item)
}

export function applicants(taskId: number, people: TaskCandidateView[]): ThreadSource {
  return { title: '接单申请', attachments: people.map(person =>
    attachment({ type: 'application', taskId, applicationId: person.applicationId }, person.nickname || person.message)) }
}

export async function search(api: Services, category: string, query: string, page: number,
  parent?: Reference): Promise<Choices> {
  const size = 20
  const term = query.trim() || undefined
  function result(items: Attachment[], total = 0): Choices {
    return { items, more: page * size < total }
  }
  if (parent?.type === 'task') {
    const taskId = parent.taskId
    const task = (await api.tasks.getTaskDetail(taskId)).data.data
    if (!task) return result([])
    const items: Attachment[] = []
    if (task.myRole === 'REQUESTER' && task.matchingMode === 'APPLICATION' && task.candidateCount) {
      const people = (await api.applications.listApplications(taskId)).data.data ?? []
      for (const person of people) items.push(attachment({ type: 'application', taskId,
        applicationId: person.applicationId }, [person.nickname, person.message].filter(Boolean).join(' · ')))
    }
    for (const { proof } of task.submissions ?? []) items.push(attachment({ type: 'proof', taskId,
      proofId: proof.id }, proof.description))
    for (const item of task.negotiations ?? []) items.push(attachment({ type: 'negotiation', taskId,
      negotiationId: item.id }, item.reason))
    return result(items)
  }
  if (parent?.type === 'post' || parent?.type === 'reply') {
    const postId = parent.postId
    const list = (parent.type === 'post' ? await api.posts.listReplies(postId, page, size)
      : await api.posts.listChildren(postId, parent.replyId, page, size)).data.data
    return result((list?.items ?? []).map(r => attachment({ type: 'reply', postId, replyId: r.id },
      [r.authorName, r.content].filter(Boolean).join(' · '))), list?.total)
  }
  switch (category) {
    case '我的任务':
    case '公开任务': {
      const list = (category === '我的任务'
        ? await api.tasks.listMyTasks(undefined, undefined, term, undefined, undefined, undefined, 'NEWEST', page, size)
        : await api.tasks.listTasks(term, undefined, undefined, undefined, 'NEWEST', page, size)).data.data
      return result((list?.items ?? []).map(task => attachment({ type: 'task', taskId: task.id,
        termsVersion: task.termsVersion }, task.title)), list?.total)
    }
    case '草稿': {
      const list = (await api.tasks.pageTaskDrafts(term, 'NEWEST', page, size)).data.data
      return result((list?.items ?? []).map(d => attachment({ type: 'draft', draftId: d.id, draftVersion: d.draftVersion },
        d.title ?? '未命名草稿')), list?.total)
    }
    case '帖子': {
      const list = (await api.posts.listPosts(term, undefined, 'PUBLISHED', page, size)).data.data
      return result((list?.items ?? []).map(p => attachment({ type: 'post', postId: p.id }, p.title)), list?.total)
    }
    case '用户': {
      const list = (await api.profile.searchUsers(term, page, size)).data.data
      return result((list?.items ?? []).map(u => attachment({ type: 'user', userId: u.userId }, u.nickname)), list?.total)
    }
    case '通知': {
      const list = (await api.notifications.list1(undefined, undefined, undefined, term, page, size)).data.data
      return result((list?.items ?? []).map(n => attachment({ type: 'notification', notificationId: n.id },
        n.subjectTitle || n.title)), list?.total)
    }
    default: return result([])
  }
}
