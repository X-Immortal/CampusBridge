import type { Schema } from '@/api/types'

type Reply = Schema<'ReplyView'>

export const previewSize = 2

export function commentThreads(items: Reply[], pinnedId?: number, extra?: Reply) {
  if (!pinnedId) return items
  const first = items.find(row => row.id === pinnedId) ?? extra
  if (first?.id !== pinnedId) return items
  return [first, ...items.filter(row => row.id !== pinnedId)]
}

export function previewReplies(root: Reply) {
  return root.childPreview?.slice(0, previewSize) ?? []
}

export function mergeReplies(current: Reply[], incoming: Reply[], prepend: boolean) {
  const ids = new Set(current.map(row => row.id))
  const fresh = incoming.filter(row => !ids.has(row.id))
  return prepend ? [...fresh, ...current] : [...current, ...fresh]
}
