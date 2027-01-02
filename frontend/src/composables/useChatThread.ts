import { computed, onScopeDispose, ref, watch } from 'vue'
import { listMessages } from '@/api/chat'
import type { Schema } from '@/api/types'
import { errorMessage } from './useRequest'
import { useChatConnection } from '@/stores/chat-connection'
import { useInboxStore } from '@/stores/inbox'
import { useSessionStore } from '@/stores/session'

type Message = Schema<'MessageView'>
const pageSize = 30

export function useChatThread(id: string) {
  const session = useSessionStore()
  const connection = useChatConnection()
  const inbox = useInboxStore()
  const version = session.sessionVersion
  const messages = ref<Message[]>([])
  const historyLoading = ref(false)
  const hasOlder = ref(false)
  const historyError = ref('')
  const syncError = ref('')
  const peerReadSequence = ref(0)
  const peerOnline = ref<boolean>()
  const peerTyping = ref(false)
  const typingLabel = computed(() => peerTyping.value ? '正在输入…' : peerOnline.value ? '在线' : peerOnline.value === false ? '离线' : '')
  let initialized = false
  let disposed = false
  let syncedThrough = 0
  let loadingUpdates = false
  let pendingUpdates = false
  let peerTypingTimeout: ReturnType<typeof setTimeout> | undefined
  let localTypingTimeout: ReturnType<typeof setTimeout> | undefined
  let localTyping = false
  const active = () => !disposed && session.isCurrent(version)

  function merge(items: Message[]) {
    if (!active()) return
    const entries = new Map(messages.value.map(message => [message.id, message]))
    for (const item of items) if (item.id) entries.set(item.id, item)
    messages.value = [...entries.values()].sort((a, b) => a.sequence - b.sequence)
  }

  async function history() {
    if (historyLoading.value || !active()) return
    const beforeSequence = initialized ? messages.value[0]?.sequence : undefined
    if (initialized && (!beforeSequence || !hasOlder.value)) return
    historyLoading.value = true
    historyError.value = ''
    try {
      const result = await listMessages(id, { beforeSequence, size: pageSize })
      if (!active()) return
      const items = result.items ?? []
      merge(items)
      if (!initialized) syncedThrough = items.at(-1)?.sequence ?? 0
      initialized = true
      hasOlder.value = result.hasMore ?? false
      if (pendingUpdates) void catchUp()
      void inbox.refreshMessages().catch(() => {})
    } catch (error) {
      if (active()) historyError.value = errorMessage(error)
    } finally {
      historyLoading.value = false
    }
  }

  async function catchUp() {
    pendingUpdates = true
    if (!initialized || loadingUpdates || document.hidden || !active()) return
    loadingUpdates = true
    syncError.value = ''
    try {
      do {
        pendingUpdates = false
        let more = true
        while (more && active()) {
          const result = await listMessages(id, { afterSequence: syncedThrough, size: pageSize })
          if (!active()) return
          const items = result.items ?? []
          merge(items)
          const last = items.at(-1)?.sequence ?? syncedThrough
          more = Boolean(result.hasMore && last > syncedThrough)
          syncedThrough = last
        }
      } while (pendingUpdates && active() && !document.hidden)
      void inbox.refreshMessages().catch(() => {})
    } catch (error) {
      if (active()) syncError.value = errorMessage(error)
    } finally {
      loadingUpdates = false
    }
  }

  function inspectPresence() {
    if (active() && !document.hidden) connection.send({ type: 'PRESENCE', conversationId: id })
  }

  function finishTyping() {
    clearTimeout(localTypingTimeout)
    if (localTyping) connection.send({ type: 'TYPING', conversationId: id, typing: false })
    localTyping = false
  }

  function indicateTyping(value: string) {
    if (!value.trim()) return finishTyping()
    if (!localTyping) {
      connection.send({ type: 'TYPING', conversationId: id, typing: true })
      localTyping = true
    }
    clearTimeout(localTypingTimeout)
    localTypingTimeout = setTimeout(finishTyping, 1800)
  }

  watch(() => connection.latest, frame => {
    if (!frame || frame.type === 'ERROR' || frame.conversationId !== id || !active()) return
    if (frame.type === 'MESSAGE') {
      merge([frame.message])
      void catchUp()
    }
    if (frame.type === 'READ') peerReadSequence.value = Math.max(peerReadSequence.value, frame.sequence)
    if (frame.type === 'PRESENCE') peerOnline.value = frame.online
    if (frame.type === 'TYPING') {
      clearTimeout(peerTypingTimeout)
      peerTyping.value = frame.typing
      if (frame.typing) peerTypingTimeout = setTimeout(() => { peerTyping.value = false }, 4000)
    }
  }, { flush: 'sync' })

  watch(() => connection.synchronization, () => {
    if (!active()) return
    peerOnline.value = undefined
    void catchUp()
    inspectPresence()
  })

  watch(() => connection.state, state => {
    if (state !== 'connected') {
      peerOnline.value = undefined
      peerTyping.value = false
      clearTimeout(peerTypingTimeout)
    }
  })

  function onVisibility() {
    if (!document.hidden) {
      void catchUp()
      inspectPresence()
    }
  }

  const presenceTimer = setInterval(inspectPresence, 30_000)
  document.addEventListener('visibilitychange', onVisibility)
  onScopeDispose(() => {
    finishTyping()
    disposed = true
    clearTimeout(peerTypingTimeout)
    clearInterval(presenceTimer)
    document.removeEventListener('visibilitychange', onVisibility)
  })

  return {
    messages, historyLoading, hasOlder, historyError, syncError, peerReadSequence, peerOnline, typingLabel,
    merge, history, catchUp, inspectPresence, indicateTyping, finishTyping
  }
}
