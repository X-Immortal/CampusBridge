import { reactive, type InjectionKey } from 'vue'
import { announceChange, onTabChange } from './tabChanges'
import { followUser, unfollowUser } from '@/api/account'
import { useAction } from './useRequest'

export const discoveryFollowsKey: InjectionKey<ReturnType<typeof useDiscoveryFollows>> = Symbol('discoveryFollows')

export function useDiscoveryFollows() {
  const changes = reactive(new Map<number, boolean>())
  const pending = reactive(new Set<number>())

  onTabChange(change => {
    if (change.kind === 'follow') changes.set(change.userId, change.following)
  })

  function following(userId: number, initial?: boolean) {
    return changes.get(userId) ?? initial
  }

  async function setFollowing(userId: number, active: boolean, message?: string) {
    if (pending.has(userId)) return
    pending.add(userId)
    try {
      const { run } = useAction()
      const action = active ? followUser : unfollowUser
      if (await run(() => action(userId), message)) {
        changes.set(userId, active)
        announceChange({ kind: 'follow', userId, following: active })
      }
    } finally {
      pending.delete(userId)
    }
  }

  return { following, pending, setFollowing }
}
