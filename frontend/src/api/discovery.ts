import { request } from './http'
import type { Query, Schema } from './types'

export function listContent(params?: Query<'listContent'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultContentItemView'>['data']>>({ method: 'GET', url: '/content', params })
}

export function getRecommendations() {
  return request<NonNullable<Schema<'ApiResponseHomeRecommendationsView'>['data']>>({ method: 'GET', url: '/home/recommendations' })
}
