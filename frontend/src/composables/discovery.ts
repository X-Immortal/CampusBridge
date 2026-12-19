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

export function relatedPeople(items: Schema<'UserSearchView'>[], keyword: string, hasContent: boolean) {
  const exact = items.filter(person => person.nickname === keyword)
  if (exact.length) return exact.slice(0, 3)
  return hasContent ? [] : items.slice(0, 3)
}
