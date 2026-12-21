import { request } from './http'
import type { Query, Result } from './types'

export function listContent(params?: Query<'listContent'>) {
  return request<Result<'listContent'>>({ method: 'GET', url: '/content', params })
}

export function contentTitles(params: Query<'contentTitles'>) {
  return request<Result<'contentTitles'>>({ method: 'GET', url: '/content/titles', params })
}

export function getRecommendations() {
  return request<Result<'getRecommendations'>>({ method: 'GET', url: '/home/recommendations' })
}
