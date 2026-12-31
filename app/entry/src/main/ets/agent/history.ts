import { clock, localTime, timestamp } from '../business/format'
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

const activity: Record<string, string> = {
  ls: '正在浏览目录', glob: '正在查找文件', grep: '正在检索资料', read_file: '正在阅读资料',
  create_task_draft: '正在保存草稿', update_task_draft: '正在更新草稿', publish_task_draft: '正在核对发布信息',
  search_open_tasks: '正在查找任务', get_task_detail: '正在查看任务约定',
  list_my_tasks: '正在查看我的任务', list_pending_tasks: '正在整理待办',
  list_my_task_drafts: '正在查看草稿箱', get_task_draft: '正在查看草稿',
  save_task_draft: '正在保存草稿', publish_task: '正在核对发布信息',
  get_my_account_overview: '正在查询账户信息', list_unread_notifications: '正在查看未读通知',
  list_task_applications: '正在核对申请人', get_user_public_profile: '正在查看合作记录',
  get_fulfillment_detail: '正在查看履约进度', list_my_fulfillments: '正在整理履约记录',
  search_community_posts: '正在查找帖子', ask_user: '正在整理问题', show_ui: '正在整理结果'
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

export function actionReply(action: QuestionAnswer | UserAction): { content: string, questionId?: string } {
  return 'questionId' in action ? { content: formAnswer(action.answer), questionId: action.questionId }
    : { content: formAnswer(action) }
}
