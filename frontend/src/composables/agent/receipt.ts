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
  return (name && titles[name]) || '助手操作'
}

type Data = Record<string, unknown>

function imagePath(name: string, data: Data) {
  const { userId, conversationId, messageId, postId, fileId, taskId, proofId, id } = data
  switch (name) {
    case 'read_user_avatar': return '/api/v1/users/' + userId + '/avatar'
    case 'read_message_image': return `/api/v1/conversations/${conversationId}/messages/${messageId}/image`
    case 'read_post_image': return `/api/v1/posts/${postId}/images/${fileId}`
    case 'read_completion_image': return `/api/v1/tasks/${taskId}/completion/${proofId}/images/${fileId}`
    case 'read_dispute_image': return `/api/v1/disputes/${id}/images/${fileId}`
  }
}

function recordRoute(name: string, data: Data): RouteLocationRaw {
  if (Number.isInteger(data.taskId)) return { name: 'task-detail', params: { taskId: Number(data.taskId) } }
  if (Number.isInteger(data.postId)) return { name: 'post-detail', params: { postId: Number(data.postId) } }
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
  const text = typeof value === 'string' ? value : typeof data.message === 'string' ? data.message : ''
  return {
    value, text, failed, unknown,
    image: !failed && text ? imagePath(name, data) : undefined,
    route: recordRoute(name, call?.arguments ?? data)
  }
}
