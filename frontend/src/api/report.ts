import { request } from './http'
import type { Query, Result, Schema } from './types'

export function listMyReports(params?: Query<'mine'>) {
  return request<Result<'mine'>>({ method: 'GET', url: '/reports', params })
}

export function submitReport(data: Schema<'CreateReport'>) {
  return request<Result<'submit'>>({ method: 'POST', url: '/reports', data })
}

export function getReportDecision(id: number) {
  return request<Result<'result'>>({ method: 'GET', url: `/reports/${id}/decision` })
}
