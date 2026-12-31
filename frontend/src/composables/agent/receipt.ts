import type { RouteLocationRaw } from 'vue-router'
import type { AgentSchema } from '@/api/agent'

const titles: Record<string, string> = {
  ls: '浏览资料', glob: '查找资料', grep: '检索资料', read_file: '阅读资料',
  read_user_avatar: '查看用户头像', read_message_image: '查看私聊图片', read_post_image: '查看帖子图片',
  read_completion_image: '查看交付凭证图片', read_dispute_image: '查看争议举证图片',
  list_conversations: '查询私信', list_messages: '查询聊天记录', get_dispute_detail: '查看争议详情',
  get_my_profile: '查询个人资料', get_my_points: '查询积分账户', get_my_verification: '查询实名进度',
  get_user_public_profile: '查看用户主页', list_user_following: '查询关注', list_user_followers: '查询粉丝',
  list_user_reviews: '查询合作评价', search_users_by_nickname: '查找用户', list_notifications: '查询通知',
  get_notification: '查看通知', get_unread_count: '查询未读数', get_pending_task_count: '查询待办数',
  list_pending_tasks: '查询待办', list_my_task_drafts: '查询草稿箱', get_task_draft: '查看任务草稿',
  create_task_draft: '保存任务草稿', update_task_draft: '修改任务草稿', delete_task_draft: '删除任务草稿',
  publish_task_draft: '发布草稿', publish_task: '发布任务', edit_task: '编辑任务', cancel_task: '取消任务',
  search_open_tasks: '查找任务', get_task_detail: '查看任务详情', list_my_tasks: '查询我的任务',
  list_my_applications: '查询我的申请', list_task_applications: '查询接单申请', accept_task_directly: '直接接单',
  submit_task_application: '提交接单申请', withdraw_task_application: '撤回接单申请', select_task_applicant: '选定接单人',
  extend_task_deadline: '延长交付期限', submit_completion_proof: '提交完成凭证', confirm_completion: '确认验收',
  reject_completion: '退回凭证', request_task_release: '申请解除任务', handle_task_release: '处理解除申请',
  open_task_dispute: '发起争议', add_dispute_evidence: '补充举证', get_task_reviews: '查看评价',
  submit_fulfillment_review: '提交评价', search_community_posts: '搜索帖子', get_post_detail: '查看帖子',
  locate_post_reply: '定位回复', list_post_replies: '查询回复', list_reply_children: '查询评论',
  publish_community_post: '发布帖子', reply_to_post: '回复帖子', show_ui: '生成界面',
  ask_user: '整理问题', open_canvas: '打开编辑区', get_canvas: '查看编辑区', update_canvas: '更新编辑区'
}

export function toolTitle(name?: string) {
  return name && Object.hasOwn(titles, name) ? titles[name] : '助手操作'
}

type Data = Record<string, unknown>

function isId(value: unknown): value is number {
  return typeof value === 'number' && Number.isSafeInteger(value) && value > 0
}

function imagePath(name: string, data: Data) {
  const { userId, conversationId, messageId, postId, fileId, taskId, proofId, id } = data
  switch (name) {
    case 'read_user_avatar': return isId(userId) ? '/api/v1/users/' + userId + '/avatar' : undefined
    case 'read_message_image': return [conversationId, messageId].every(isId) ? `/api/v1/conversations/${conversationId}/messages/${messageId}/image` : undefined
    case 'read_post_image': return [postId, fileId].every(isId) ? `/api/v1/posts/${postId}/images/${fileId}` : undefined
    case 'read_completion_image': return [taskId, proofId, fileId].every(isId) ? `/api/v1/tasks/${taskId}/completion/${proofId}/images/${fileId}` : undefined
    case 'read_dispute_image': return [id, fileId].every(isId) ? `/api/v1/disputes/${id}/images/${fileId}` : undefined
  }
}

function savedRecord(name: string, data: Data): { label: string; to: RouteLocationRaw } | undefined {
  const { id, postId } = data
  if (!isId(id)) return
  switch (name) {
    case 'create_task_draft':
    case 'update_task_draft':
      return { label: '查看草稿', to: { name: 'task-draft-edit', params: { draftId: id } } }
    case 'publish_task':
    case 'publish_task_draft':
    case 'edit_task':
      return { label: '查看任务', to: { name: 'task-detail', params: { taskId: id } } }
    case 'publish_community_post':
      return { label: '查看帖子', to: { name: 'post-detail', params: { postId: id } } }
    case 'reply_to_post':
      if (isId(postId)) return { label: '查看回复', to: { name: 'post-detail', params: { postId }, query: { reply: id } } }
  }
}

function recordRoute(name: string, data: Data): RouteLocationRaw {
  if (isId(data.taskId)) return { name: 'task-detail', params: { taskId: data.taskId } }
  if (isId(data.postId)) return { name: 'post-detail', params: { postId: data.postId } }
  if (name === 'add_dispute_evidence' && isId(data.id)) return { name: 'dispute-detail', params: { disputeId: data.id } }
  if (name.includes('draft')) return { name: 'task-drafts' }
  if (name.includes('post')) return { name: 'my-posts' }
  if (name.includes('application')) return { name: 'task-applications' }
  return { name: 'my-tasks' }
}

export function receipt(result: AgentSchema<'ToolResultItem'>, call?: AgentSchema<'ToolCallItem'>) {
  let value: unknown
  try { value = JSON.parse(result.content) } catch { value = result.content }
  const data: Data = value && typeof value === 'object' && !Array.isArray(value) ? value as Data : {}
  const name = call?.name ?? ''
  const failed = result.status === 'error' || (!!data.code && data.code !== 'SUCCESS')
  const unknown = data.outcome === 'unknown'
  const image = !failed && !unknown ? imagePath(name, data) : undefined
  const plain = typeof value === 'string'
  const message = typeof data.message === 'string' && (failed || unknown || image) ? data.message : ''
  const text = typeof value === 'string' ? value : message
  const errors = Array.isArray(data.errors)
    ? data.errors.flatMap(error => typeof error?.message === 'string' ? [error.message] : [])
    : []
  const fields = Object.entries(data).filter(([key, field]) =>
    field != null && !['outcome', 'code', 'avatarUrl', 'coverUrl', 'authorAvatarUrl'].includes(key)
    && !(text && key === 'message') && (typeof field !== 'object' || (Array.isArray(field) && field.length && field.every(v => typeof v === 'string')))
  )
  return {
    plain, text, failed, unknown, image, errors,
    fields: fields.length ? Object.fromEntries(fields) : typeof value === 'number' ? value : undefined,
    record: !failed && !unknown ? savedRecord(name, data) : undefined,
    route: recordRoute(name, call?.arguments ?? data)
  }
}
