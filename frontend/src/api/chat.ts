import { getBusinessImage, jsonPart, multipart, request } from './http'
import type { Query, Schema } from './types'

export function getBlockedUsers() {
  return request<NonNullable<Schema<'ApiResponseListUserBlockView'>['data']>>({ method: 'GET', url: '/blocks' })
}

export function checkBlock(targetUserId: number) {
  return request<NonNullable<Schema<'ApiResponseBlockStatusView'>['data']>>({ method: 'GET', url: `/blocks/check/${targetUserId}` })
}

export function unblockUser(blockedUserId: number) {
  return request<void>({ method: 'DELETE', url: `/blocks/${blockedUserId}` })
}

export function blockUser(blockedUserId: number) {
  return request<NonNullable<Schema<'ApiResponseBlockStatusView'>['data']>>({ method: 'POST', url: `/blocks/${blockedUserId}` })
}

export function createWsTicket() {
  return request<NonNullable<Schema<'ApiResponseChatTicketView'>['data']>>({ method: 'POST', url: '/chat/ws-ticket' })
}

export function listConversations(params?: Query<'listConversations'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultConversationView'>['data']>>({ method: 'GET', url: '/conversations', params })
}

export function getConversation(conversationId: number) {
  return request<NonNullable<Schema<'ApiResponseConversationView'>['data']>>({ method: 'GET', url: `/conversations/${conversationId}` })
}

export function createConversation(data: Schema<'CreateConversationRequest'>) {
  return request<NonNullable<Schema<'ApiResponseConversationView'>['data']>>({ method: 'POST', url: '/conversations', data })
}

export function markAllConversationsRead() {
  return request<NonNullable<Schema<'ApiResponseReadAllConversationsView'>['data']>>({ method: 'POST', url: '/conversations/read-all' })
}

export function getUnreadSummary() {
  return request<NonNullable<Schema<'ApiResponseUnreadCountView'>['data']>>({ method: 'GET', url: '/conversations/unread-count' })
}

export function listMessages(conversationId: number, params?: Query<'listMessages'>) {
  return request<NonNullable<Schema<'ApiResponseMessagePage'>['data']>>({ method: 'GET', url: `/conversations/${conversationId}/messages`, params })
}

export function sendMessage(conversationId: number, data: Schema<'SendMessageRequest'>) {
  return request<NonNullable<Schema<'ApiResponseMessageView'>['data']>>({ method: 'POST', url: `/conversations/${conversationId}/messages`, data })
}

export function sendImageMessage(conversationId: number, file: File, context?: Schema<'MessageContext'>) {
  return request<NonNullable<Schema<'ApiResponseMessageView'>['data']>>({ method: 'POST', url: `/conversations/${conversationId}/messages/image`, data: multipart({ file, context: context && jsonPart(context) }) })
}

export function readMessageImage(conversationId: number, messageId: number) {
  return getBusinessImage(`/api/v1/conversations/${conversationId}/messages/${messageId}/image`)
}

export function markConversationRead(conversationId: number) {
  return request<NonNullable<Schema<'ApiResponseConversationView'>['data']>>({ method: 'POST', url: `/conversations/${conversationId}/read` })
}
