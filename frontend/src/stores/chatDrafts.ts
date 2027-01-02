import { ref, watch } from 'vue'
import type { Reference } from '@/composables/references'
import { defineStore } from 'pinia'
import { useSessionStore } from './session'

export const useChatDraftsStore = defineStore('chat-drafts', () => {
  const session = useSessionStore()
  const drafts = ref<Record<number, (string | Reference)[]>>({})
  watch(() => session.sessionVersion, () => { drafts.value = {} })
  return { drafts }
})
