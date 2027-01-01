import { defineStore } from 'pinia'
import { computed, reactive, ref, watch } from 'vue'
import type { Reference } from '@/api/agent'
import type { Picture } from '@/composables/agent/thread'
import { referenceKey } from '@/composables/agent/references'
import { useSessionStore } from './session'

export type Draft = { key: symbol; text: string; pictures: Picture[]; references: Reference[] }

export const useAgentDrafts = defineStore('agentDrafts', () => {
  const session = useSessionStore()
  const active = ref('')
  const drafts = reactive(new Map<string, Draft>())
  watch(() => session.sessionVersion, () => {
    active.value = ''
    drafts.clear()
  }, { flush: 'sync' })

  function draft(id: string) {
    if (!drafts.has(id)) drafts.set(id, { key: Symbol(), text: '', pictures: [], references: [] })
    return drafts.get(id)!
  }

  const target = computed(() => ({ name: 'agent', params: { threadId: active.value } }))
  function attach(reference: Reference) {
    const list = draft(active.value).references
    if (!list.some(item => referenceKey(item) === referenceKey(reference))) list.push(reference)
  }

  function assignNew(id: string) {
    drafts.set(id, draft(''))
    drafts.delete('')
    if (!active.value) active.value = id
  }

  return { active, target, draft, assignNew, attach, discard: (id: string) => drafts.delete(id) }
})
