import { defineStore } from 'pinia'
import { ref } from 'vue'
import { subscribeNotifications } from '@/api/notification-stream'
import { useInboxStore } from './inbox'

export const useNotificationStore = defineStore('notification', () => {
  const status = ref<'connecting' | 'connected' | 'disconnected'>('disconnected')
  const revision = ref(0)
  const inbox = useInboxStore()
  let unsubscribe: (() => void) | undefined
  let countTimer: ReturnType<typeof setTimeout> | undefined

  function synchronize() {
    revision.value++
    clearTimeout(countTimer)
    countTimer = setTimeout(() => {
      void inbox.refreshNotifications().catch(() => {
        // The next notification or reconnection retries the unread count.
      })
    }, 150)
  }

  function stop() {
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

  return { status, revision, connect, stop }
})
