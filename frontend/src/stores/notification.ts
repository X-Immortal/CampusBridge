import { defineStore } from 'pinia'
import { ref } from 'vue'
import { markAllNotificationsRead } from '@/api/notification'
import { subscribeNotifications } from '@/api/notification-stream'
import { useInboxStore } from './inbox'

interface NoticeVisit {
  position: number
  highlights: Set<number>
  top: number
}

export const useNotificationStore = defineStore('notification', () => {
  const status = ref<'connecting' | 'connected' | 'disconnected'>('disconnected')
  const revision = ref(0)
  const inbox = useInboxStore()
  let unsubscribe: (() => void) | undefined
  let countTimer: ReturnType<typeof setTimeout> | undefined

  let detailReturn: NoticeVisit | undefined

  function rememberList(visit: NoticeVisit) {
    detailReturn = visit
  }

  async function openList(position: number): Promise<NoticeVisit> {
    const saved = detailReturn
    detailReturn = undefined
    if (saved?.position === position) return saved

    const { updatedIds } = await markAllNotificationsRead()
    void inbox.refreshNotifications().catch(() => {
      // SSE 重连时会重新拉取计数。
    })
    return { position, highlights: new Set(updatedIds), top: 0 }
  }

  function synchronize() {
    clearTimeout(countTimer)
    countTimer = setTimeout(() => {
      revision.value++
      void inbox.refreshNotifications().catch(() => {
        // The next notification or reconnection retries the unread count.
      })
    }, 150)
  }

  function stop() {
    detailReturn = undefined
    unsubscribe?.()
    unsubscribe = undefined
    clearTimeout(countTimer)
    status.value = 'disconnected'
  }

  function connect() {
    stop()
    status.value = 'connecting'
    unsubscribe = subscribeNotifications({
      ready() {
        status.value = 'connected'
        synchronize()
      },
      update: synchronize,
      connecting() { status.value = 'connecting' },
      disconnected() { status.value = 'disconnected' }
    })
  }

  return { status, revision, connect, stop, synchronize, openList, rememberList }
})
