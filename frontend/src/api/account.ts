import { getBusinessImage, jsonPart, multipart, request } from './http'
import type { Query, Schema } from './types'

export function sendEmailChangeCode(data: Schema<'EmailRequest'>) {
  return request<void>({ method: 'PUT', url: '/account/email', data })
}

export function confirmEmailChange(data: Schema<'EmailCodeRequest'>) {
  return request<void>({ method: 'PUT', url: '/account/email/confirm', data })
}

export function changePassword(data: Schema<'ChangePasswordRequest'>) {
  return request<void>({ method: 'PUT', url: '/account/password', data })
}

export function getPointAccount() {
  return request<NonNullable<Schema<'ApiResponsePointAccountView'>['data']>>({ method: 'GET', url: '/points' })
}

export function checkIn() {
  return request<NonNullable<Schema<'ApiResponsePointAccountView'>['data']>>({ method: 'POST', url: '/points/check-ins' })
}

export function listTransactions(params?: Query<'transactions'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultPointTransactionView'>['data']>>({ method: 'GET', url: '/points/transactions', params })
}

export function getCurrentUser() {
  return request<NonNullable<Schema<'ApiResponseUserView'>['data']>>({ method: 'GET', url: '/users/me' })
}

export function uploadAvatar(file: File) {
  return request<NonNullable<Schema<'ApiResponseAvatarView'>['data']>>({ method: 'POST', url: '/users/me/avatar', data: multipart({ file }) })
}

export function listMyFulfillments(params?: Query<'listMyFulfillments'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultMyFulfillmentView'>['data']>>({ method: 'GET', url: '/users/me/fulfillments', params })
}

export function getMyProfile() {
  return request<NonNullable<Schema<'ApiResponseUserProfileView'>['data']>>({ method: 'GET', url: '/users/me/profile' })
}

export function updateMyProfile(data: Schema<'UpdateUserProfileRequest'>) {
  return request<NonNullable<Schema<'ApiResponseUserProfileView'>['data']>>({ method: 'PUT', url: '/users/me/profile', data })
}

export function listMyTasks(params?: Query<'listMyTasks'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultTaskListItemView'>['data']>>({ method: 'GET', url: '/users/me/tasks', params })
}

export function readAvatar(userId: number) {
  return getBusinessImage(`/api/v1/users/${userId}/avatar`)
}

export function getUserHomepage(userId: number) {
  return request<NonNullable<Schema<'ApiResponseUserHomepageView'>['data']>>({ method: 'GET', url: `/users/${userId}/profile` })
}

export function getReviewSummary(userId: number) {
  return request<NonNullable<Schema<'ApiResponseReviewSummary'>['data']>>({ method: 'GET', url: `/users/${userId}/review-summary` })
}

export function listUserReviews(userId: number, params?: Query<'list'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultPublicReviewView'>['data']>>({ method: 'GET', url: `/users/${userId}/reviews`, params })
}

export function publicTasks(userId: number, params?: Query<'publicTasks'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultPublicTaskSummary'>['data']>>({ method: 'GET', url: `/users/${userId}/tasks`, params })
}

export function getMyVerification() {
  return request<NonNullable<Schema<'ApiResponseVerificationDetail'>['data']> | null>({ method: 'GET', url: '/verifications' })
}

export function submitVerification(data: Schema<'CreateVerificationRequest'>, file: File) {
  return request<NonNullable<Schema<'ApiResponseVerificationSubmissionView'>['data']>>({ method: 'POST', url: '/verifications', data: multipart({ data: jsonPart(data), file }) })
}

export function cancelCurrentVerification() {
  return request<NonNullable<Schema<'ApiResponseVerificationCancelledView'>['data']>>({ method: 'DELETE', url: '/verifications/current' })
}

export function readImage(verificationId: number) {
  return getBusinessImage(`/api/v1/verifications/${verificationId}/image`)
}
