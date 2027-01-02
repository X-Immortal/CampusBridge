import { isUuid } from '@/api/uuid'
import { apiPrefix } from './http'
import type { Schema } from './types'

export type ChatSignal =
  | { type: 'PRESENCE'; conversationId: string }
  | { type: 'TYPING'; conversationId: string; typing: boolean }

export type ChatFrame =
  | { type: 'MESSAGE'; conversationId: string; actorId: string; sequence: number; message: Schema<'MessageView'> }
  | { type: 'READ'; conversationId: string; actorId: string; sequence: number; message: null }
  | { type: 'PRESENCE'; conversationId: string; userId: string; online: boolean }
  | { type: 'TYPING'; conversationId: string; userId: string; typing: boolean }
  | { type: 'ERROR'; code: 'INVALID_SIGNAL' | 'CONVERSATION_NOT_FOUND' | 'CONVERSATION_BLOCKED' | 'INTERNAL_ERROR' }

export function openChatSocket(ticket: string) {
  const url = new URL(`${apiPrefix}/ws/chat`, window.location.origin)
  url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
  url.searchParams.set('ticket', ticket)
  return new WebSocket(url)
}

export function parseChatFrame(value: unknown): ChatFrame | undefined {
  if (typeof value !== 'string') return
  try {
    const frame = JSON.parse(value) as ChatFrame | null
    if (!frame) return
    if (frame.type === 'ERROR') return frame
    if (!isUuid(frame.conversationId)) return
    if (frame.type === 'MESSAGE' && isUuid(frame.message?.id) && frame.message.conversationId === frame.conversationId &&
      Number.isSafeInteger(frame.message.sequence) && frame.message.sequence > 0) return frame
    if (frame.type === 'READ' && Number.isSafeInteger(frame.sequence) && frame.sequence > 0) return frame
    if (frame.type === 'PRESENCE' && typeof frame.online === 'boolean') return frame
    if (frame.type === 'TYPING' && typeof frame.typing === 'boolean') return frame
  } catch {
    // An unrecognized frame does not interrupt HTTP message history.
  }
}
