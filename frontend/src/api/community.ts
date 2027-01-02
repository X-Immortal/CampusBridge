import { jsonPart, multipart, request } from './http'
import type { JsonBody, Query, Result } from './types'

export function createPost(data: JsonBody<'createPostWithImages'>, files: readonly File[] = []) {
  return request<Result<'createPostWithImages'>>({ method: 'POST', url: '/posts', data: files.length ? multipart({ data: jsonPart(data), files }) : data })
}

export function getMarkedPosts(params?: Query<'getMarkedPosts'>) {
  return request<Result<'getMarkedPosts'>>({ method: 'GET', url: '/posts/marked', params })
}

export function getRecommendedTags() {
  return request<Result<'recommendedTags'>>({ method: 'GET', url: '/posts/tags/recommended' })
}

export function listMyRepliedPosts(params?: Query<'listMyRepliedPosts'>) {
  return request<Result<'listMyRepliedPosts'>>({ method: 'GET', url: '/posts/replied', params })
}

export function deletePost(postId: string) {
  return request<Result<'deletePost'>>({ method: 'DELETE', url: `/posts/${postId}` })
}

export function getPostDetail(postId: string) {
  return request<Result<'getPostDetail'>>({ method: 'GET', url: `/posts/${postId}` })
}

export function updatePost(postId: string, data: JsonBody<'updatePost'>, files: readonly File[] = []) {
  return request<Result<'updatePost'>>({
    method: 'PUT',
    url: `/posts/${postId}`,
    data: files.length ? multipart({ data: jsonPart(data), files }) : data
  })
}

export function closePost(postId: string) {
  return request<Result<'closePost'>>({ method: 'POST', url: `/posts/${postId}/close` })
}

export function cancelInteraction(postId: string, params: Query<'cancelInteraction'>) {
  return request<Result<'cancelInteraction'>>({ method: 'DELETE', url: `/posts/${postId}/interactions`, params })
}

export function createInteraction(postId: string, data: JsonBody<'createInteraction'>) {
  return request<Result<'createInteraction'>>({ method: 'POST', url: `/posts/${postId}/interactions`, data })
}

export function reopenPost(postId: string) {
  return request<Result<'reopenPost'>>({ method: 'POST', url: `/posts/${postId}/reopen` })
}

export function listReplies(postId: string, params?: Query<'listReplies'>) {
  return request<Result<'listReplies'>>({ method: 'GET', url: `/posts/${postId}/replies`, params })
}

export function locateReply(postId: string, replyId: string) {
  return request<Result<'locateReply'>>({ method: 'GET', url: `/posts/${postId}/replies/${replyId}/location` })
}

export function listReplyChildren(postId: string, rootReplyId: string, params?: Query<'listChildren'>) {
  return request<Result<'listChildren'>>({ method: 'GET', url: `/posts/${postId}/replies/${rootReplyId}/children`, params })
}

export function createReply(postId: string, data: JsonBody<'createReply'>) {
  return request<Result<'createReply'>>({ method: 'POST', url: `/posts/${postId}/replies`, data })
}

export function deleteReply(postId: string, replyId: string) {
  return request<Result<'deleteReply'>>({ method: 'DELETE', url: `/posts/${postId}/replies/${replyId}` })
}

export function likeReply(postId: string, replyId: string) {
  return request<Result<'likeReply'>>({ method: 'POST', url: `/posts/${postId}/replies/${replyId}/like` })
}

export function unlikeReply(postId: string, replyId: string) {
  return request<Result<'unlikeReply'>>({ method: 'DELETE', url: `/posts/${postId}/replies/${replyId}/like` })
}

export function pinReply(postId: string, replyId: string) {
  return request<Result<'pinReply'>>({ method: 'POST', url: `/posts/${postId}/replies/${replyId}/pin` })
}

export function unpinReply(postId: string) {
  return request<Result<'unpinReply'>>({ method: 'DELETE', url: `/posts/${postId}/pin` })
}
