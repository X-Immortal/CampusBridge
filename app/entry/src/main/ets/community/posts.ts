import { codePointCount } from '../business/format'
import type { FeedItem } from '../business/format'
import type { FileView, PostView, UpdatePostRequest } from '../business/api'

export const postFilters = ['PUBLISHED', 'PENDING_REVIEW', 'REJECTED', 'CLOSED', 'HIDDEN'] as const
const postLabels: Record<string, string> = {
  PUBLISHED: '已发布', PENDING_REVIEW: '待审核', REJECTED: '审核驳回', CLOSED: '已关闭评论',
  HIDDEN: '已隐藏', DELETED: '已删除'
}

export function postStatus(status = ''): string {
  return postLabels[status] ?? ''
}

export function canInteract(status?: string): boolean {
  return status === 'PUBLISHED' || status === 'CLOSED'
}

export interface Reaction {
  postId: number
  like: boolean
  active: boolean
  count: number
}

// 切换栏目、滚动到屏幕外时卡片会重建，列表也要保留最新的互动结果。
export function updateReaction(item: FeedItem | undefined, change: Reaction): void {
  if (!item || item.itemType !== 'POST' || item.sourceId !== change.postId) return
  if (change.like) {
    item.likeCount = change.count
    item.viewerLiked = change.active
  } else {
    item.markCount = change.count
    item.viewerMarked = change.active
  }
}

export function editable(post: PostView, owner: number): boolean {
  return !!owner && post.authorId === owner && (canInteract(post.status) || post.status === 'REJECTED')
}

export function statusMessage(status?: string): string {
  if (status === 'PENDING_REVIEW') return '帖子审核中，暂未公开。'
  if (status === 'REJECTED') return '帖子未通过审核，可修改后重新提交。'
  if (status === 'HIDDEN') return '帖子已隐藏，其他人无法查看。'
  return ''
}

export function topicText(value: string): string {
  return value.trim().replace(/^#+/, '').trim()
}

export function topicError(tags: string[], value: string): string {
  const topic = topicText(value)
  if (!topic || tags.includes(topic)) return ''
  if (codePointCount(topic) > 20) return '每个话题最多 20 字'
  return tags.length >= 5 ? '最多添加 5 个话题' : ''
}

export interface PostIssue {
  field: 'title' | 'body'
  message: string
}

export function postError(title: string, content: string): PostIssue | undefined {
  if (!title.trim() || title.length > 100) return { field: 'title', message: '请填写标题，最多 100 字' }
  if (!content.trim() || content.length > 5000) return { field: 'body', message: '请填写正文，最多 5000 字' }
  return
}

export interface PostSubmission {
  data: UpdatePostRequest
  uploads: string[]
}

export function submission(title: string, content: string, tags: string[], saved: FileView[], paths: string[]): PostSubmission {
  const data: UpdatePostRequest = { title: title.trim(), content: content.trim(), tags }
  const original = new Map(saved.map(file => [file.fileUrl, file.id]))
  const ids: number[] = []
  const uploads: string[] = []
  for (const path of paths) {
    const id = original.get(path)
    if (id) ids.push(id)
    else uploads.push(path)
  }
  if (saved.length && (ids.length !== saved.length || ids.some((id, index) => saved[index]?.id !== id))) {
    data.keepFileIds = ids
  }
  return { data, uploads }
}
