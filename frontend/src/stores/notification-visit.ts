import { ref, watch } from 'vue'
import { defineStore } from 'pinia'
import { markAllNotificationsRead } from '@/api/notification'
import type { Schema } from '@/api/types'
import { useInboxStore } from './inbox'
import { useSessionStore } from './session'

type Notice = Pick<Schema<'NotificationView'>, 'id' | 'readAt'>
type VisitMarks = Map<number, 'new' | 'seen'>

export const useNotificationVisitStore = defineStore('notification-visit', () => {
  const session = useSessionStore()
  const inbox = useInboxStore()
  const marks = ref<VisitMarks>(new Map())
  let detailReturn: { position: number; top: number } | undefined

  watch(() => session.sessionVersion, () => {
    detailReturn = undefined
    marks.value = new Map()
  })

  async function markExisting(current: VisitMarks) {
    try {
      const { updatedIds } = await markAllNotificationsRead()
      for (const id of updatedIds ?? []) {
        // 列表可能先返回，保留用户在请求期间已经查看的条目。
        if (!current.has(id)) current.set(id, 'new')
      }
      await inbox.refreshNotifications()
    } catch {
      // 自动已读失败时沿用列表中的已读状态，新到通知仍可逐条查看。
    }
  }

  function openList(position: number) {
    const saved = detailReturn
    detailReturn = undefined
    if (saved?.position === position) return saved.top
    marks.value = new Map()
    void markExisting(marks.value)
    return 0
  }

  function rememberList(position: number, top: number) {
    detailReturn = { position, top }
  }

  function needsRead(notice: Notice) {
    return !!notice.id && !notice.readAt && !marks.value.has(notice.id)
  }

  function highlighted(notice: Notice) {
    return !!notice.id && (marks.value.get(notice.id) === 'new' || needsRead(notice))
  }

  function dismiss(id: number) {
    marks.value.set(id, 'seen')
  }

  return { openList, rememberList, needsRead, highlighted, dismiss }
})
