import { useRouter } from 'vue-router'
import { createConversation } from '@/api/chat'
import type { ChatSource } from '@/composables/useChatTitles'
import { useBrowsing } from '@/stores/browsing'
import type { useAction } from './useRequest'

export function useStartChat(run: ReturnType<typeof useAction>['run'], onCreated?: () => void) {
  const router = useRouter()
  const browsing = useBrowsing()

  return (peerUserId?: string, source?: ChatSource) => {
    if (!peerUserId || !browsing.requireLogin()) return
    return run(async () => {
      const { id } = await createConversation({ peerUserId })
      if (!id) return
      onCreated?.()
      const query = source?.type === 'task' ? { taskId: source.taskId } : { postId: source?.postId }
      await router.push({ name: 'message-thread', params: { conversationId: id }, query })
    })
  }
}
