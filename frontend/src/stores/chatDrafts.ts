import { ref, watch } from 'vue'
import { defineStore } from 'pinia'
import { useSessionStore } from './session'

export const useChatDraftsStore = defineStore('chat-drafts', () => {
  const session = useSessionStore()
  const texts = ref<Record<number, string>>({})
  watch(() => session.sessionVersion, () => { texts.value = {} })
  return { texts }
})
