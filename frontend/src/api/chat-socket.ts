import { apiPrefix } from './http'
import type { Schema } from './types'

export type ChatSignal =
  | { type: 'PRESENCE'; conversationId: number }
  | { type: 'TYPING'; conversationId: number; typing: boolean }

export type ChatFrame =
  | { type: 'MESSAGE'; conversationId: number; actorId: number; messageId: number; message: Schema<'MessageView'> }
  | { type: 'READ'; conversationId: number; actorId: number; messageId: number; message: null }
  | { type: 'PRESENCE'; conversationId: number; userId: number; online: boolean }
  | { type: 'TYPING'; conversationId: number; userId: number; typing: boolean }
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
    if (frame.type === 'MESSAGE' && frame.message?.id && frame.message.conversationId === frame.conversationId) return frame
    if (frame.type === 'READ' || frame.type === 'PRESENCE' || frame.type === 'TYPING') {
      if (Number.isSafeInteger(frame.conversationId)) return frame
    }
    if (frame.type === 'ERROR') return frame
  } catch {
    // An unrecognized frame does not interrupt HTTP message history.
  }
}
