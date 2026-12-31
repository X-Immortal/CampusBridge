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

export function deletePost(postId: number) {
  return request<Result<'deletePost'>>({ method: 'DELETE', url: `/posts/${postId}` })
}

export function getPostDetail(postId: number) {
  return request<Result<'getPostDetail'>>({ method: 'GET', url: `/posts/${postId}` })
}

export function updatePost(postId: number, data: JsonBody<'updatePost'>, files: readonly File[] = []) {
  return request<Result<'updatePost'>>({
    method: 'PUT',
    url: `/posts/${postId}`,
    data: files.length ? multipart({ data: jsonPart(data), files }) : data
  })
}

export function closePost(postId: number) {
  return request<Result<'closePost'>>({ method: 'POST', url: `/posts/${postId}/close` })
}

export function cancelInteraction(postId: number, params: Query<'cancelInteraction'>) {
  return request<Result<'cancelInteraction'>>({ method: 'DELETE', url: `/posts/${postId}/interactions`, params })
}

export function createInteraction(postId: number, data: JsonBody<'createInteraction'>) {
  return request<Result<'createInteraction'>>({ method: 'POST', url: `/posts/${postId}/interactions`, data })
}

export function reopenPost(postId: number) {
  return request<Result<'reopenPost'>>({ method: 'POST', url: `/posts/${postId}/reopen` })
}

export function listReplies(postId: number, params?: Query<'listReplies'>) {
  return request<Result<'listReplies'>>({ method: 'GET', url: `/posts/${postId}/replies`, params })
}

export function locateReply(postId: number, replyId: number) {
  return request<Result<'locateReply'>>({ method: 'GET', url: `/posts/${postId}/replies/${replyId}/location` })
}

export function listReplyChildren(postId: number, rootReplyId: number, params?: Query<'listChildren'>) {
  return request<Result<'listChildren'>>({ method: 'GET', url: `/posts/${postId}/replies/${rootReplyId}/children`, params })
}

export function createReply(postId: number, data: JsonBody<'createReply'>) {
  return request<Result<'createReply'>>({ method: 'POST', url: `/posts/${postId}/replies`, data })
}

export function deleteReply(postId: number, replyId: number) {
  return request<Result<'deleteReply'>>({ method: 'DELETE', url: `/posts/${postId}/replies/${replyId}` })
}

export function likeReply(postId: number, replyId: number) {
  return request<Result<'likeReply'>>({ method: 'POST', url: `/posts/${postId}/replies/${replyId}/like` })
}

export function unlikeReply(postId: number, replyId: number) {
  return request<Result<'unlikeReply'>>({ method: 'DELETE', url: `/posts/${postId}/replies/${replyId}/like` })
}

export function pinReply(postId: number, replyId: number) {
  return request<Result<'pinReply'>>({ method: 'POST', url: `/posts/${postId}/replies/${replyId}/pin` })
}

export function unpinReply(postId: number) {
  return request<Result<'unpinReply'>>({ method: 'DELETE', url: `/posts/${postId}/pin` })
}
