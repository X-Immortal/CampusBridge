import type { Services } from '../business/session'
import { fields, identifier } from './cards'
import { activityText } from './history'
import { taskState } from '../business/format'
import { postStatus } from '../community/posts'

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
  records?: 'posts' | 'published' | 'applications' | 'drafts' | 'accepted'
  read?: () => Promise<ArrayBuffer>
  failed?: boolean
}

const completed: Record<string, string> = {
  cancel_task: '已取消任务', delete_task_draft: '已删除草稿', edit_task: '已更新任务约定',
  accept_task_directly: '已接单', submit_task_application: '已提交接单申请', withdraw_task_application: '已撤回申请',
  select_task_applicant: '已选定接单人', extend_task_deadline: '已延长交付期限', submit_completion_proof: '已提交完成凭证',
  confirm_completion: '已验收', reject_completion: '已退回补交', request_task_release: '已申请解除任务',
  handle_task_release: '已处理解除申请', open_task_dispute: '已发起履约争议', add_dispute_evidence: '已补充举证',
  submit_fulfillment_review: '已提交履约评价', reply_to_post: '已提交回复'
}

function records(name: string): ResultView['records'] {
  if (name === 'publish_community_post' || name === 'reply_to_post') return 'posts'
  if (name === 'publish_task' || name === 'publish_task_draft') return 'published'
  if (name === 'withdraw_task_application' || name === 'submit_task_application') return 'applications'
  if (name.endsWith('_task_draft')) return 'drafts'
  return changesBusiness(name) ? 'accepted' : undefined
}

export function toolResult(api: Services, name: string, content: string, failed: boolean, args?: object): ResultView {
  const data = fields(content)
  const input = fields(args)
  const message = typeof data.message === 'string' ? data.message : ''
  const taskId = identifier(data.taskId) ?? identifier(input.taskId)
  const postId = identifier(data.postId) ?? identifier(input.postId)
  const proof = identifier(data.proofId)
  const file = identifier(data.fileId)
  const id = identifier(data.id)
  const user = identifier(data.userId)
  const conversation = identifier(data.conversationId)
  const image = identifier(data.messageId)
  const plain = !/^[\s]*[\[{]/.test(content) && content !== 'null' ? content : ''
  if (data.outcome === 'unknown') return { text: '操作可能已生效，请先查看业务记录', failed: true,
    taskId, postId, records: !taskId && !postId ? records(name) : undefined }
  if (failed || (data.code && data.code !== 'SUCCESS') || data.error) {
    return { text: message || plain || '操作未完成', failed: true, taskId, postId, draftId: identifier(input.draftId) }
  }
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
    return { text: (taskState(data.status) || '已提交任务') + payment, taskId: id }
  }
  if (id && (name === 'create_task_draft' || name === 'update_task_draft')) return { text: '已存入个人草稿箱', draftId: id }
  if (id && name === 'publish_community_post') {
    return { text: '帖子' + (postStatus(typeof data.status === 'string' ? data.status : '') || '已提交'), postId: id }
  }
  const label = activityText(name)
  return { text: completed[name] || plain || (label === '正在处理' ? '已收到处理结果' : label.replace(/^正在/, '已')), taskId, postId }
}
