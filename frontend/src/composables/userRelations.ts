import { computed } from 'vue'
import { ElMessageBox } from 'element-plus'
import { followUser, unfollowUser } from '@/api/account'
import { blockUser, checkBlock, unblockUser } from '@/api/chat'
import type { Result } from '@/api/types'
import { announceChange, onTabChange } from './tabChanges'
import { useRequest, type useAction } from './useRequest'

export async function setUserFollowing(userId: number, following: boolean) {
  if (following) await followUser(userId)
  else await unfollowUser(userId)
  announceChange({ kind: 'follow', userId, following })
}

export async function setUserBlocked(userId: number, blocked: boolean) {
  if (blocked) {
    const status = await blockUser(userId)
    if (!status.blocked) return
    announceChange({ kind: 'follow', userId, following: false })
  } else {
    await unblockUser(userId)
  }
  announceChange({ kind: 'block', userId, blocked })
}

export function useUserBlock(userId: () => number | undefined, run: ReturnType<typeof useAction>['run']) {
  const { data, load, reset } = useRequest<Result<'checkBlock'>>()
  const blocked = computed(() => !!data.value?.blocked)

  onTabChange(change => {
    if (change.kind === 'block' && change.userId === userId()) reset({ blocked: change.blocked })
  })

  function refreshBlock() {
    const id = userId()
    if (id) return load(() => checkBlock(id))
    reset()
  }

  async function toggleBlock(nickname?: string | null, message?: string) {
    const id = userId()
    if (!id) return false
    const removing = blocked.value
    if (!removing) {
      const title = nickname ? `拉黑「${nickname}」？` : '拉黑这位同学？'
      try {
        await ElMessageBox.confirm('你们将无法互发私信，已有的关注关系也会解除。', title, {
          confirmButtonText: '确认拉黑', cancelButtonText: '取消', type: 'warning'
        })
      } catch {
        return false
      }
    }
    if (id !== userId() || removing !== blocked.value) return false
    return run(() => setUserBlocked(id, !removing), message)
  }

  return { blocked, refreshBlock, toggleBlock }
}
