import { getBusinessImage, jsonPart, multipart, request } from './http'
import type { Query, Schema } from './types'

export function listPosts(params?: Query<'listPosts'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultPostView'>['data']>>({ method: 'GET', url: '/posts', params })
}

export function createPost(data: Schema<'CreatePostRequest'>, files: readonly File[] = []) {
  return request<NonNullable<Schema<'ApiResponsePostView'>['data']>>({ method: 'POST', url: '/posts', data: files.length ? multipart({ data: jsonPart(data), files }) : data })
}

export function getMarkedPosts(params?: Query<'getMarkedPosts'>) {
  return request<NonNullable<Schema<'ApiResponseListPostView'>['data']>>({ method: 'GET', url: '/posts/marked', params })
}

export function getRecommendedTags() {
  return request<string[]>({ method: 'GET', url: '/posts/tags/recommended' })
}

export function listMyRepliedPosts(params?: Query<'listMyRepliedPosts'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultMyReplyPostView'>['data']>>({ method: 'GET', url: '/posts/replied', params })
}

export function deletePost(postId: number) {
  return request<void>({ method: 'DELETE', url: `/posts/${postId}` })
}

export function getPostDetail(postId: number) {
  return request<NonNullable<Schema<'ApiResponsePostDetailView'>['data']>>({ method: 'GET', url: `/posts/${postId}` })
}

export function updatePost(postId: number, data: Schema<'UpdatePostRequest'>, files: readonly File[] = []) {
  return request<NonNullable<Schema<'ApiResponsePostView'>['data']>>({
    method: 'PUT',
    url: `/posts/${postId}`,
    data: files.length ? multipart({ data: jsonPart(data), files }) : data
  })
}

export function closePost(postId: number) {
  return request<NonNullable<Schema<'ApiResponsePostView'>['data']>>({ method: 'POST', url: `/posts/${postId}/close` })
}

export function readImage_1(postId: number, fileId: number) {
  return getBusinessImage(`/api/v1/posts/${postId}/images/${fileId}`)
}

export function cancelInteraction(postId: number, params: Query<'cancelInteraction'>) {
  return request<void>({ method: 'DELETE', url: `/posts/${postId}/interactions`, params })
}

export function createInteraction(postId: number, data: Schema<'CreatePostInteractionRequest'>) {
  return request<NonNullable<Schema<'ApiResponsePostInteractionView'>['data']>>({ method: 'POST', url: `/posts/${postId}/interactions`, data })
}

export function reopenPost(postId: number) {
  return request<NonNullable<Schema<'ApiResponsePostView'>['data']>>({ method: 'POST', url: `/posts/${postId}/reopen` })
}

export function listReplies(postId: number, params?: Query<'listReplies'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultReplyView'>['data']>>({ method: 'GET', url: `/posts/${postId}/replies`, params })
}

export function locateReply(postId: number, replyId: number) {
  return request<Schema<'ReplyLocation'>>({ method: 'GET', url: `/posts/${postId}/replies/${replyId}/location` })
}

export function listReplyChildren(postId: number, rootReplyId: number, params?: Query<'listChildren'>) {
  return request<NonNullable<Schema<'ApiResponsePagedResultReplyView'>['data']>>({ method: 'GET', url: `/posts/${postId}/replies/${rootReplyId}/children`, params })
}

export function createReply(postId: number, data: Schema<'CreateReplyRequest'>) {
  return request<NonNullable<Schema<'ApiResponseReplyView'>['data']>>({ method: 'POST', url: `/posts/${postId}/replies`, data })
}

export function deleteReply(postId: number, replyId: number) {
  return request<void>({ method: 'DELETE', url: `/posts/${postId}/replies/${replyId}` })
}

export function likeReply(postId: number, replyId: number) {
  return request<NonNullable<Schema<'ApiResponsePostInteractionView'>['data']>>({ method: 'POST', url: `/posts/${postId}/replies/${replyId}/like` })
}

export function unlikeReply(postId: number, replyId: number) {
  return request<void>({ method: 'DELETE', url: `/posts/${postId}/replies/${replyId}/like` })
}

export function pinReply(postId: number, replyId: number) {
  return request<NonNullable<Schema<'ApiResponsePinnedReplyView'>['data']>>({ method: 'POST', url: `/posts/${postId}/replies/${replyId}/pin` })
}

export function unpinReply(postId: number) {
  return request<void>({ method: 'DELETE', url: `/posts/${postId}/pin` })
}
