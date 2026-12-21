import { getBusinessImage, request } from './http'
import type { Query, Result, Schema } from './types'

export function listContentReviews(params?: Query<'tickets'>) {
  return request<Result<'tickets'>>({ method: 'GET', url: '/admin/content-reviews', params })
}

export function getContentReview(id: number) {
  return request<Result<'ticket'>>({ method: 'GET', url: `/admin/content-reviews/${id}` })
}

export function approveContentReview(id: number) {
  return request<Result<'approve'>>({ method: 'POST', url: `/admin/content-reviews/${id}/approve` })
}

export function ticketImage(id: number, fileId: number) {
  return getBusinessImage(`/api/v1/admin/content-reviews/${id}/images/${fileId}`)
}

export function rejectContentReview(id: number, data: Schema<'ReviewReason'>) {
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

export function claimDispute(id: number) {
  return request<Result<'claim'>>({ method: 'POST', url: `/admin/disputes/${id}/claim` })
}

export function ruleDispute(id: number, data: Schema<'ResolveDisputeRequest'>) {
  return request<Result<'resolve'>>({ method: 'POST', url: `/admin/disputes/${id}/ruling`, data })
}

export function getModerationDecision(id: number) {
  return request<Result<'decision'>>({ method: 'GET', url: `/admin/moderation-decisions/${id}` })
}

export function getArchivedPost(id: number) {
  return request<Result<'archive'>>({ method: 'GET', url: `/admin/posts/${id}` })
}

export function listArchivedReplies(id: number, params?: Query<'replies'>) {
  return request<Result<'replies'>>({ method: 'GET', url: `/admin/posts/${id}/replies`, params })
}

export function listReports(params?: Query<'reports'>) {
  return request<Result<'reports'>>({ method: 'GET', url: '/admin/reports', params })
}

export function listReportTargets(params?: Query<'groups'>) {
  return request<Result<'groups'>>({ method: 'GET', url: '/admin/reports/targets', params })
}

export function getReport(id: number) {
  return request<Result<'report'>>({ method: 'GET', url: `/admin/reports/${id}` })
}

export function dismissReport(id: number, data: Schema<'DismissReportRequest'>) {
  return request<Result<'dismiss'>>({ method: 'POST', url: `/admin/reports/${id}/dismiss`, data })
}

export function reportImage(id: number, fileId: number) {
  return getBusinessImage(`/api/v1/admin/reports/${id}/images/${fileId}`)
}

export function punishReport(id: number, data: Schema<'PunishReportRequest'>) {
  return request<Result<'punish'>>({ method: 'POST', url: `/admin/reports/${id}/punish`, data })
}

export function listVerifications(params?: Query<'listVerifications'>) {
  return request<Result<'listVerifications'>>({ method: 'GET', url: '/admin/verifications', params })
}

export function listPendingVerifications(params?: Query<'listPendingVerifications'>) {
  return request<Result<'listPendingVerifications'>>({ method: 'GET', url: '/admin/verifications/pending', params })
}

export function approveVerification(id: number) {
  return request<Result<'approveVerification'>>({ method: 'POST', url: `/admin/verifications/${id}/approve` })
}

export function rejectVerification(id: number, data: Schema<'ReasonRequest'>) {
  return request<Result<'rejectVerification'>>({ method: 'POST', url: `/admin/verifications/${id}/reject`, data })
}

export function listAdminUsers(params?: Query<'listAdminUsers'>) {
  return request<Result<'listAdminUsers'>>({ method: 'GET', url: '/admin/users', params })
}

export function disableAdminUser(userId: number, data: Schema<'DisableAccountRequest'> = {}) {
  return request<void>({ method: 'POST', url: `/admin/users/${userId}/disable`, data })
}

export function enableAdminUser(userId: number) {
  return request<void>({ method: 'POST', url: `/admin/users/${userId}/enable` })
}
