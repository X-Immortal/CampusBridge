import type { LocationQuery, LocationQueryRaw } from 'vue-router'

export type FeedView = 'latest' | 'tasks' | 'posts' | 'people'

export function feedView(query: LocationQuery): FeedView {
  if (query.view === 'people' || query.view === 'tasks' || query.view === 'posts') return query.view
  return query.tag ? 'posts' : 'latest'
}

export function followingOnly(query: LocationQuery) {
  return query.view !== 'people' && (query.scope === 'following' || query.view === 'following')
}

export function discoveryQuery(query: LocationQuery, view: FeedView): LocationQueryRaw {
  const result: LocationQueryRaw = { q: query.q, view: view === 'latest' ? undefined : view }
  if (view === 'people') return result
  if (followingOnly(query)) result.scope = 'following'
  if (view === 'tasks') {
    for (const key of ['campus', 'rewardType', 'category', 'sort']) result[key] = query[key]
  }
  if (view === 'posts') result.tag = query.tag
  return result
}
