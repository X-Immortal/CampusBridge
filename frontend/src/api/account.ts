import { ApiError, getBusinessImage, jsonPart, multipart, request } from './http'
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

export function getPointAccount() {
  return request<Result<'account'>>({ method: 'GET', url: '/points' })
}

export function checkIn() {
  return request<Result<'checkIn'>>({ method: 'POST', url: '/points/check-ins' })
}

export function listTransactions(params?: Query<'transactions'>) {
  return request<Result<'transactions'>>({ method: 'GET', url: '/points/transactions', params })
}

export function getCurrentUser() {
  return request<Result<'getCurrentUser'>>({ method: 'GET', url: '/users/me' })
}

export function uploadAvatar(file: File) {
  return request<Result<'uploadAvatar'>>({ method: 'POST', url: '/users/me/avatar', data: multipart({ file }) })
}

export function getMyProfile() {
  return request<Result<'getMyProfile'>>({ method: 'GET', url: '/users/me/profile' })
}

export function updateMyProfile(data: Schema<'UpdateUserProfileRequest'>) {
  return request<Result<'updateMyProfile'>>({ method: 'PUT', url: '/users/me/profile', data })
}

export function listPendingTasks(params: Query<'taskOverview'>) {
  return request<Result<'taskOverview'>>({ method: 'GET', url: '/users/me/tasks/pending', params })
}

export function pendingTaskCount() {
  return request<Result<'pendingTaskCount'>>({ method: 'GET', url: '/users/me/tasks/pending-count' })
}

export function listMyTasks(params?: Query<'listMyTasks'>) {
  return request<Result<'listMyTasks'>>({ method: 'GET', url: '/users/me/tasks', params })
}

export function listMyPosts(params?: Query<'listMyPosts'>) {
  return request<Result<'listMyPosts'>>({ method: 'GET', url: '/users/me/posts', params })
}

export function searchUsers(params?: Query<'searchUsers'>) {
  return request<Result<'searchUsers'>>({ method: 'GET', url: '/users/search', params })
}

export function readAvatar(userId: number) {
  return getBusinessImage(`/api/v1/users/${userId}/avatar`)
}

export function getUserHomepage(userId: number) {
  return request<Result<'getUserHomepage'>>({ method: 'GET', url: `/users/${userId}/profile` })
}

export function followUser(userId: number) {
  return request<void>({ method: 'POST', url: `/users/${userId}/follow` })
}

export function unfollowUser(userId: number) {
  return request<void>({ method: 'DELETE', url: `/users/${userId}/follow` })
}

export function listUserFollowing(userId: number, params?: Query<'following'>) {
  return request<Result<'following'>>({ method: 'GET', url: `/users/${userId}/following`, params })
}

export function listUserFollowers(userId: number, params?: Query<'followers'>) {
  return request<Result<'followers'>>({ method: 'GET', url: `/users/${userId}/followers`, params })
}

export function listUserPosts(userId: number, params?: Query<'publicPosts'>) {
  return request<Result<'publicPosts'>>({ method: 'GET', url: `/users/${userId}/posts`, params })
}

export function getReviewSummary(userId: number) {
  return request<Result<'summary'>>({ method: 'GET', url: `/users/${userId}/review-summary` })
}

export function listUserReviews(userId: number, params?: Query<'list'>) {
  return request<Result<'list'>>({ method: 'GET', url: `/users/${userId}/reviews`, params })
}

export function publicTasks(userId: number, params?: Query<'publicTasks'>) {
  return request<Result<'publicTasks'>>({ method: 'GET', url: `/users/${userId}/tasks`, params })
}

export async function getMyVerification() {
  try {
    return await request<Result<'getMyVerification'> | null>({ method: 'GET', url: '/verifications' })
  } catch (cause) {
    if (cause instanceof ApiError && cause.code === 'VERIFICATION_NOT_FOUND') return null
    throw cause
  }
}

export function submitVerification(data: Schema<'CreateVerificationRequest'>, file: File) {
  return request<Result<'submitVerificationImage'>>({ method: 'POST', url: '/verifications', data: multipart({ data: jsonPart(data), file }) })
}

export function cancelCurrentVerification(verificationId: number) {
  return request<Result<'cancelCurrentVerification'>>({ method: 'DELETE', url: '/verifications/current', params: { verificationId } })
}

export function readImage(verificationId: number) {
  return getBusinessImage(`/api/v1/verifications/${verificationId}/image`)
}
