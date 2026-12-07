import { ref, watch } from 'vue'
import { defineStore } from 'pinia'
import { notificationUnreadCount } from '@/api/notification'
import { getUnreadSummary } from '@/api/chat'
import { useSessionStore } from './session'

export const useInboxStore = defineStore('inbox', () => {
  const session = useSessionStore()
  const notifications = ref(0)
  const messages = ref(0)

  async function refreshNotifications() {
    const user = session.identity?.id
    if (user === undefined) return
    const result = await notificationUnreadCount()
    if (session.identity?.id === user) notifications.value = result.unreadCount ?? 0
  }

  async function refreshMessages() {
    const user = session.identity?.id
    if (user === undefined) return
    const result = await getUnreadSummary()
    if (session.identity?.id === user) messages.value = result.unreadCount ?? 0
  }

  watch(() => session.identity?.id, (id) => {
    notifications.value = 0
    messages.value = 0
    if (id !== undefined) void Promise.allSettled([refreshNotifications(), refreshMessages()])
  }, { immediate: true })

  return { notifications, messages, refreshNotifications, refreshMessages }
})
