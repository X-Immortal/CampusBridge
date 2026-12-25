import type { ContentItemView } from '../business/api'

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
export function updateReaction(item: ContentItemView | undefined, change: Reaction): void {
  if (!item || item.itemType !== 'POST' || item.sourceId !== change.postId) return
  if (change.like) {
    item.likeCount = change.count
    item.viewerLiked = change.active
  } else {
    item.markCount = change.count
    item.viewerMarked = change.active
  }
}
