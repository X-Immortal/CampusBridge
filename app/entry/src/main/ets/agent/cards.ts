import type { ContentItemView } from '../business/api'
import { campuses, categories, rewardTypes, taskState } from '../business/format'
import type { UserAction } from './HarmonyAgent'

const nativePages = new Set(['verification', 'privateChat', 'taskDrafts', 'taskDetail', 'fulfillmentDetail'])
export const customCards = ['TaskCard', 'TaskList', 'UserCreditBadge', 'FulfillmentTracker', 'ApplicantComparison',
  'TaskDraftEditor', 'ApprovalConfirmPanel']
const basics = new Set(['Column', 'Row', 'Card', 'List', 'Tabs', 'Divider', 'Text', 'Icon', 'Button', 'TextField',
  'CheckBox', 'ChoicePicker', 'DateTimeInput', 'Slider', ...customCards])

type Fields = Record<string, unknown>

export function fields(value: unknown): Fields {
  const item = unpack(value)
  return item && typeof item === 'object' && !Array.isArray(item) ? item as Fields : {}
}

function unpack(value: unknown): unknown {
  if (typeof value !== 'string' || !/^[\[{]/.test(value)) return value
  try { return JSON.parse(value) } catch { return value }
}

function list(value: unknown): unknown[] {
  const items = unpack(value)
  return Array.isArray(items) ? items : []
}

function text(value: unknown): string {
  return typeof value === 'string' ? value.trim() : ''
}

export function identifier(value: unknown): number | undefined {
  const id = typeof value === 'string' && /^\d+$/.test(value) ? Number(value) : value
  return typeof id === 'number' && id > 0 && Number.isSafeInteger(id) ? id : undefined
}

export interface NativeTarget {
  page: string
  taskId?: number
  userId?: number
  proofId?: number
}

export function nativeTarget(action: UserAction): NativeTarget | undefined {
  const { page, userId, taskId, proofId } = action.context
  if (action.name !== 'navigateNative' || typeof page !== 'string' || !nativePages.has(page)) return
  if (page === 'privateChat') return identifier(userId) ? { page, userId: identifier(userId) } : undefined
  if (page === 'taskDetail' || page === 'fulfillmentDetail') {
    if (!identifier(taskId)) return
    return { page, taskId: identifier(taskId), proofId: page === 'fulfillmentDetail' ? identifier(proofId) : undefined }
  }
  return { page }
}

export function catalogItem(value: unknown): Fields | undefined {
  const item = fields(value)
  const type = text(item.component)
  if (type === 'Badge' || type === 'AlertBanner' || type === 'Markdown') {
    return { id: item.id, component: 'Text', text: item.text }
  }
  if (!basics.has(type)) return
  if (type !== 'Button') return item
  const action = fields(item.action)
  if (action.event) return item
  const local = fields(action.functionCall)
  if (local.call === 'toggle') return item
  const args = fields(local.args)
  if (local.call !== 'navigateNative' || !nativePages.has(text(args.page))) return
  return { ...item, action: { event: { name: 'navigateNative', context: args } } }
}

export interface TaskBrief {
  item: ContentItemView
  status: string
  reason: string
}

export function taskBrief(raw: unknown, reason = ''): TaskBrief | undefined {
  const data = fields(raw)
  const sourceId = identifier(data.taskId ?? data.id)
  const title = text(data.title)
  if (!sourceId || !title) return
  const status = taskState(text(data.status)) ? text(data.status) : ''
  const rewardType = rewardTypes.find(key => key === data.rewardType)
  const matchingMode = data.matchingMode
  return {
    item: {
      itemType: 'TASK', sourceId, title, tags: [],
      category: categories.find(key => key === data.category),
      campus: campuses.find(key => key === data.campus),
      matchingMode: matchingMode === 'APPLICATION' || matchingMode === 'DIRECT_ACCEPT' ? matchingMode : undefined,
      location: text(data.location), deliveryLocation: text(data.deliveryLocation),
      deadline: !status || status === 'OPEN' ? text(data.deadline) : undefined,
      rewardType, rewardAmount: rewardType === 'ONLINE' ? identifier(data.rewardAmount) : undefined,
      rewardDescription: text(data.rewardDescription)
    },
    status, reason: reason || text(data.matchReason)
  }
}

export interface CardData {
  taskId?: number
  userId?: number
  proofId?: number
  draftId?: number
  draftVersion?: number
  interruptId?: string
  approvalId?: string
  tasks: TaskBrief[]
  hasMore: boolean
  applicationIds: number[]
}

export function cardData(type: string, raw: object): CardData {
  const data = fields(raw)
  const items = type === 'TaskList' ? list(data.items) : [data]
  const reasons = list(data.matchReasons)
  const tasks: TaskBrief[] = []
  for (const [i, item] of items.entries()) {
    const brief = taskBrief(item, text(reasons[i]))
    if (brief && !tasks.some(existing => existing.item.sourceId === brief.item.sourceId)) tasks.push(brief)
  }
  const applicationIds = list(data.applicants).map(item => identifier(fields(item).applicationId))
    .filter((id): id is number => id !== undefined)
  return {
    taskId: identifier(data.taskId), userId: identifier(data.userId), proofId: identifier(data.proofId),
    draftId: identifier(data.draftId), draftVersion: identifier(data.draftVersion),
    interruptId: text(data.interruptId) || undefined, approvalId: text(data.approvalId) || undefined,
    tasks, hasMore: data.hasMore === true, applicationIds
  }
}

export function cardEvent(surfaceId: string, sourceComponentId: string, name: string, context: object = {}): string {
  return JSON.stringify({ version: 'v0.9', action: { surfaceId, sourceComponentId, name, context } })
}
