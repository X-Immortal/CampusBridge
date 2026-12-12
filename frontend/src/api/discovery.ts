import { request } from './http'
import type { Query, Result, Schema } from './types'

export function listContent(params?: Query<'listContent'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultContentItemView'>['data']>>({ method: 'GET', url: '/content', params })
}

export function contentTitles(params: Query<'contentTitles'>) {
  return request<Result<'contentTitles'>>({ method: 'GET', url: '/content/titles', params })
}

export function getRecommendations() {
  return request<NonNullable<Schema<'ApiResponseHomeRecommendationsView'>['data']>>({ method: 'GET', url: '/home/recommendations' })
}
