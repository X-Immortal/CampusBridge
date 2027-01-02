import { defineStore } from 'pinia'
import { computed, reactive, ref, toRaw, watch } from 'vue'
import type { Message, Picture } from '@/composables/agent/input'
import { referenceMarkdown, type Reference } from '@/composables/references'
import { useSessionStore } from './session'

export type Draft = { key: symbol; text: string; pictures: Picture[]; pendingPictures?: Promise<void> }

export function takeDraft(input: Draft) {
  const text = input.text.trim()
  if (!text && !input.pictures.length) return
  const saved = { ...input }
  const message: Message = {
    content: input.pictures.length ? [...(text ? [{ type: 'text' as const, text }] : []), ...input.pictures.map(toRaw)] : text
  }
  input.text = ''
  input.pictures = []

  function restore() {
    // 等待接收期间，用户可能已经开始写下一条消息。
    input.text = [saved.text, input.text].filter(Boolean).join('\n')
    input.pictures.unshift(...saved.pictures)
  }

  return { type: 'message' as const, message, restore }
}

export const useAgentDrafts = defineStore('agentDrafts', () => {
  const session = useSessionStore()
  const active = ref('')
  const drafts = reactive(new Map<string, Draft>())
  watch(() => session.sessionVersion, () => {
    active.value = ''
    drafts.clear()
  }, { flush: 'sync' })

  function draft(id: string) {
    if (!drafts.has(id)) drafts.set(id, { key: Symbol(), text: '', pictures: [] })
    return drafts.get(id)!
  }

  const target = computed(() => ({ name: 'agent', params: { threadId: active.value } }))
  function attach(reference: Reference) {
    draft(active.value).text += referenceMarkdown(reference)
  }

  function assignNew(id: string) {
    drafts.set(id, draft(''))
    drafts.delete('')
    if (!active.value) active.value = id
  }

  return { active, target, draft, assignNew, attach, discard: (id: string) => drafts.delete(id) }
})
