import { request } from './http'
import type { Query, Result } from './types'

export function listNotifications(params?: Query<'list_1'>) {
  return request<Result<'list_1'>>({ method: 'GET', url: '/notifications', params })
}

export function markAllNotificationsRead() {
  return request<Result<'markAllRead'>>({ method: 'POST', url: '/notifications/read-all' })
}

export function notificationUnreadCount() {
  return request<Result<'unreadCount'>>({ method: 'GET', url: '/notifications/unread-count' })
}

export function markNotificationRead(notificationId: number) {
  return request<Result<'markRead'>>({ method: 'POST', url: `/notifications/${notificationId}/read` })
}

export function getNotification(notificationId: number) {
  return request<Result<'getNotification'>>({ method: 'GET', url: `/notifications/${notificationId}` })
}

export function deleteNotification(notificationId: number) {
  return request<void>({ method: 'DELETE', url: `/notifications/${notificationId}` })
}
