import type { ContentItemView, DiscoveryApi, ProfileApi, UserSearchView } from '../business/api'
import { relative, remaining, reward, timestamp } from '../business/format'
import { Feed, Query } from './query'

export interface Suggestion {
  id: string
  task: boolean
  title: string
  info: string
  date?: string
}

export function exactPerson(people: UserSearchView[], total: number, keyword: string): string {
  const person = people[0]
  return total === 1 && person?.nickname?.toLowerCase() === keyword.trim().toLowerCase() ? person.userId ?? '' : ''
}

export async function recentPublications(api: ProfileApi, userId: string): Promise<Suggestion[]> {
  const [posts, tasks] = await Promise.all([
    api.publicPosts(userId, undefined, undefined, undefined, 1, 2), api.publicTasks(userId, 1, 2)
  ])
  const results: Suggestion[] = []
  for (const row of posts.data.data?.items ?? []) {
    if (row.id && row.title) results.push({ id: row.id, title: row.title, task: false, date: row.createdAt,
      info: relative(row.createdAt) })
  }
  for (const row of tasks.data.data?.items ?? []) {
    if (row.id && row.title) results.push({ id: row.id, title: row.title, task: true, date: row.createdAt,
      info: relative(row.createdAt) })
  }
  return results.sort((a, b) => timestamp(b.date) - timestamp(a.date)).slice(0, 2)
}

export async function suggestedPosts(api: DiscoveryApi, query: Query, exclude: ContentItemView[]): Promise<Suggestion[]> {
  const posts: Suggestion[] = []
  if (query.following || query.tag) {
    const result = await api.listContent(undefined, query.tag || undefined, ['POST'], query.following || undefined,
      undefined, undefined, undefined, undefined, 1, 9)
    for (const item of result.data.data?.items ?? []) {
      if (item.sourceId && item.title) posts.push({ id: item.sourceId, task: false, title: item.title, info: '' })
    }
  } else {
    for (const item of (await api.getRecommendations()).data.data?.hotPosts ?? []) {
      if (item.id && item.title) posts.push({ id: item.id, task: false, title: item.title, info: '' })
    }
  }
  return posts.filter(row => !exclude.some(item => item.itemType === 'POST' && item.sourceId === row.id))
    .slice(0, query.section === Feed.All ? 3 : 6)
}

export async function suggestedTasks(api: DiscoveryApi, query: Query, exclude: ContentItemView[],
  now = Date.now()): Promise<Suggestion[]> {
  const tasks = new Query(query)
  tasks.latest = query.section === Feed.Tasks && !query.latest
  tasks.section = Feed.Tasks
  const result = await tasks.fetch(api, '', 1, 8)
  const rows: Suggestion[] = []
  for (const item of result?.items ?? []) {
    const left = timestamp(item.deadline) - now
    if (!item.sourceId || !item.title || !(left > 0) || (!tasks.latest && left > 86400000)) continue
    if (exclude.some(row => row.itemType === 'TASK' && row.sourceId === item.sourceId)) continue
    rows.push({ id: item.sourceId, task: true, title: item.title,
      info: [tasks.latest ? '' : remaining(item.deadline, now), item.campus || '校内', reward(item.rewardType, item.rewardAmount)]
        .filter(Boolean).join(' · ') })
  }
  return rows.slice(0, query.section === Feed.All ? 2 : 5)
}
