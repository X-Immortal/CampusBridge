import type { Services } from '../business/session'
import { fields, identifier } from './cards'
import { activityText } from './history'
import { taskState } from '../business/format'

const writes = new Set(['create_task_draft', 'update_task_draft', 'delete_task_draft', 'publish_task_draft',
  'publish_task', 'edit_task', 'cancel_task', 'accept_task_directly', 'submit_task_application',
  'withdraw_task_application', 'select_task_applicant', 'extend_task_deadline', 'submit_completion_proof',
  'confirm_completion', 'reject_completion', 'request_task_release', 'handle_task_release', 'open_task_dispute',
  'add_dispute_evidence', 'submit_fulfillment_review'])

export function changesBusiness(name: string): boolean {
  return writes.has(name)
}

export interface ResultView {
  text: string
  taskId?: number
  postId?: number
  draftId?: number
  read?: () => Promise<ArrayBuffer>
  failed?: boolean
}

export function toolResult(api: Services, name: string, content: string, failed: boolean): ResultView {
  const data = fields(content)
  const message = typeof data.message === 'string' ? data.message : ''
  const taskId = identifier(data.taskId)
  const postId = identifier(data.postId)
  const proof = identifier(data.proofId)
  const file = identifier(data.fileId)
  const id = identifier(data.id)
  const user = identifier(data.userId)
  const conversation = identifier(data.conversationId)
  const image = identifier(data.messageId)
  if (data.outcome === 'unknown') return { text: '操作可能已生效，请先查看业务记录', failed: true, taskId, postId }
  if (failed || data.code || data.error) return { text: message || '操作未完成', failed: true, taskId, postId }
  if (name === 'read_completion_image' && taskId && proof && file) return { text: message, read: async () =>
    (await api.tasks.readCompletionImage(taskId, proof, file)).data }
  if (name === 'read_post_image' && postId && file) return { text: message, read: async () =>
    (await api.posts.readImage1(postId, file)).data }
  if (name === 'read_message_image' && conversation && image) return { text: message, read: async () =>
    (await api.chat.readMessageImage(conversation, image)).data }
  if (name === 'read_dispute_image' && id && file) return { text: message, read: async () =>
    (await api.disputes.image(id, file)).data }
  if (name === 'read_user_avatar' && user) return { text: message, read: async () => (await api.profile.readAvatar(user)).data }
  if ((name === 'publish_task' || name === 'publish_task_draft') && id && typeof data.status === 'string') {
    const amount = identifier(data.rewardAmount)
    const payment = data.rewardType === 'ONLINE' && amount && ['OPEN', 'PENDING_REVIEW'].includes(data.status)
      ? ' · 已冻结 ' + amount + ' 积分' : ''
    return { text: taskState(data.status) + payment, taskId: id }
  }
  if (id && (name === 'create_task_draft' || name === 'update_task_draft')) return { text: '已存入个人草稿箱', draftId: id }
  if (id && name === 'publish_community_post') return { text: data.status === 'PENDING_REVIEW' ? '帖子待审核' : '帖子已发布', postId: id }
  if (name === 'confirm_completion') return { text: '已验收', taskId }
  if (name === 'reject_completion') return { text: '已退回补交', taskId }
  if (name === 'select_task_applicant' && data.status === 'ACCEPTED') return { text: '已选定接单人', taskId }
  const plain = !/^[\s]*[\[{]/.test(content) && content !== 'null' ? content : ''
  const label = activityText(name)
  return { text: message || plain || (label === '正在处理' ? '已完成操作' : label.replace(/^正在/, '已')), taskId, postId }
}
