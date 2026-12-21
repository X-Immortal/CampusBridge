import { defineStore } from 'pinia'
import { ref, watch } from 'vue'
import { pendingTaskCount } from '@/api/account'
import { useSessionStore } from './session'

export const useTaskOverviewStore = defineStore('task-overview', () => {
  const session = useSessionStore()
  const pending = ref<number>()
  const revision = ref(0)
  const activeEditors = ref(0)
  let sequence = 0
  let deferred = false
  function deferWhileEditing(editing: () => boolean) {
    watch(editing, (active, _, onCleanup) => {
      if (!active) return
      activeEditors.value++
      onCleanup(() => { activeEditors.value-- })
    }, { immediate: true, flush: 'sync' })
  }

  watch(activeEditors, editing => {
    if (editing || !deferred) return
    deferred = false
    revision.value++
  })

  async function refresh() {
    const current = ++sequence
    const version = session.sessionVersion
    if (!session.identity) {
      pending.value = undefined
      return
    }
    // 填写表单期间只更新待办数，结束编辑后再一起刷新列表和详情。
    deferred = activeEditors.value > 0
    if (!deferred) revision.value++
    const value = await pendingTaskCount().catch(() => undefined)
    if (current === sequence && session.isCurrent(version)) pending.value = value
  }

  return { pending, revision, deferWhileEditing, refresh }
})
