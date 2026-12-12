import { request } from './http'
import type { Query, Schema } from './types'

export function listNotifications(params?: Query<'list_1'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultNotificationView'>['data']>>({ method: 'GET', url: '/notifications', params })
}

export function markAllNotificationsRead() {
  return request<NonNullable<Schema<'ApiResponseReadAllNotificationsView'>['data']>>({ method: 'POST', url: '/notifications/read-all' })
}

export function notificationUnreadCount() {
  return request<NonNullable<Schema<'ApiResponseNotificationUnreadView'>['data']>>({ method: 'GET', url: '/notifications/unread-count' })
}

export function markNotificationRead(notificationId: number) {
  return request<NonNullable<Schema<'ApiResponseNotificationView'>['data']>>({ method: 'POST', url: `/notifications/${notificationId}/read` })
}

export function getNotification(notificationId: number) {
  return request<NonNullable<Schema<'ApiResponseNotificationView'>['data']>>({ method: 'GET', url: `/notifications/${notificationId}` })
}

export function deleteNotification(notificationId: number) {
  return request<void>({ method: 'DELETE', url: `/notifications/${notificationId}` })
}
