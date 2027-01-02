import { isUuid } from '../business/uuid'
import { createParser } from 'eventsource-parser'
import type { DiscoveryApi, MessageContext, MessageView } from '../business/api'
import { divider } from './presentation'

export interface Frame {
  type: 'MESSAGE' | 'READ' | 'PRESENCE' | 'TYPING' | 'ERROR'
  conversationId?: string
  sequence?: number
  message?: MessageView
  userId?: string
  actorId?: string
  online?: boolean
  typing?: boolean
  code?: string
}

export function parseFrame(text: string): Frame | undefined {
  try {
    const frame = JSON.parse(text) as Frame | null
    if (!frame) return
    if (frame.type === 'ERROR') return frame
    if (!isUuid(frame.conversationId)) return
    if (frame.type === 'MESSAGE' && frame.message && isUuid(frame.message.id) && frame.message.conversationId === frame.conversationId &&
      Number.isSafeInteger(frame.message.sequence) && frame.message.sequence > 0) return frame
    if (frame.type === 'READ' && Number.isSafeInteger(frame.sequence) && (frame.sequence ?? 0) > 0) return frame
    if (frame.type === 'PRESENCE' && typeof frame.online === 'boolean') return frame
    if (frame.type === 'TYPING' && typeof frame.typing === 'boolean') return frame
  } catch {
    return undefined
  }
}

export class NoticeStream {
  private parser

  constructor(ready: () => void, changed: () => void) {
    this.parser = createParser({
      onEvent({ event, data }) {
        if (event === 'connected' && data === 'ok') ready()
        if (event === 'notification.created' || event === 'notification.read' || event === 'notification.read-all') changed()
      }
    })
  }

  feed(text: string) {
    this.parser.feed(text)
  }
}

export interface ChatLine {
  message: MessageView
  time: string
}

export function mergeMessages(current: MessageView[], incoming: MessageView[], conversation: string): MessageView[] {
  const map = new Map(current.map(item => [item.id, item]))
  for (const item of incoming) {
    if (item.id && item.conversationId === conversation) map.set(item.id, item)
  }
  return Array.from(map.values()).sort((a, b) => a.sequence - b.sequence)
}

export function chatLines(messages: MessageView[], now = Date.now()): ChatLine[] {
  return messages.map((message, i) => ({ message, time: divider(message.createdAt, messages[i - 1]?.createdAt, now) }))
}

export function source(type?: string | null, id?: string | null): MessageContext | undefined {
  if (!id || (type !== 'TASK' && type !== 'POST')) return
  return { type, id }
}

export function sourceKey(type?: string, id?: string): string {
  return type && id ? type + ':' + id : ''
}

export function missingTitles(messages: MessageView[], draft: MessageContext | undefined,
  titles: Map<string, string>, pending: Set<string>): MessageContext[] {
  const needed = new Map<string, MessageContext>()
  function add(item?: MessageContext) {
    if (!item) return
    const key = sourceKey(item.type, item.id)
    if (!titles.has(key) && !pending.has(key)) needed.set(key, item)
  }
  add(draft)
  for (const msg of messages) add(source(msg.contextType, msg.contextId))
  return Array.from(needed.values())
}

// 只显示业务服务按当前访问权限返回的标题，空字符串表示引用已不可见。
export async function resolveTitles(api: DiscoveryApi, batch: MessageContext[]): Promise<Map<string, string>> {
  const tasks = batch.filter(item => item.type === 'TASK').map(item => item.id)
  const posts = batch.filter(item => item.type === 'POST').map(item => item.id)
  const result = (await api.contentTitles(tasks.length ? tasks : undefined, posts.length ? posts : undefined)).data.data
  const titles = new Map(batch.map(item => [sourceKey(item.type, item.id), '']))
  for (const row of result ?? []) {
    if (row.title && row.type && row.id) titles.set(sourceKey(row.type, row.id), row.title)
  }
  return titles
}
