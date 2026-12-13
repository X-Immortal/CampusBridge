import { EventStreamContentType, fetchEventSource } from '@microsoft/fetch-event-source'
import type { Schema } from './types'
import { ApiError, apiPrefix } from './http'
import { useSessionStore } from '@/stores/session'

type NotificationChange =
  | { type: 'notification.created' | 'notification.read'; data: Schema<'NotificationView'> }
  | { type: 'notification.read-all'; data: Schema<'ReadAllNotificationsEvent'> }

class StopSubscription extends Error {}

export function subscribeNotifications(handlers: {
  ready: () => void
  update: (event: NotificationChange) => void
  connecting: () => void
  disconnected: () => void
}) {
  const session = useSessionStore()
  const version = session.sessionVersion
  const controller = new AbortController()
  const active = () => !controller.signal.aborted && Boolean(session.accessToken) && session.isCurrent(version)
  let sentToken: string | null = null
  let renewed = false
  let retryDelay = 1000

  void fetchEventSource(`${apiPrefix}/notifications/stream`, {
    signal: controller.signal,
    openWhenHidden: true,
    fetch(url, init) {
      sentToken = session.accessToken
      if (!active() || !sentToken) throw new StopSubscription()
      const headers = new Headers(init?.headers)
      headers.set('Authorization', `Bearer ${sentToken}`)
      return fetch(url, { ...init, headers, credentials: 'include', cache: 'no-store' })
    },
    async onopen(response) {
      if (!active()) throw new StopSubscription()
      if (response.status === 401) {
        await response.body?.cancel()
        if (renewed) {
          session.expire()
          throw new StopSubscription()
        }
        try {
          await session.renewSession(version, sentToken)
        } catch (error) {
          if (error instanceof ApiError && error.status && error.status < 500 && error.status !== 429) throw new StopSubscription()
          throw error
        }
        if (!active()) throw new StopSubscription()
        renewed = true
        retryDelay = 0
        throw new Error('使用新令牌重新连接')
      }
      if (!response.ok) {
        await response.body?.cancel()
        if (response.status >= 400 && response.status < 500 && response.status !== 429) {
          throw new StopSubscription()
        }
        if (response.status === 429) {
          const seconds = Number(response.headers.get('retry-after'))
          if (seconds > 0) retryDelay = Math.max(retryDelay, seconds * 1000)
        }
        throw new Error('通知服务暂不可用')
      }
      if (!response.headers.get('content-type')?.startsWith(EventStreamContentType)) {
        await response.body?.cancel()
        throw new StopSubscription()
      }
      renewed = false
      retryDelay = 1000
    },
    onmessage(event) {
      if (!active()) return
      if (event.event === 'connected' && event.data === 'ok') handlers.ready()
      if (event.event === 'notification.created' || event.event === 'notification.read') {
        handlers.update({ type: event.event, data: JSON.parse(event.data) as Schema<'NotificationView'> })
      }
      if (event.event === 'notification.read-all') {
        handlers.update({ type: event.event, data: JSON.parse(event.data) as Schema<'ReadAllNotificationsEvent'> })
      }
    },
    onclose() {
      throw new Error('通知连接已断开')
    },
    onerror(error) {
      if (!active() || error instanceof StopSubscription) throw error
      handlers.connecting()
      const delay = retryDelay
      retryDelay = Math.min(Math.max(delay * 2, 1000), 30_000)
      return delay
    }
  }).catch(() => { if (active()) handlers.disconnected() })

  return () => controller.abort()
}
