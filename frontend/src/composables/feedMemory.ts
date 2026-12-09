export interface FeedSnapshot<T> {
  items: T[]
  total?: number
  page: number
  hasMore: boolean
}

const snapshots = new Map<string, { savedAt: number; data: FeedSnapshot<unknown> }>()
const lifetime = 15 * 60 * 1000
let revision = 0

export function feedRevision() { return revision }
export function clearFeedMemory() { snapshots.clear(); revision++ }
export function saveFeedSnapshot<T>(key: string, data: FeedSnapshot<T>) {
  snapshots.delete(key)
  snapshots.set(key, { savedAt: Date.now(), data })
  while (snapshots.size > 8) snapshots.delete(snapshots.keys().next().value!)
}
export function getFeedSnapshot<T>(key: string): FeedSnapshot<T> | undefined {
  const saved = snapshots.get(key)
  if (!saved) return
  if (Date.now() - saved.savedAt > lifetime) { snapshots.delete(key); return }
  snapshots.delete(key)
  snapshots.set(key, saved)
  return saved.data as FeedSnapshot<T>
}
