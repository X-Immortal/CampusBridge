import { computed, ref, watch } from 'vue'
import { defineStore } from 'pinia'
import { notificationUnreadCount } from '@/api/notification'
import { getUnreadSummary } from '@/api/chat'
import { getMyProfile } from '@/api/account'
import type { Schema } from '@/api/types'
import { useSessionStore } from './session'

export const useInboxStore = defineStore('inbox', () => {
  const session = useSessionStore()
  const noticeCounts = ref<Schema<'NotificationUnreadView'>>({})
  const notifications = computed(() => noticeCounts.value.unreadCount ?? 0)
  const messages = ref(0)
  const profile = ref<Schema<'UserProfileView'> | null>(null)
  let notificationRequest = 0
  let messageRequest = 0
  let profileRequest = 0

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
    if (current === messageRequest && session.isCurrent(version)) messages.value = result.unreadCount ?? 0
  }

  async function refreshProfile() {
    if (!session.identity) return
    const version = session.sessionVersion
    const current = ++profileRequest
    const result = await getMyProfile()
    if (current === profileRequest && session.isCurrent(version)) profile.value = result
  }

  watch(() => session.identity ? session.sessionVersion : undefined, (version) => {
    noticeCounts.value = {}
    messages.value = 0
    profile.value = null
    if (version !== undefined) {
      void Promise.allSettled([refreshNotifications(), refreshMessages(), refreshProfile()])
    }
  }, { immediate: true })

  return { notifications, noticeCounts, messages, profile, refreshNotifications, refreshMessages, refreshProfile }
})
