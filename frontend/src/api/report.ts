import { request } from './http'
import type { JsonBody, Query, Result } from './types'

export function listMyReports(params?: Query<'mine'>) {
  return request<Result<'mine'>>({ method: 'GET', url: '/reports', params })
}

export function submitReport(data: JsonBody<'submit'>) {
  return request<Result<'submit'>>({ method: 'POST', url: '/reports', data })
}

export function getReportDecision(id: number) {
  return request<Result<'result'>>({ method: 'GET', url: `/reports/${id}/decision` })
}
