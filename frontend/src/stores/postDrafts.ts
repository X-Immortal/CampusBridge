import { onScopeDispose, ref, watch } from 'vue'
import { defineStore } from 'pinia'
import { useSessionStore } from './session'

export const usePostDraftsStore = defineStore('post-drafts', () => {
  const session = useSessionStore()
  const texts = ref<Record<number, string>>({})
  watch(() => session.sessionVersion, () => { texts.value = {} })
  const protectDrafts = (event: BeforeUnloadEvent) => {
    if (Object.values(texts.value).some(text => text.trim())) {
      event.preventDefault()
      event.returnValue = ''
    }
  }
  window.addEventListener('beforeunload', protectDrafts)
  onScopeDispose(() => window.removeEventListener('beforeunload', protectDrafts))
  return { texts }
})
