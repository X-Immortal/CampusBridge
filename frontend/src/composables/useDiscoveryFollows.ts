import { reactive, type InjectionKey } from 'vue'
import { onTabChange } from './tabChanges'
import { setUserFollowing } from './userRelations'
import { useAction } from './useRequest'

export const discoveryFollowsKey: InjectionKey<ReturnType<typeof useDiscoveryFollows>> = Symbol('discoveryFollows')

export function useDiscoveryFollows() {
  const changes = reactive(new Map<string, boolean>())
  const pending = reactive(new Set<string>())

  onTabChange(change => {
    if (change.kind === 'follow') changes.set(change.userId, change.following)
  })

  function following(userId: string, initial?: boolean) {
    return changes.get(userId) ?? initial
  }

  async function setFollowing(userId: string, active: boolean) {
    if (pending.has(userId)) return
    pending.add(userId)
    try {
      const { run } = useAction()
      if (await run(() => setUserFollowing(userId, active))) changes.set(userId, active)
    } finally {
      pending.delete(userId)
    }
  }

  return { following, pending, setFollowing }
}
