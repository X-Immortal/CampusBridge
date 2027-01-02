import { jsonPart, multipart, request } from './http'
import type { JsonBody, Query, Result, Schema } from './types'

export function getBlockedUsers() {
  return request<Result<'getBlockedUsers'>>({ method: 'GET', url: '/blocks' })
}

export function checkBlock(targetUserId: string) {
  return request<Result<'checkBlock'>>({ method: 'GET', url: `/blocks/check/${targetUserId}` })
}

export function unblockUser(blockedUserId: string) {
  return request<Result<'unblockUser'>>({ method: 'DELETE', url: `/blocks/${blockedUserId}` })
}

export function blockUser(blockedUserId: string) {
  return request<Result<'blockUser'>>({ method: 'POST', url: `/blocks/${blockedUserId}` })
}

export function createWsTicket() {
  return request<Result<'issue'>>({ method: 'POST', url: '/chat/ws-ticket' })
}

export function listConversations(params?: Query<'listConversations'>) {
  return request<Result<'listConversations'>>({ method: 'GET', url: '/conversations', params })
}

export function createConversation(data: JsonBody<'createConversation'>) {
  return request<Result<'createConversation'>>({ method: 'POST', url: '/conversations', data })
}

export function markAllConversationsRead() {
  return request<Result<'markAllConversationsRead'>>({ method: 'POST', url: '/conversations/read-all' })
}

export function getUnreadSummary() {
  return request<Result<'getUnreadSummary'>>({ method: 'GET', url: '/conversations/unread-count' })
}

export function listMessages(conversationId: string, params?: Query<'listMessages'>) {
  return request<Result<'listMessages'>>({ method: 'GET', url: `/conversations/${conversationId}/messages`, params })
}

export function sendMessage(conversationId: string, data: JsonBody<'sendMessage'>) {
  return request<Result<'sendMessage'>>({ method: 'POST', url: `/conversations/${conversationId}/messages`, data })
}

export function sendImageMessage(conversationId: string, file: File, context?: Schema<'MessageContext'>) {
  return request<Result<'sendImageMessage'>>({ method: 'POST', url: `/conversations/${conversationId}/messages/image`, data: multipart({ file, context: context && jsonPart(context) }) })
}

export function markConversationRead(conversationId: string) {
  return request<Result<'markConversationRead'>>({ method: 'POST', url: `/conversations/${conversationId}/read` })
}
