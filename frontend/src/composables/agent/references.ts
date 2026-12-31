import type { RouteLocationRaw } from 'vue-router'
import type { Reference } from '@/api/agent'

export function referenceLabel(item: Reference) {
  switch (item.type) {
    case 'task': return '任务 #' + item.taskId
    case 'draft': return '草稿 #' + item.draftId
    case 'application': return '接单申请 #' + item.applicationId
    case 'proof': return '交付凭证 #' + item.proofId
    case 'negotiation': return '解除申请 #' + item.negotiationId
    case 'post': return '帖子 #' + item.postId
    case 'reply': return '回复 #' + item.replyId
    case 'user': return '用户 #' + item.userId
    case 'notification': return '通知 #' + item.notificationId
  }
}

export function referenceRoute(item: Reference): RouteLocationRaw {
  switch (item.type) {
    case 'task': return { name: 'task-detail', params: { taskId: item.taskId } }
    case 'draft': return { name: 'task-draft-edit', params: { draftId: item.draftId } }
    case 'application': return { name: 'task-detail', params: { taskId: item.taskId }, query: { application: item.applicationId } }
    case 'proof': return { name: 'task-detail', params: { taskId: item.taskId }, query: { proof: item.proofId } }
    case 'negotiation': return { name: 'task-detail', params: { taskId: item.taskId }, query: { negotiation: item.negotiationId } }
    case 'post': return { name: 'post-detail', params: { postId: item.postId } }
    case 'reply': return { name: 'post-detail', params: { postId: item.postId }, query: { reply: item.replyId } }
    case 'user': return { name: 'user-profile', params: { userId: item.userId } }
    case 'notification': return { name: 'message-notifications', query: { notification: item.notificationId } }
  }
}
