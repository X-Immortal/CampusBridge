import type { UserAction } from './HarmonyAgent'

const nativePages = new Set(['verification', 'privateChat', 'taskDrafts', 'taskDetail', 'fulfillmentDetail'])
const basics = new Set(['Column', 'Row', 'Card', 'List', 'Tabs', 'Divider', 'Text', 'Icon', 'Button', 'TextField',
  'CheckBox', 'ChoicePicker', 'DateTimeInput', 'Slider'])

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

export interface ContentState {
  kind: string
  title: string
  body: string
  variant: string
  image?: string
  cover: boolean
}

export function contentState(raw: object): ContentState {
  const data = fields(raw)
  const kind = text(data.kind)
  const path = text(data.url)
  const picture = kind === 'Image'
  const publicFile = /^\/api\/v1\/(?:posts\/[1-9]\d*\/images\/[1-9]\d*|users\/[1-9]\d*\/avatar)$/.test(path)
  return {
    kind, title: kind === 'AlertBanner' ? text(data.title) : '',
    body: text(picture ? data.alt : data.text), variant: text(data.variant),
    image: picture && publicFile ? path : undefined, cover: data.fit === 'cover'
  }
}

export function catalogItem(value: unknown): Fields | undefined {
  const item = fields(value)
  const type = text(item.component)
  if (type === 'Image') {
    return { id: item.id, component: 'CampusContent', kind: type, text: item.text, title: item.title,
      variant: item.variant, url: item.url, alt: item.description, fit: item.fit }
  }
  if (!basics.has(type)) return
  if (type === 'TextField' || type === 'ChoicePicker' || type === 'CheckBox' || type === 'Slider' || type === 'DateTimeInput') {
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
  return fields(action.event).name && !action.functionCall ? button : undefined
}

export type FieldValue = string | boolean | number | string[]

export interface Choice {
  label: string
  value: string
}

export interface Control {
  type: string
  path: string
  label: string
  choices: Choice[]
  selected: string[]
  variant: string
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
    choices: list(data.options).map(entry => ({ label: text(fields(entry).label), value: text(fields(entry).value) })),
    selected: list(data.value).filter((v): v is string => typeof v === 'string'),
    variant: text(data.variant),
    checked: data.value === true || data.value === 'true',
    amount: Math.min(max, Math.max(min, numeric(data.value, min))), min, max,
    step: step > 0 && step <= max - min ? step : 1,
    date: data.enableDate !== false && data.enableDate !== 'false',
    time: data.enableTime !== false && data.enableTime !== 'false',
    value: typeof data.value === 'string' ? data.value : ''
  }
}

export function fieldUpdate(surfaceId: string, path: string, value: FieldValue): string {
  return JSON.stringify({ version: 'v0.9', updateDataModel: { surfaceId, path, value } })
}

export function cardEvent(surfaceId: string, sourceComponentId: string, name: string, context: object = {}): string {
  return JSON.stringify({ version: 'v0.9', action: { surfaceId, sourceComponentId, name, context } })
}
