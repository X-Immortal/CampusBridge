import { isUuid } from '../business/uuid'
import { type FeedItem, campuses, categories, rewardTypes, taskState } from '../business/format'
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

export function identifier(value: unknown): string | undefined {
  return isUuid(value) ? value : undefined
}

export function positiveInteger(value: unknown): number | undefined {
  const parsed = typeof value === 'string' && /^\d+$/.test(value) ? Number(value) : value
  return typeof parsed === 'number' && parsed > 0 && Number.isSafeInteger(parsed) ? parsed : undefined
}

export interface NativeTarget {
  page: string
  taskId?: string
  userId?: string
  proofId?: string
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

export interface ContentState {
  kind: string
  title: string
  body: string
  variant: string
  image?: string
  cover: boolean
}

function isPublicImagePath(path: string): boolean {
  const avatar = /^\/api\/v1\/users\/([^/]+)\/avatar$/.exec(path)
  if (avatar) return isUuid(avatar[1])
  const post = /^\/api\/v1\/posts\/([^/]+)\/images\/([^/]+)$/.exec(path)
  return post !== null && isUuid(post[1]) && isUuid(post[2])
}

export function contentState(raw: object): ContentState {
  const data = fields(raw)
  const kind = text(data.kind)
  const path = text(data.url)
  const picture = kind === 'Image'
  return {
    kind, title: kind === 'AlertBanner' ? text(data.title) : '',
    body: text(picture ? data.alt : data.text), variant: text(data.variant),
    image: picture && isPublicImagePath(path) ? path : undefined, cover: data.fit === 'cover'
  }
}

export function catalogItem(value: unknown): Fields | undefined {
  const item = fields(value)
  const type = text(item.component)
  if (type === 'Badge' || type === 'AlertBanner' || type === 'Markdown' || type === 'Image') {
    return { id: item.id, component: 'CampusContent', kind: type, text: item.text, title: item.title,
      variant: item.variant, url: item.url, alt: item.alt, fit: item.fit }
  }
  if (!basics.has(type)) return
  if (type === 'CheckBox' || type === 'Slider' || type === 'DateTimeInput') {
    const path = fields(item.value).path
    if (typeof path === 'string' && /^\/(?:[^~]|~[01])+$/.test(path)) {
      return { ...item, component: 'CampusField', control: type, bindingPath: path,
        styles: { 'min-height': type === 'Slider' ? '130vp' : '96vp' } }
    }
  }
  if (type !== 'Button') return item
  const button = { ...item, styles: { height: '84vp', 'border-radius': '18vp', 'background-color': '#F5EDF8',
    'justify-content': 'center', 'align-items': 'center', 'margin-top': '16vp' } }
  const action = fields(item.action)
  if (action.event) return button
  const local = fields(action.functionCall)
  if (local.call === 'toggle') return button
  const args = fields(local.args)
  if (local.call !== 'navigateNative' || !nativePages.has(text(args.page))) return
  return { ...button, action: { event: { name: 'navigateNative', context: args } } }
}

export type FieldValue = string | boolean | number

export interface Control {
  type: string
  path: string
  label: string
  checked: boolean
  amount: number
  min: number
  max: number
  step: number
  date: boolean
  time: boolean
  value: string
}

function numeric(value: unknown, fallback: number): number {
  return (typeof value === 'number' || text(value)) && Number.isFinite(Number(value)) ? Number(value) : fallback
}

export function controlState(raw: object): Control {
  const data = fields(raw)
  const min = numeric(data.min, 0)
  const max = Math.max(numeric(data.max, 100), min + 1)
  const step = numeric(data.step, 1)
  return {
    type: text(data.control), path: text(data.bindingPath), label: text(data.label),
    checked: data.value === true || data.value === 'true',
    amount: Math.min(max, Math.max(min, numeric(data.value, min))), min, max,
    step: step > 0 && step <= max - min ? step : 1,
    date: data.enableDate !== false && data.enableDate !== 'false',
    time: data.enableTime !== false && data.enableTime !== 'false',
    value: text(data.value)
  }
}

export function fieldUpdate(surfaceId: string, path: string, value: FieldValue): string {
  return JSON.stringify({ version: 'v0.9', updateDataModel: { surfaceId, path, value } })
}

export interface TaskBrief {
  item: FeedItem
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
      rewardType, rewardAmount: rewardType === 'ONLINE' ? positiveInteger(data.rewardAmount) : undefined,
      rewardDescription: text(data.rewardDescription)
    },
    status, reason: reason || text(data.matchReason)
  }
}

export interface CardData {
  taskId?: string
  userId?: string
  proofId?: string
  draftId?: string
  draftVersion?: number
  interruptId?: string
  approvalId?: string
  tasks: TaskBrief[]
  hasMore: boolean
  applicationIds: string[]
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
    .filter((id): id is string => id !== undefined)
  return {
    taskId: identifier(data.taskId), userId: identifier(data.userId), proofId: identifier(data.proofId),
    draftId: identifier(data.draftId), draftVersion: positiveInteger(data.draftVersion),
    interruptId: text(data.interruptId) || undefined, approvalId: text(data.approvalId) || undefined,
    tasks, hasMore: data.hasMore === true, applicationIds
  }
}

export function cardEvent(surfaceId: string, sourceComponentId: string, name: string, context: object = {}): string {
  return JSON.stringify({ version: 'v0.9', action: { surfaceId, sourceComponentId, name, context } })
}
