import { apiPrefix, request } from './http'
import type { JsonBody, Query, Result } from './types'

export function listContentReviews(params?: Query<'tickets'>) {
  return request<Result<'tickets'>>({ method: 'GET', url: '/admin/content-reviews', params })
}

export function getContentReview(id: string) {
  return request<Result<'ticket'>>({ method: 'GET', url: `/admin/content-reviews/${id}` })
}

export function approveContentReview(id: string) {
  return request<Result<'approve'>>({ method: 'POST', url: `/admin/content-reviews/${id}/approve` })
}

export function contentReviewImageUrl(id: string, fileId: string) {
  return `${apiPrefix}/admin/content-reviews/${id}/images/${fileId}`
}

export function rejectContentReview(id: string, data: JsonBody<'reject'>) {
  return request<Result<'reject'>>({ method: 'POST', url: `/admin/content-reviews/${id}/reject`, data })
}

export function dashboardReportStatus() {
  return request<Result<'reportStatus'>>({ method: 'GET', url: '/admin/dashboard/report-status' })
}

export function dashboardReportTargetType() {
  return request<Result<'reportTargetType'>>({ method: 'GET', url: '/admin/dashboard/report-target-type' })
}

export function dashboardSummary() {
  return request<Result<'summary_1'>>({ method: 'GET', url: '/admin/dashboard/summary' })
}

export function dashboardTaskStatus() {
  return request<Result<'taskStatus'>>({ method: 'GET', url: '/admin/dashboard/task-status' })
}

export function dashboardTodos() {
  return request<Result<'todos'>>({ method: 'GET', url: '/admin/dashboard/todos' })
}

export function dashboardTrends(params?: Query<'trends'>) {
  return request<Result<'trends'>>({ method: 'GET', url: '/admin/dashboard/trends', params })
}

export function listDisputes(params?: Query<'list_2'>) {
  return request<Result<'list_2'>>({ method: 'GET', url: '/admin/disputes', params })
}

export function claimDispute(id: string) {
  return request<Result<'claim'>>({ method: 'POST', url: `/admin/disputes/${id}/claim` })
}

export function ruleDispute(id: string, data: JsonBody<'resolve'>) {
  return request<Result<'resolve'>>({ method: 'POST', url: `/admin/disputes/${id}/ruling`, data })
}

export function getModerationDecision(id: string) {
  return request<Result<'decision'>>({ method: 'GET', url: `/admin/moderation-decisions/${id}` })
}

export function getArchivedPost(id: string) {
  return request<Result<'archive'>>({ method: 'GET', url: `/admin/posts/${id}` })
}

export function listArchivedReplies(id: string, params?: Query<'replies'>) {
  return request<Result<'replies'>>({ method: 'GET', url: `/admin/posts/${id}/replies`, params })
}

export function listReports(params?: Query<'reports'>) {
  return request<Result<'reports'>>({ method: 'GET', url: '/admin/reports', params })
}

export function listReportTargets(params?: Query<'groups'>) {
  return request<Result<'groups'>>({ method: 'GET', url: '/admin/reports/targets', params })
}

export function getReport(id: string) {
  return request<Result<'report'>>({ method: 'GET', url: `/admin/reports/${id}` })
}

export function dismissReport(id: string, data: JsonBody<'dismiss'>) {
  return request<Result<'dismiss'>>({ method: 'POST', url: `/admin/reports/${id}/dismiss`, data })
}

export function reportImageUrl(id: string, fileId: string) {
  return `${apiPrefix}/admin/reports/${id}/images/${fileId}`
}

export function punishReport(id: string, data: JsonBody<'punish'>) {
  return request<Result<'punish'>>({ method: 'POST', url: `/admin/reports/${id}/punish`, data })
}

export function listVerifications(params?: Query<'listVerifications'>) {
  return request<Result<'listVerifications'>>({ method: 'GET', url: '/admin/verifications', params })
}

export function approveVerification(id: string) {
  return request<Result<'approveVerification'>>({ method: 'POST', url: `/admin/verifications/${id}/approve` })
}

export function rejectVerification(id: string, data: JsonBody<'rejectVerification'>) {
  return request<Result<'rejectVerification'>>({ method: 'POST', url: `/admin/verifications/${id}/reject`, data })
}

export function listAdminUsers(params?: Query<'listAdminUsers'>) {
  return request<Result<'listAdminUsers'>>({ method: 'GET', url: '/admin/users', params })
}

export function disableAdminUser(userId: string, data: JsonBody<'disableUser'> = {}) {
  return request<Result<'disableUser'>>({ method: 'POST', url: `/admin/users/${userId}/disable`, data })
}

export function enableAdminUser(userId: string) {
  return request<Result<'enableUser'>>({ method: 'POST', url: `/admin/users/${userId}/enable` })
}
