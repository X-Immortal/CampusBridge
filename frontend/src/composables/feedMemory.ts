export interface FeedSnapshot<T> {
  items: T[]
  total?: number
  page: number
  hasMore: boolean
}

export type FeedScope = 'POST' | 'TASK' | 'all'

const snapshots = new Map<string, { scope: FeedScope; savedAt: number; data: FeedSnapshot<unknown> }>()
const lifetime = 15 * 60 * 1000
const revisions = { POST: 0, TASK: 0, all: 0 }

export function feedRevision(scope: FeedScope = 'all') { return revisions[scope] }

// 混合列表受两类内容影响，单一类型的列表只跟踪自己的版本。
export function clearFeedMemory(scope: FeedScope = 'all') {
  revisions.all++
  if (scope !== 'TASK') revisions.POST++
  if (scope !== 'POST') revisions.TASK++
  for (const [key, entry] of snapshots) {
    if (scope === 'all' || entry.scope === 'all' || entry.scope === scope) snapshots.delete(key)
  }
}

export function saveFeedSnapshot<T>(key: string, data: FeedSnapshot<T>, scope: FeedScope = 'all') {
  snapshots.delete(key)
  snapshots.set(key, { scope, savedAt: Date.now(), data })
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
