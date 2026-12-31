import { ref, watch } from 'vue'
import { cancelInteraction, createInteraction, getPostDetail } from '@/api/community'
import type { Schema } from '@/api/types'
import { announceChange, onTabChange } from './tabChanges'

type Kind = Schema<'CreatePostInteractionRequest'>['type']
export type ReactionSnapshot = Pick<Schema<'PostView'>, 'viewerLiked' | 'viewerMarked' | 'likeCount' | 'markCount'>

export function usePostReactions(postId: () => number | undefined, snapshot: () => ReactionSnapshot) {
  const liked = ref<boolean>()
  const marked = ref<boolean>()
  const likeCount = ref(0)
  const markCount = ref(0)

  function reset(item: ReactionSnapshot) {
    liked.value = item.viewerLiked ?? undefined
    marked.value = item.viewerMarked ?? undefined
    likeCount.value = item.likeCount ?? 0
    markCount.value = item.markCount ?? 0
  }
  watch(snapshot, reset, { immediate: true, flush: 'sync' })

  function fields(type: Kind) {
    return type === 'LIKE' ? { active: liked, count: likeCount } : { active: marked, count: markCount }
  }

  onTabChange(change => {
    if (change.kind !== 'reaction' || change.postId !== postId()) return
    const { active, count } = fields(change.type)
    active.value = change.active
    count.value = change.count
  })

  async function toggle(type: Kind, refresh?: () => Promise<void>) {
    const id = postId()
    if (!id) return
    const { active, count } = fields(type)
    if (active.value === undefined) {
      const detail = await getPostDetail(id)
      if (id !== postId()) return
      reset({ ...detail.post, viewerLiked: !!detail.likedByCurrentUser, viewerMarked: !!detail.markedByCurrentUser })
    }
    const next = !active.value
    if (next) await createInteraction(id, { type })
    else await cancelInteraction(id, { type })
    const total = Math.max(0, count.value + (next ? 1 : -1))
    announceChange({ kind: 'reaction', postId: id, type, active: next, count: total })
    if (id !== postId()) return
    active.value = next
    count.value = total
    if (refresh) {
      await refresh()
      if (id === postId() && active.value === next && total !== count.value) {
        announceChange({ kind: 'reaction', postId: id, type, active: next, count: count.value })
      }
    }
    return next
  }

  return { liked, marked, likeCount, markCount, toggle }
}
