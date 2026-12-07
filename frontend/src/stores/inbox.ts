import { ref, watch } from 'vue'
import { defineStore } from 'pinia'
import { notificationUnreadCount } from '@/api/notification'
import { getUnreadSummary } from '@/api/chat'
import { useSessionStore } from './session'

export const useInboxStore = defineStore('inbox', () => {
  const session = useSessionStore()
  const notifications = ref(0)
  const messages = ref(0)
  let notificationRequest = 0
  let messageRequest = 0

  async function refreshNotifications() {
    if (!session.identity) return
    const version = session.sessionVersion
    const current = ++notificationRequest
    const result = await notificationUnreadCount()
    if (current === notificationRequest && session.isCurrent(version)) notifications.value = result.unreadCount ?? 0
  }

  async function refreshMessages() {
    if (!session.identity) return
    const version = session.sessionVersion
    const current = ++messageRequest
    const result = await getUnreadSummary()
    if (current === messageRequest && session.isCurrent(version)) messages.value = result.unreadCount ?? 0
  }

  watch(() => session.identity ? session.sessionVersion : undefined, (version) => {
    notifications.value = 0
    messages.value = 0
    if (version !== undefined) void Promise.allSettled([refreshNotifications(), refreshMessages()])
  }, { immediate: true })

  return { notifications, messages, refreshNotifications, refreshMessages }
})
