import { getBusinessImage, jsonPart, multipart, request } from './http'
import type { Query, Result, Schema } from './types'

export function sendEmailChangeCode(data: Schema<'EmailRequest'>) {
  return request<void>({ method: 'PUT', url: '/account/email', data })
}

export function confirmEmailChange(data: Schema<'EmailCodeRequest'>) {
  return request<void>({ method: 'PUT', url: '/account/email/confirm', data })
}

export function changePassword(data: Schema<'ChangePasswordRequest'>) {
  return request<void>({ method: 'PUT', url: '/account/password', data })
}

export function frozenTasks(params: Query<'frozenTasks'>) {
  return request<Result<'frozenTasks'>>({ method: 'GET', url: '/users/me/frozen-tasks', params })
}

export function creditHistory(params: Query<'creditHistory'>) {
  return request<Result<'creditHistory'>>({ method: 'GET', url: '/users/me/credit-history', params })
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

export function getTaskOverview(params: Query<'taskOverview'>) {
  return request<Result<'taskOverview'>>({ method: 'GET', url: '/users/me/tasks/overview', params })
}

export function pendingTaskCount() {
  return request<Result<'pendingTaskCount'>>({ method: 'GET', url: '/users/me/tasks/pending-count' })
}

export function listMyTasks(params?: Query<'listMyTasks'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultTaskListItemView'>['data']>>({ method: 'GET', url: '/users/me/tasks', params })
}

export function listMyPosts(params?: Query<'listMyPosts'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultPostView'>['data']>>({ method: 'GET', url: '/users/me/posts', params })
}

export function searchUsers(params?: Query<'searchUsers'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultUserSearchView'>['data']>>({ method: 'GET', url: '/users/search', params })
}

export function readAvatar(userId: number) {
  return getBusinessImage(`/api/v1/users/${userId}/avatar`)
}

export function getUserHomepage(userId: number) {
  return request<NonNullable<Schema<'ApiResponseUserHomepageView'>['data']>>({ method: 'GET', url: `/users/${userId}/profile` })
}

export function followUser(userId: number) {
  return request<void>({ method: 'POST', url: `/users/${userId}/follow` })
}

export function unfollowUser(userId: number) {
  return request<void>({ method: 'DELETE', url: `/users/${userId}/follow` })
}

export function listUserFollowing(userId: number, params?: Query<'following'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultUserFollowView'>['data']>>({ method: 'GET', url: `/users/${userId}/following`, params })
}

export function listUserFollowers(userId: number, params?: Query<'followers'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultUserFollowView'>['data']>>({ method: 'GET', url: `/users/${userId}/followers`, params })
}

export function listUserPosts(userId: number, params?: Query<'publicPosts'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultPostView'>['data']>>({ method: 'GET', url: `/users/${userId}/posts`, params })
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

export function cancelCurrentVerification(verificationId: number) {
  return request<NonNullable<Schema<'ApiResponseVerificationCancelledView'>['data']>>({ method: 'DELETE', url: '/verifications/current', params: { verificationId } })
}

export function readImage(verificationId: number) {
  return getBusinessImage(`/api/v1/verifications/${verificationId}/image`)
}
