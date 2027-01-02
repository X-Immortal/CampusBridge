import type { Component } from 'vue'
import {
  Ban, Bell, CalendarClock, CircleAlert, ClipboardList, Coins, FilePenLine, FileText, FolderOpen,
  Image, MessageCircle, PanelRight, Search, Send, Star, Trash2, UserRound, Users, Wrench
} from '@lucide/vue'
import type { RouteLocationRaw } from 'vue-router'
import { referenceRoute } from '../references'
import type { AgentSchema } from '@/api/agent'

const actions = {
  create_task_draft: { title: '保存任务草稿', icon: FilePenLine },
  update_task_draft: { title: '修改任务草稿', icon: FilePenLine },
  delete_task_draft: { title: '删除任务草稿', icon: Trash2 },
  publish_task_draft: { title: '发布草稿', icon: Send },
  publish_task: { title: '发布任务', icon: Send },
  edit_task: { title: '编辑任务', icon: FilePenLine },
  cancel_task: { title: '取消任务', icon: Ban },
  accept_task_directly: { title: '直接接单', icon: ClipboardList },
  submit_task_application: { title: '提交接单申请', icon: Send },
  withdraw_task_application: { title: '撤回接单申请', icon: Ban },
  select_task_applicant: { title: '选定接单人', icon: ClipboardList },
  extend_task_deadline: { title: '延长交付期限', icon: CalendarClock },
  submit_completion_proof: { title: '提交完成凭证', icon: Send },
  confirm_completion: { title: '确认验收', icon: ClipboardList },
  reject_completion: { title: '退回凭证', icon: Ban },
  request_task_release: { title: '申请解除任务', icon: Ban },
  handle_task_release: { title: '处理解除申请', icon: Ban },
  open_task_dispute: { title: '发起争议', icon: FilePenLine },
  add_dispute_evidence: { title: '补充举证', icon: FilePenLine },
  submit_fulfillment_review: { title: '提交评价', icon: Star },
  publish_community_post: { title: '发布帖子', icon: Send },
  reply_to_post: { title: '回复帖子', icon: MessageCircle }
}

const tools: Record<string, { title: string; icon: Component }> = {
  ...actions,
  ls: { title: '浏览资料', icon: FolderOpen },
  glob: { title: '查找资料', icon: Search },
  grep: { title: '检索资料', icon: Search },
  read_file: { title: '阅读资料', icon: FileText },
  read_user_avatar: { title: '查看用户头像', icon: Image },
  read_message_image: { title: '查看私聊图片', icon: Image },
  read_post_image: { title: '查看帖子图片', icon: Image },
  read_completion_image: { title: '查看交付凭证图片', icon: Image },
  read_dispute_image: { title: '查看争议举证图片', icon: Image },
  list_conversations: { title: '查询私信', icon: MessageCircle },
  list_messages: { title: '查询聊天记录', icon: MessageCircle },
  get_dispute_detail: { title: '查看争议详情', icon: FileText },
  get_my_profile: { title: '查询个人资料', icon: UserRound },
  get_my_points: { title: '查询积分账户', icon: Coins },
  get_my_verification: { title: '查询实名进度', icon: UserRound },
  get_user_public_profile: { title: '查看用户主页', icon: UserRound },
  list_user_following: { title: '查询关注', icon: Users },
  list_user_followers: { title: '查询粉丝', icon: Users },
  list_user_reviews: { title: '查询合作评价', icon: Star },
  search_users_by_nickname: { title: '查找用户', icon: Search },
  list_notifications: { title: '查询通知', icon: Bell },
  get_notification: { title: '查看通知', icon: Bell },
  get_unread_count: { title: '查询未读数', icon: Bell },
  get_pending_task_count: { title: '查询待办数', icon: ClipboardList },
  list_pending_tasks: { title: '查询待办', icon: ClipboardList },
  list_my_task_drafts: { title: '查询草稿箱', icon: FolderOpen },
  get_task_draft: { title: '查看任务草稿', icon: FileText },
  search_open_tasks: { title: '查找任务', icon: Search },
  get_task_detail: { title: '查看任务详情', icon: ClipboardList },
  list_my_tasks: { title: '查询我的任务', icon: ClipboardList },
  list_my_applications: { title: '查询我的申请', icon: ClipboardList },
  list_task_applications: { title: '查询接单申请', icon: ClipboardList },
  get_task_reviews: { title: '查看评价', icon: Star },
  search_community_posts: { title: '搜索帖子', icon: Search },
  get_post_detail: { title: '查看帖子', icon: FileText },
  locate_post_reply: { title: '定位回复', icon: Search },
  list_post_replies: { title: '查询回复', icon: MessageCircle },
  list_reply_children: { title: '查询评论', icon: MessageCircle },
  search_memories: { title: '查找记忆', icon: Search },
  add_memory: { title: '添加记忆', icon: FilePenLine },
  update_memory: { title: '更新记忆', icon: FilePenLine },
  delete_memory: { title: '删除记忆', icon: Trash2 },
  show_ui: { title: '生成界面', icon: PanelRight },
  ask_user: { title: '整理问题', icon: MessageCircle },
  list_canvases: { title: '查询画布列表', icon: PanelRight },
  open_canvas: { title: '打开编辑区', icon: PanelRight },
  get_canvas: { title: '查看编辑区', icon: PanelRight },
  update_canvas: { title: '更新编辑区', icon: FilePenLine }
}

