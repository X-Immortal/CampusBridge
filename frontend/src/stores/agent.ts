import { useRouter } from 'vue-router'
import { defineStore } from 'pinia'
import { ref, shallowReactive, watch } from 'vue'
import { archiveThread, createThread, listThreads, updateThread, type AgentSchema } from '@/api/agent'
import { createConversation, type Conversation } from '@/composables/agent/thread'
import { errorMessage } from '@/composables/useRequest'
import { useSessionStore } from './session'
import { useAgentDrafts } from './agentDrafts'

export const useAgentStore = defineStore('agent', () => {
  const session = useSessionStore()
  const router = useRouter()
  const drafts = useAgentDrafts()
  const threads = ref<AgentSchema<'ThreadView'>[]>([])
  const conversations = shallowReactive(new Map<string, Conversation>())
  const loading = ref(false)
  const error = ref('')
  const hasMore = ref(false)
  let page = 0
  let sequence = 0

  watch(() => session.sessionVersion, () => {
    sequence++
    conversations.forEach(thread => thread.dispose())
    conversations.clear()
    threads.value = []
    error.value = ''
    loading.value = hasMore.value = false
    page = 0
  }, { flush: 'sync' })

  async function directory(more = false) {
    const request = ++sequence
    loading.value = true
    error.value = ''
    try {
      const result = await listThreads(more ? page + 1 : 1)
      if (request !== sequence) return
      const merged = new Map((more ? threads.value : []).map(item => [item.threadId, item]))
      for (const item of result.items) {
        merged.set(item.threadId, item)
        const thread = conversations.get(item.threadId)
        if (thread) thread.view.title = item.title ?? ''
      }
      threads.value = [...merged.values()]
      page = result.page
      hasMore.value = result.hasMore
    } catch (cause) {
      if (request === sequence) error.value = errorMessage(cause)
    } finally {
      if (request === sequence) loading.value = false
    }
  }

  function conversation(id: string) {
    const cached = conversations.get(id)
    if (cached) return cached
    const thread = createConversation(id, {
      started() {
        const index = threads.value.findIndex(item => item.threadId === id)
        if (index < 0 || !threads.value[index].title) void directory()
        else if (index > 0) threads.value.unshift(...threads.value.splice(index, 1))
      },
      loaded(detail) {
        const item = threads.value.find(row => row.threadId === id)
        if (item) item.title = detail.title
      }
    })
    conversations.set(id, thread)
    return thread
  }

  async function start(confirmImportantActions: boolean) {
    const entry = await createThread({ confirmImportantActions })
    const thread = conversation(entry.threadId)
    thread.view.confirmImportantActions = entry.confirmImportantActions
    thread.view.loaded = true
    threads.value.unshift(entry)
    drafts.assignNew(entry.threadId)
    return thread
  }

  async function rename(id: string, title: string) {
    const updated = await updateThread(id, { title })
    const entry = threads.value.find(item => item.threadId === id)
    if (entry) entry.title = updated.title
    const thread = conversations.get(id)
    if (thread) thread.view.title = updated.title ?? ''
  }

  async function archive(id: string) {
    const thread = conversations.get(id)
    if (thread && !await thread.canvases.flush()) return false
    await archiveThread(id)
    if (router.currentRoute.value.params.threadId === id) {
      await router.replace({ name: 'agent', params: { threadId: '' } })
    }
    conversations.get(id)?.dispose()
    conversations.delete(id)
    drafts.discard(id)
    if (drafts.active === id) drafts.active = ''
    await directory()
    return true
  }

  function isRunning(id: string) {
    const thread = conversations.get(id)
    return thread && !thread.view.error && (thread.view.busy || thread.log.state === 'running')
  }

  return { threads, loading, error, hasMore, directory, conversation, start, rename, archive, isRunning }
})
