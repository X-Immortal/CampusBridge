import type { LocationQuery, LocationQueryRaw } from 'vue-router'
import type { Query, Schema } from '@/api/types'
import { campusPresets } from '@/constants/campus'
import { rewardTypes, taskCategories } from '@/constants/task'

export type FeedView = 'latest' | 'tasks' | 'posts' | 'people'

export function searchTerm(query: LocationQuery) {
  return typeof query.q === 'string' ? query.q.trim() : ''
}

export function feedView(query: LocationQuery): FeedView {
  if (query.view === 'people' && searchTerm(query)) return 'people'
  if (query.view === 'tasks' || query.view === 'posts') return query.view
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

function option<T extends string>(value: LocationQuery[string], choices: readonly T[]) {
  return choices.find(choice => choice === value)
}

export function contentFilters(query: LocationQuery): Query<'listContent'> {
  const view = feedView(query)
  const filters: Query<'listContent'> = {
    keyword: searchTerm(query) || undefined,
    followingOnly: followingOnly(query) || undefined,
    sortBy: 'CREATED_AT'
  }
  if (view === 'tasks') {
    filters.itemTypes = ['TASK']
    filters.sortBy = query.sort === 'CREATED_AT' ? 'CREATED_AT' : 'DEADLINE'
    filters.campus = option(query.campus, campusPresets)
    filters.category = option(query.category, Object.keys(taskCategories) as (keyof typeof taskCategories)[])
    filters.rewardType = option(query.rewardType, Object.keys(rewardTypes) as (keyof typeof rewardTypes)[])
  } else if (view === 'posts') {
    filters.itemTypes = ['POST']
    if (typeof query.tag === 'string') filters.tag = query.tag
  }
  return filters
}

export const taskFilters = [
  { key: 'category', name: '任务类型', choices: Object.entries(taskCategories) },
  { key: 'campus', name: '校区', choices: campusPresets.map(item => [item, item]) },
  { key: 'rewardType', name: '报酬', choices: Object.entries(rewardTypes) }
] as const

export function selectFilter(query: LocationQuery, key: typeof taskFilters[number]['key'] | 'tag' | 'sort', value?: string): LocationQueryRaw {
  return { ...query, [key]: key !== 'sort' && query[key] === value ? undefined : value }
}

export function relatedPeople(items: Schema<'UserSearchView'>[], expanded: boolean) {
  return items.slice(0, expanded ? 5 : 2)
}

export function searchExcerpt(text: string, keyword: string) {
  const hit = text.toLowerCase().indexOf(keyword.toLowerCase())
  if (hit < 30) return text
  const start = Math.max(text.lastIndexOf('。', hit - 1), text.lastIndexOf('，', hit - 9)) + 1
  if (hit - start < 28) return text.slice(start).trimStart()
  return '…' + Array.from(text.slice(0, hit)).slice(-15).join('') + text.slice(hit)
}
