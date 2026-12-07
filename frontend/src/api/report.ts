import { request } from './http'
import type { Query, Schema } from './types'

export function listMyReports(params?: Query<'mine'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultMyReport'>['data']>>({ method: 'GET', url: '/reports', params })
}

export function submitReport(data: Schema<'CreateReport'>) {
  return request<NonNullable<Schema<'ApiResponseMyReport'>['data']>>({ method: 'POST', url: '/reports', data })
}

export function getReportDecision(id: number) {
  return request<NonNullable<Schema<'ApiResponseReportDecisionView'>['data']>>({ method: 'GET', url: `/reports/${id}/decision` })
}
