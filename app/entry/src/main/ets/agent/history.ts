import { clock, localTime, timestamp } from '../business/format'
import { fields } from './cards'
import type { ThreadDetail } from './assistantApi'
import type { Thread } from './projection'
import type { QuestionAnswer, UserAction } from './messages'

type Item = Thread['timeline'][number]

function key(item: Item): string {
  return item.itemId
}

// 最新页替换重叠区，保留已向上翻阅的记录。中断面板的寿命以本次会话快照为准。
export function latestHistory(previous: ThreadDetail | undefined, page: ThreadDetail): ThreadDetail {
  if (!previous || previous.threadId !== page.threadId || !page.hasMore || !page.timeline.length) return page
  const first = key(page.timeline[0])
  const boundary = previous.timeline.findIndex(item => key(item) === first)
  if (boundary <= 0) return page
  const updated = new Set(page.timeline.map(key))
  const prefix = previous.timeline.slice(0, boundary).filter(item => !updated.has(key(item)))
  return {
    ...page, timeline: prefix.concat(page.timeline), hasMore: previous.hasMore, nextBefore: previous.nextBefore
  }
}

export function olderHistory(current: ThreadDetail, page: ThreadDetail): ThreadDetail {
  if (page.threadId !== current.threadId) throw new Error('会话已切换')
  const existing = new Set(current.timeline.map(key))
  return {
    ...current, timeline: page.timeline.filter(item => !existing.has(key(item))).concat(current.timeline),
    hasMore: page.hasMore, nextBefore: page.nextBefore
  }
}

// 工具结果只带调用编号。分页切在调用与结果之间时，补到对应调用为止，保留其余历史的游标。
export async function withToolCalls(detail: ThreadDetail,
  earlier: (before: string) => Promise<ThreadDetail>): Promise<ThreadDetail> {
  const missing = new Set(detail.timeline.flatMap(item => item.kind === 'tool_result' ? [item.toolCallId] : []))
  for (const item of detail.timeline) {
    if (item.kind === 'tool_call' || item.kind === 'decision') missing.delete(item.toolCallId)
  }
  const cursors = new Set<string>()
  while (missing.size && detail.hasMore && detail.nextBefore && !cursors.has(detail.nextBefore)) {
    cursors.add(detail.nextBefore)
    const page = await earlier(detail.nextBefore)
    for (let i = page.timeline.length - 1; i >= 0; i--) {
      const item = page.timeline[i]
      if (item.kind === 'tool_call') missing.delete(item.toolCallId)
      if (!missing.size && i > 0) {
        return olderHistory(detail, { ...page, timeline: page.timeline.slice(i), hasMore: true, nextBefore: item.itemId })
      }
    }
    detail = olderHistory(detail, page)
  }
  return detail
}

const activity: Record<string, string> = {
  ls: '正在浏览目录', glob: '正在查找文件', grep: '正在检索资料', read_file: '正在阅读资料',
  create_task_draft: '正在保存草稿', update_task_draft: '正在更新草稿', publish_task_draft: '正在核对发布信息',
  search_open_tasks: '正在查找任务', get_task_detail: '正在查看任务约定',
  list_my_tasks: '正在查看我的任务', list_pending_tasks: '正在整理待办',
  list_my_task_drafts: '正在查看草稿箱', get_task_draft: '正在查看草稿',
  publish_task: '正在核对发布信息', get_my_profile: '正在查询个人资料', get_my_points: '正在查询积分',
  list_notifications: '正在查看通知', get_notification: '正在查看通知', get_unread_count: '正在查询未读数量',
  list_task_applications: '正在核对申请人', get_user_public_profile: '正在查看合作记录',
  list_my_applications: '正在核对接单申请', get_task_reviews: '正在查看任务评价',
  search_community_posts: '正在查找帖子', get_post_detail: '正在查看帖子', list_post_replies: '正在查看回复',
  get_dispute_detail: '正在查看争议详情', read_completion_image: '正在查看凭证图片',
  read_post_image: '正在查看帖子配图', read_message_image: '正在查看私信图片',
  read_dispute_image: '正在查看举证图片', read_user_avatar: '正在查看头像',
  open_canvas: '正在打开编辑区', update_canvas: '正在更新编辑区', get_canvas: '正在读取编辑内容',
  ask_user: '正在整理问题', show_ui: '正在整理结果'
}

export function activityText(name: string): string {
  return activity[name] ?? '正在处理'
}

const labels: Record<string, string> = {
  campus: '校区', location: '地点', deliveryLocation: '送达地点', deadline: '截止时间',
  deliveryDeadline: '交付期限', reward: '报酬', rewardAmount: '报酬', title: '标题',
  description: '任务说明', requirement: '验收要求', completionStandard: '验收要求', note: '补充说明', category: '任务类型',
  requiresProof: '建议交付时附图', rewardType: '报酬方式', rewardDescription: '报酬说明', matchingMode: '接单方式'
}

export function formAnswer(value: unknown): string {
  if (value == null) return '已取消'
  if (typeof value === 'boolean') return value ? '是' : '否'
  if (typeof value !== 'object') return String(value)
  if (Array.isArray(value)) return value.map(formAnswer).join('、')
  if ('surfaceId' in value && 'sourceComponentId' in value && 'context' in value) {
    return formAnswer(value.context)
  }
  return Object.entries(value).map(([key, field]) => {
    const text = formAnswer(field)
    if (!text) return ''
    const shown = (key === 'deliveryDeadline' || key === 'deadline') && /^\d{4}-\d{2}-\d{2}T/.test(text) && Number.isFinite(timestamp(text)) ? clock(localTime(timestamp(text))) : text
    return labels[key] ? labels[key] + ' · ' + shown : shown
  }).filter(Boolean).join('\n') || '已提交表单'
}

// 表单中的选项和字段名由组件解释，用户输入始终取自提交记录。
export function submittedForm(value: unknown, operations: unknown[] = []): string {
  const action = fields(value)
  if (typeof action.sourceComponentId !== 'string' || !action.surfaceId) return formAnswer(value)
  const nodes = operations.flatMap(op => {
    const components = fields(fields(op).updateComponents).components
    return Array.isArray(components) ? components.map(fields) : []
  })
  const button = nodes.find(node => node.id === action.sourceComponentId)
  const event = fields(fields(button?.action).event)
  if (event.name !== action.name) return formAnswer(value)
  const bindings = fields(event.context)
  const context = Object.entries(fields(action.context))
  if (!context.length) {
    const caption = nodes.find(node => node.id === button?.child)?.text
    return typeof caption === 'string' && caption.trim() ? caption : '已提交表单'
  }
  return context.map(([key, input]) => {
    const path = fields(bindings[key]).path
    const field = typeof path === 'string' ? nodes.find(node => fields(node.value).path === path) : undefined
    const choices = Array.isArray(field?.options) ? field.options.map(fields) : []
    const display = (item: unknown) => {
      const label = choices.find(choice => choice.value === item)?.label
      return typeof label === 'string' ? label : item
    }
    const shown = Array.isArray(input) ? input.map(display) : display(input)
    if (typeof field?.label === 'string' && field.label.trim()) {
      return field.label + ' · ' + (formAnswer(shown) || '未选')
    }
    return formAnswer({ [key]: shown })
  }).join('\n')
}

export function actionReply(action: QuestionAnswer | UserAction, operations?: unknown[]): {
  content: string, questionId?: string
} {
  return 'questionId' in action ? { content: formAnswer(action.answer), questionId: action.questionId }
    : { content: submittedForm(action, operations) }
}
