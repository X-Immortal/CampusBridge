import { jsonPart, multipart, request } from './http'
import type { JsonBody, Query, Result } from './types'

export function getDispute(id: string) {
  return request<Result<'detail'>>({ method: 'GET', url: `/disputes/${id}` })
}

export function addEvidence(id: string, data: JsonBody<'evidence'>) {
  return request<Result<'evidence'>>({ method: 'POST', url: `/disputes/${id}/evidence`, data })
}

export function addEvidenceImages(id: string, files: readonly File[], note?: string) {
  return request<Result<'evidenceWithImages'>>({ method: 'POST', url: `/disputes/${id}/evidence/images`, data: multipart({ files, note }) })
}

export function pageMyApplications(params: Query<'pageMyApplications'>) {
  return request<Result<'pageMyApplications'>>({ method: 'GET', url: '/task-applications/mine/page', params })
}

export function withdrawApplication(applicationId: string) {
  return request<Result<'withdrawApplication'>>({ method: 'DELETE', url: `/task-applications/${applicationId}` })
}

export function pageTaskDrafts(params: Query<'pageTaskDrafts'>) {
  return request<Result<'pageTaskDrafts'>>({ method: 'GET', url: '/task-drafts/page', params })
}

export function createTaskDraft(data: JsonBody<'createTaskDraft'>) {
  return request<Result<'createTaskDraft'>>({ method: 'POST', url: '/task-drafts', data })
}

export function deleteTaskDraft(draftId: string, draftVersion: number) {
  return request<Result<'deleteTaskDraft'>>({ method: 'DELETE', url: `/task-drafts/${draftId}`, params: { draftVersion } })
}

export function getTaskDraft(draftId: string) {
  return request<Result<'getTaskDraft'>>({ method: 'GET', url: `/task-drafts/${draftId}` })
}

export function updateTaskDraft(draftId: string, draftVersion: number, data: JsonBody<'updateTaskDraft'>) {
  return request<Result<'updateTaskDraft'>>({ method: 'PUT', url: `/task-drafts/${draftId}`, params: { draftVersion }, data })
}

export function publishTaskDraft(draftId: string, draftVersion: number, data: JsonBody<'publishTaskDraft'>) {
  return request<Result<'publishTaskDraft'>>({ method: 'POST', url: `/task-drafts/${draftId}/publish`, params: { draftVersion }, data })
}

export function createTask(data: JsonBody<'createTask'>) {
  return request<Result<'createTask'>>({ method: 'POST', url: '/tasks', data })
}

export function getTaskDetail(taskId: string) {
  return request<Result<'getTaskDetail'>>({ method: 'GET', url: `/tasks/${taskId}` })
}

export function editTask(taskId: string, data: JsonBody<'editTask'>) {
  return request<Result<'editTask'>>({ method: 'PUT', url: `/tasks/${taskId}`, data })
}

export function acceptDirect(taskId: string, data: JsonBody<'acceptDirect'>) {
  return request<Result<'acceptDirect'>>({ method: 'POST', url: `/tasks/${taskId}/accept`, data })
}

export function listApplications(taskId: string) {
  return request<Result<'listApplications'>>({ method: 'GET', url: `/tasks/${taskId}/applications` })
}

export function createApplication(taskId: string, data: JsonBody<'createApplication'>) {
  return request<Result<'createApplication'>>({ method: 'POST', url: `/tasks/${taskId}/applications`, data })
}

export function acceptApplication(taskId: string, applicationId: string, data: JsonBody<'acceptApplication'>) {
  return request<Result<'acceptApplication'>>({ method: 'POST', url: `/tasks/${taskId}/applications/${applicationId}/accept`, data })
}

export function cancelTask(taskId: string) {
  return request<Result<'cancelTask'>>({ method: 'POST', url: `/tasks/${taskId}/cancel` })
}

export function submitCompletion(taskId: string, data: JsonBody<'submitCompletionWithImages'>, files: readonly File[] = []) {
  return request<Result<'submitCompletionWithImages'>>({ method: 'POST', url: `/tasks/${taskId}/completion`, data: files.length ? multipart({ data: jsonPart(data), files }) : data })
}

export function confirmCompletion(taskId: string, data: JsonBody<'confirmCompletion'>) {
  return request<Result<'confirmCompletion'>>({ method: 'POST', url: `/tasks/${taskId}/completion/confirm`, data })
}

export function rejectCompletion(taskId: string, data: JsonBody<'rejectCompletion'>) {
  return request<Result<'rejectCompletion'>>({ method: 'POST', url: `/tasks/${taskId}/completion/reject`, data })
}

export function openDispute(taskId: string, data: JsonBody<'openWithImages'>, files: readonly File[] = []) {
  return request<Result<'openWithImages'>>({ method: 'POST', url: `/tasks/${taskId}/disputes`, data: files.length ? multipart({ data: jsonPart(data), files }) : data })
}

export function extendTask(taskId: string, data: JsonBody<'extendTask'>) {
  return request<Result<'extendTask'>>({ method: 'POST', url: `/tasks/${taskId}/extend`, data })
}

export function proposeNegotiation(taskId: string, data: JsonBody<'proposeNegotiation'>) {
  return request<Result<'proposeNegotiation'>>({ method: 'POST', url: `/tasks/${taskId}/negotiations`, data })
}

export function handleNegotiation(taskId: string, id: string, data: JsonBody<'handleNegotiation'>) {
  return request<Result<'handleNegotiation'>>({
    method: 'POST', url: `/tasks/${taskId}/negotiations/${id}/decision`, data
  })
}

export function listReviews(taskId: string) {
  return request<Result<'listReviews'>>({ method: 'GET', url: `/tasks/${taskId}/reviews` })
}

export function createReview(taskId: string, data: JsonBody<'createReview'>) {
  return request<Result<'createReview'>>({ method: 'POST', url: `/tasks/${taskId}/reviews`, data })
}
