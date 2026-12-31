import { computed, ref, watch } from 'vue'
import { defineStore } from 'pinia'
import { notificationUnreadCount } from '@/api/notification'
import { getUnreadSummary } from '@/api/chat'
import type { Schema } from '@/api/types'
import { useSessionStore } from './session'

export const useInboxStore = defineStore('inbox', () => {
  const session = useSessionStore()
  const emptyCounts = (): Schema<'NotificationUnreadView'> => ({ social: 0, system: 0, task: 0, unreadCount: 0 })
  const noticeCounts = ref(emptyCounts())
  const notifications = computed(() => noticeCounts.value.unreadCount)
  const messages = ref(0)
  let notificationRequest = 0
  let messageRequest = 0

  async function refreshNotifications() {
    if (!session.identity) return
    const version = session.sessionVersion
    const current = ++notificationRequest
    const result = await notificationUnreadCount()
    if (current === notificationRequest && session.isCurrent(version)) noticeCounts.value = result
  }

  async function refreshMessages() {
    if (!session.identity) return
    const version = session.sessionVersion
    const current = ++messageRequest
    const result = await getUnreadSummary()
    if (current === messageRequest && session.isCurrent(version)) messages.value = result.unreadCount
  }

  // 首次进入消息页时，路由和导航栏共用同一轮查询。实时推送仍可单独刷新各自的计数。
  let pending: Promise<unknown> | undefined
  function refreshCounts() {
    if (pending) return pending
    const request = Promise.allSettled([refreshNotifications(), refreshMessages()]).finally(() => {
      if (pending === request) pending = undefined
    })
    pending = request
    return request
  }

  watch(() => session.identity ? session.sessionVersion : undefined, (version) => {
    noticeCounts.value = emptyCounts()
    messages.value = 0
    pending = undefined
    if (version !== undefined) void refreshCounts()
  }, { immediate: true })

  return { notifications, noticeCounts, messages, refreshCounts, refreshNotifications, refreshMessages }
})
