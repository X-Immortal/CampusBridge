import { defineStore } from 'pinia'
import { ref } from 'vue'
import { pendingTaskCount } from '@/api/account'
import { useSessionStore } from './session'

export const useTaskOverviewStore = defineStore('task-overview', () => {
  const session = useSessionStore()
  const pending = ref<number>()
  const revision = ref(0)
  let sequence = 0

  async function refresh() {
    const current = ++sequence
    const version = session.sessionVersion
    if (!session.identity) {
      pending.value = undefined
      return
    }
    revision.value++
    const value = await pendingTaskCount().catch(() => undefined)
    if (current === sequence && session.isCurrent(version)) pending.value = value
  }

  return { pending, revision, refresh }
})
