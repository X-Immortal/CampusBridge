import { request } from './http'
import type { operations } from './generated/schema'
import type { Result } from './types'

export type ReviewTarget = operations['getMyContentReview']['parameters']['path']['targetType']

export function getMyContentReview(type: ReviewTarget, id: number) {
  return request<Result<'getMyContentReview'>>({ method: 'GET', url: `/users/me/content-reviews/${type}/${id}` })
}
