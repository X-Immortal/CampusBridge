import { useRouter } from 'vue-router'
import { createConversation } from '@/api/chat'
import type { Schema } from '@/api/types'
import { useBrowsing } from '@/stores/browsing'
import type { useAction } from './useRequest'

export function useStartChat(run: ReturnType<typeof useAction>['run'], onCreated?: () => void) {
  const router = useRouter()
  const browsing = useBrowsing()

  return (peerUserId?: number, context?: Schema<'MessageContext'>) => {
    if (!peerUserId || !browsing.requireLogin()) return
    return run(async () => {
      const { id } = await createConversation({ peerUserId })
      if (!id) return
      onCreated?.()
      const query = context && { contextType: context.type, contextId: context.id }
      await router.push({ name: 'message-thread', params: { conversationId: id }, query })
    })
  }
}
