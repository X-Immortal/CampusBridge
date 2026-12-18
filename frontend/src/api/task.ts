import { getBusinessImage, jsonPart, multipart, request } from './http'
import type { Query, Result, Schema } from './types'

export function getDispute(id: number) {
  return request<NonNullable<Schema<'ApiResponseDisputeView'>['data']>>({ method: 'GET', url: `/disputes/${id}` })
}

export function addEvidence(id: number, data: Schema<'DisputeEvidenceRequest'>) {
  return request<void>({ method: 'POST', url: `/disputes/${id}/evidence`, data })
}

export function addEvidenceImages(id: number, files: readonly File[], note?: string) {
  return request<void>({ method: 'POST', url: `/disputes/${id}/evidence/images`, data: multipart({ files, note }) })
}

export function image(id: number, fileId: number) {
  return getBusinessImage(`/api/v1/disputes/${id}/images/${fileId}`)
}

export function getFulfillmentDetail(fulfillmentId: number) {
  return request<NonNullable<Schema<'ApiResponseFulfillmentDetailView'>['data']>>({ method: 'GET', url: `/fulfillments/${fulfillmentId}` })
}

export function pageMyApplications(params: Query<'pageMyApplications'>) {
  return request<Result<'pageMyApplications'>>({ method: 'GET', url: '/task-applications/mine/page', params })
}

export function withdrawApplication(applicationId: number) {
  return request<NonNullable<Schema<'ApiResponseTaskApplicationView'>['data']>>({ method: 'DELETE', url: `/task-applications/${applicationId}` })
}

export function pageTaskDrafts(params: Query<'pageTaskDrafts'>) {
  return request<Result<'pageTaskDrafts'>>({ method: 'GET', url: '/task-drafts/page', params })
}

export function createTaskDraft(data: Schema<'SaveTaskDraftRequest'>) {
  return request<NonNullable<Schema<'ApiResponseTaskDraftView'>['data']>>({ method: 'POST', url: '/task-drafts', data })
}

export function deleteTaskDraft(draftId: number, draftVersion: number) {
  return request<void>({ method: 'DELETE', url: `/task-drafts/${draftId}`, params: { draftVersion } })
}

export function getTaskDraft(draftId: number) {
  return request<NonNullable<Schema<'ApiResponseTaskDraftView'>['data']>>({ method: 'GET', url: `/task-drafts/${draftId}` })
}

export function updateTaskDraft(draftId: number, draftVersion: number, data: Schema<'SaveTaskDraftRequest'>) {
  return request<NonNullable<Schema<'ApiResponseTaskDraftView'>['data']>>({ method: 'PUT', url: `/task-drafts/${draftId}`, params: { draftVersion }, data })
}

export function publishTaskDraft(draftId: number, draftVersion: number, data: Schema<'CreateTaskRequest'>) {
  return request<NonNullable<Schema<'ApiResponseTaskView'>['data']>>({ method: 'POST', url: `/task-drafts/${draftId}/publish`, params: { draftVersion }, data })
}

export function listTasks(params?: Query<'listTasks'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultTaskListItemView'>['data']>>({ method: 'GET', url: '/tasks', params })
}

export function createTask(data: Schema<'CreateTaskRequest'>) {
  return request<NonNullable<Schema<'ApiResponseTaskView'>['data']>>({ method: 'POST', url: '/tasks', data })
}

export function getTaskDetail(taskId: number) {
  return request<NonNullable<Schema<'ApiResponseTaskListItemView'>['data']>>({ method: 'GET', url: `/tasks/${taskId}` })
}

export function acceptDirect(taskId: number) {
  return request<NonNullable<Schema<'ApiResponseTaskFulfillmentView'>['data']>>({ method: 'POST', url: `/tasks/${taskId}/accept` })
}

export function listApplications(taskId: number) {
  return request<NonNullable<Schema<'ApiResponseListTaskCandidateView'>['data']>>({ method: 'GET', url: `/tasks/${taskId}/applications` })
}

export function createApplication(taskId: number, data: Schema<'CreateTaskApplicationRequest'>) {
  return request<NonNullable<Schema<'ApiResponseTaskApplicationView'>['data']>>({ method: 'POST', url: `/tasks/${taskId}/applications`, data })
}

export function acceptApplication(taskId: number, applicationId: number) {
  return request<NonNullable<Schema<'ApiResponseTaskApplicationView'>['data']>>({ method: 'POST', url: `/tasks/${taskId}/applications/${applicationId}/accept` })
}

export function cancelTask(taskId: number) {
  return request<void>({ method: 'POST', url: `/tasks/${taskId}/cancel` })
}

export function submitCompletion(taskId: number, data: Schema<'SubmitCompletionRequest'>, files: readonly File[] = []) {
  return request<NonNullable<Schema<'ApiResponseCompletionProofView'>['data']>>({ method: 'POST', url: `/tasks/${taskId}/completion`, data: files.length ? multipart({ data: jsonPart(data), files }) : data })
}

export function confirmCompletion(taskId: number, data: Schema<'ConfirmCompletionRequest'>) {
  return request<void>({ method: 'POST', url: `/tasks/${taskId}/completion/confirm`, data })
}

export function rejectCompletion(taskId: number, data: Schema<'CompletionReasonRequest'>) {
  return request<void>({ method: 'POST', url: `/tasks/${taskId}/completion/reject`, data })
}

export function readCompletionImage(taskId: number, proofId: number, fileId: number) {
  return getBusinessImage(`/api/v1/tasks/${taskId}/completion/${proofId}/images/${fileId}`)
}

export function openDispute(taskId: number, data: Schema<'OpenDisputeRequest'>, files: readonly File[] = []) {
  return request<NonNullable<Schema<'ApiResponseTaskDisputeView'>['data']>>({ method: 'POST', url: `/tasks/${taskId}/disputes`, data: files.length ? multipart({ data: jsonPart(data), files }) : data })
}

export function listTaskFulfillments(taskId: number) {
  return request<NonNullable<Schema<'ApiResponseListFulfillmentView'>['data']>>({ method: 'GET', url: `/tasks/${taskId}/fulfillments` })
}

export function proposeNegotiation(taskId: number, fulfillmentId: number, data: Schema<'ProposeNegotiationRequest'>) {
  return request<Schema<'NegotiationView'>>({
    method: 'POST', url: '/tasks/' + taskId + '/fulfillments/' + fulfillmentId + '/negotiations', data
  })
}

export function handleNegotiation(taskId: number, fulfillmentId: number, id: number, data: Schema<'HandleNegotiationRequest'>) {
  return request<Schema<'NegotiationView'>>({
    method: 'POST', url: '/tasks/' + taskId + '/fulfillments/' + fulfillmentId + '/negotiations/' + id + '/decision', data
  })
}

export function listReviews(taskId: number, params?: Query<'listReviews'>) {
  return request<NonNullable<Schema<'ApiResponseListReviewView'>['data']>>({ method: 'GET', url: `/tasks/${taskId}/reviews`, params })
}

export function createReview(taskId: number, data: Schema<'CreateReviewRequest'>) {
  return request<NonNullable<Schema<'ApiResponseReviewView'>['data']>>({ method: 'POST', url: `/tasks/${taskId}/reviews`, data })
}