export function isBusinessAction(name: string) {
  return Object.hasOwn(actions, name)
}

export function toolDisplay(name: string) {
  return Object.hasOwn(tools, name) ? tools[name] : { title: '助手操作', icon: Wrench }
}

type Data = Record<string, unknown>

function isData(value: unknown): value is Data {
  return !!value && typeof value === 'object' && !Array.isArray(value)
}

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

function relatedRecord(name: string, data: Data): { label: string; to: RouteLocationRaw } | undefined {
  if (name === 'get_post_detail' && isData(data.post)) data = data.post
  const { id, postId, title } = data
  if (!isId(id)) return
  switch (name) {
    case 'get_post_detail':
      if (typeof title === 'string' && title) return { label: title, to: referenceRoute({ type: 'post', postId: id }) }
      return
    case 'get_task_detail':
      if (typeof title === 'string' && title) return { label: title, to: referenceRoute({ type: 'task', taskId: id }) }
      return
    case 'create_task_draft':
    case 'update_task_draft':
      return { label: '查看草稿', to: referenceRoute({ type: 'draft', draftId: id }) }
    case 'publish_task':
    case 'publish_task_draft':
    case 'edit_task':
      return { label: '查看任务', to: referenceRoute({ type: 'task', taskId: id }) }
    case 'publish_community_post':
      return { label: '查看帖子', to: referenceRoute({ type: 'post', postId: id }) }
    case 'reply_to_post':
      if (isId(postId)) return { label: '查看回复', to: referenceRoute({ type: 'reply', postId, replyId: id }) }
  }
}

function recordRoute(name: string, data: Data): RouteLocationRaw {
  if (isId(data.taskId)) return referenceRoute({ type: 'task', taskId: data.taskId })
  if (isId(data.postId)) return referenceRoute({ type: 'post', postId: data.postId })
  if (name === 'add_dispute_evidence' && isId(data.id)) return { name: 'dispute-detail', params: { disputeId: data.id } }
  if (name.includes('draft')) return { name: 'task-drafts' }
  if (name.includes('post')) return { name: 'my-posts' }
  if (name.includes('application')) return { name: 'task-applications' }
  return { name: 'my-tasks' }
}

function querySummary(name: string, value: unknown, data: Data, keyword: unknown) {
  if (!Object.hasOwn(tools, name)) return '助手操作已完成'
  if (typeof value === 'string') return value
  if (name === 'get_unread_count' && typeof data.unreadCount === 'number') return `未读通知 ${data.unreadCount} 条`
  if (name === 'get_pending_task_count' && typeof value === 'number') return `待办任务 ${value} 项`
  const { title } = toolDisplay(name)
  if (Array.isArray(data.items) && typeof data.total === 'number') {
    const term = typeof keyword === 'string' && keyword ? `「${keyword}」` : ''
    return `${title}${term} · 共 ${data.total} 条`
  }
  return '已' + title
}

const receiptFields = [
  'title', 'status', 'category', 'matchingMode', 'rewardType', 'rewardAmount', 'rewardDescription',
  'campus', 'deliveryLocation', 'recruitmentDeadline', 'deliveryDeadline', 'completionStandard',
  'description', 'content', 'message', 'reason', 'cancellationReason', 'rejectReason', 'rating', 'comment',
  'createdAt', 'updatedAt', 'acceptedAt', 'submittedAt', 'completedAt', 'cancelledAt'
]

export function receipt(result: AgentSchema<'ToolResultItem'>, call?: AgentSchema<'ToolCallItem'>) {
  let value: unknown
  try { value = JSON.parse(result.content) } catch { value = result.content }
  const data = isData(value) ? value : {}
  const name = call?.name ?? ''
  const { title, icon } = toolDisplay(name)
  const action = isBusinessAction(name)
  const unknown = data.outcome === 'unknown'
  if (result.status === 'error' || unknown) {
    const text = typeof value === 'string' ? value : typeof data.message === 'string' ? data.message : ''
    const errors = Array.isArray(data.errors)
      ? data.errors.flatMap(error => typeof error?.message === 'string' ? [error.message] : [])
      : []
    return {
      title: title + (unknown ? ' · 结果不明' : action ? ' · 办理失败' : '失败'),
      icon: CircleAlert, failed: true, text, errors, unknown,
      route: unknown ? recordRoute(name, call?.arguments ?? data) : undefined
    }
  }

  const record = relatedRecord(name, data)
  if (action) {
    const fields = receiptFields.filter(key => data[key] != null).map(key => [key, data[key]])
    return { title: title + ' · 已完成', icon, record, fields: fields.length ? Object.fromEntries(fields) : undefined }
  }

  const image = imagePath(name, data)
  const summary = image && typeof data.message === 'string' ? data.message
    : querySummary(name, value, data, call?.arguments.keyword)
  return { title: summary, icon, image, record }
}
