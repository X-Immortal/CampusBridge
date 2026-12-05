import { businessImageBody } from './imageFiles'

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api/v1'
const AUTH_STORAGE_KEY = 'campusbridge.auth'

export class ApiError extends Error {
  constructor(message, status, code, data) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.data = data
  }
}

function readAuthSnapshot() {
  try {
    return JSON.parse(localStorage.getItem(AUTH_STORAGE_KEY) || '{}')
  } catch {
    return {}
  }
}

async function parseResponse(response) {
  if (response.status === 204) return null
  const text = await response.text()
  if (!text) return null
  try {
    return JSON.parse(text)
  } catch {
    return text
  }
}

async function request(path, { method = 'GET', body, headers = {}, timeoutMs = 3500 } = {}) {
  const auth = readAuthSnapshot()
  const controller = new AbortController()
  const timeout = window.setTimeout(() => controller.abort(), timeoutMs)
  const isFormData = typeof FormData !== 'undefined' && body instanceof FormData
  const requestHeaders = {
    Accept: 'application/json',
    ...headers
  }

  if (!isFormData) {
    requestHeaders['Content-Type'] = 'application/json'
  }

  if (auth.token && !path.startsWith('/auth/')) {
    requestHeaders.Authorization = `Bearer ${auth.token}`
  }

  const userId = auth.user?.id || auth.user?.userId || auth.userId
  if (userId) {
    requestHeaders['X-User-Id'] = userId
  }

  let response
  let payload
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      method,
      headers: requestHeaders,
      body: body ? (isFormData ? body : JSON.stringify(body)) : undefined,
      signal: controller.signal
    })
    payload = await parseResponse(response)
  } catch (error) {
    if (error.name === 'AbortError') {
      throw new ApiError('请求超时，请确认后端服务已启动', 0, 'NETWORK_TIMEOUT')
    }
    throw new ApiError(error.message || '网络请求失败', 0, 'NETWORK_ERROR')
  } finally {
    window.clearTimeout(timeout)
  }

  if (!response.ok) {
    throw new ApiError(
      payload?.message || response.statusText || '请求失败',
      response.status,
      payload?.code,
      payload?.data
    )
  }

  if (payload && typeof payload === 'object' && 'code' in payload) {
    if (!['SUCCESS', 200, '200'].includes(payload.code)) {
      throw new ApiError(payload.message || '业务校验失败', response.status, payload.code, payload.data)
    }
    return payload.data
  }

  return payload
}

async function authWrite(path, body) {
  const token = await request('/auth/csrf')
  return request(path, { method: 'POST', body, headers: { 'X-XSRF-TOKEN': token } })
}

function buildQuery(params = {}) {
  const query = new URLSearchParams()

  Object.entries(params).forEach(([key, value]) => {
    if (value === undefined || value === null || value === '') return
    query.set(key, String(value))
  })

  const queryString = query.toString()
  return queryString ? `?${queryString}` : ''
}

export default {
  register: (body) => request('/auth/register', { method: 'POST', body }),
  sendRegistrationCode: (body) => request('/auth/register/send-code', { method: 'POST', body }),
  login: (body) => authWrite('/auth/login', body),
  logout: () => authWrite('/auth/logout'),
  getCurrentUser: () => request('/users/me'),
  getMyProfile: () => request('/users/me/profile'),
  updateMyProfile: (body) => request('/users/me/profile', { method: 'PUT', body }),
  getUserProfile: (userId) => request(`/users/${userId}/profile`),
  getUserReviews: (userId) => request(`/users/${userId}/reviews`),
  changePassword: (body) => request('/account/password', { method: 'PUT', body }),
  sendAccountEmailCode: (body) => request('/account/email', { method: 'PUT', body }),
  confirmAccountEmail: (body) => request('/account/email/confirm', { method: 'PUT', body }),
  updatePhone: (body) => request('/account/phone', { method: 'PUT', body }),
  submitVerification: (data, files = []) => request('/verifications', { method: 'POST', body: businessImageBody(data, files), timeoutMs: 60000 }),
  resendEmailVerificationCode: () =>
    request('/verifications/email/code', { method: 'POST' }),
  confirmEmailVerification: (body) =>
    request('/verifications/email/confirm', { method: 'POST', body }),
  cancelCurrentVerification: () => request('/verifications/current', { method: 'DELETE' }),
  getVerification: () => request('/verifications'),
  getContent: (params) => request(`/content${buildQuery(params)}`),
  getHomeRecommendations: () => request('/home/recommendations'),
  createPost: (data, files = []) => request('/posts', { method: 'POST', body: businessImageBody(data, files), timeoutMs: 60000 }),
  getPosts: (params) => request(`/posts${buildQuery(params)}`),
  getPostDetail: (postId) => request(`/posts/${postId}`),
  updatePost: (postId, body) => request(`/posts/${postId}`, { method: 'PUT', body }),
  deletePost: (postId) => request(`/posts/${postId}`, { method: 'DELETE' }),
  getMyRepliedPosts: (params) => request(`/posts/replied${buildQuery(params)}`),
  createPostReply: (postId, body) =>
    request(`/posts/${postId}/replies`, { method: 'POST', body }),
  createPostInteraction: (postId, body) =>
    request(`/posts/${postId}/interactions`, { method: 'POST', body }),
  cancelPostInteraction: (postId, type) =>
    request(`/posts/${postId}/interactions${buildQuery({ type })}`, { method: 'DELETE' }),
  acceptPostReply: (postId, replyId) =>
    request(`/posts/${postId}/replies/${replyId}/accept`, { method: 'POST' }),
  getMarkedPosts: () => request('/posts/marked'),
  createTask: (body) => request('/tasks', { method: 'POST', body }),
  saveTaskDraft: (body) => request('/tasks/drafts', { method: 'POST', body }),
  updateTask: (taskId, body) => request(`/tasks/${taskId}`, { method: 'PUT', body }),
  cancelTask: (taskId, reason) =>
    request(`/tasks/${taskId}${buildQuery({ reason })}`, { method: 'DELETE' }),
  withdrawFromTask: (taskId, body) =>
    request(`/tasks/${taskId}/provider-withdrawal`, { method: 'POST', body }),
  deleteTaskDraft: (taskId) => request(`/tasks/${taskId}/draft`, { method: 'DELETE' }),
  updateTaskDraft: (taskId, body) => request(`/tasks/${taskId}/draft`, { method: 'PUT', body }),
  resendTask: (taskId, body) => request(`/tasks/${taskId}/resend`, { method: 'POST', body }),
  transitionTaskStatus: (taskId, body) =>
    request(`/tasks/${taskId}/status-transitions`, { method: 'POST', body }),
  submitTaskCompletion: (taskId, data, files = []) =>
    request(`/tasks/${taskId}/completion`, { method: 'POST', body: businessImageBody(data, files), timeoutMs: 60000 }),
  confirmTaskCompletion: (taskId) =>
    request(`/tasks/${taskId}/completion/confirm`, { method: 'POST' }),
  rejectTaskCompletion: (taskId, body) =>
    request(`/tasks/${taskId}/completion/reject`, { method: 'POST', body }),
  disputeTaskCompletion: (taskId, body) =>
    request(`/tasks/${taskId}/completion/dispute`, { method: 'POST', body }),
  getTaskReviews: (taskId) => request(`/tasks/${taskId}/reviews`),
  createTaskReview: (taskId, body) =>
    request(`/tasks/${taskId}/reviews`, { method: 'POST', body }),
  createReport: (body) => request('/reports', { method: 'POST', body }),
  getReports: (params) => request(`/reports${buildQuery(params)}`),
  getAdminReports: (params) => request(`/admin/reports${buildQuery(params)}`),
  getPendingVerifications: (params) =>
    request(`/admin/verifications/pending${buildQuery(params)}`),
  approveVerification: (id) =>
    request(`/admin/verifications/${id}/approve`, { method: 'POST' }),
  rejectVerification: (id, body) =>
    request(`/admin/verifications/${id}/reject`, { method: 'POST', body }),
  resolveReport: (reportId, body) =>
    request(`/admin/reports/${reportId}/resolve`, { method: 'POST', body }),
  getAdminAppeals: (params) => request(`/admin/appeals${buildQuery(params)}`),
  dismissAppeal: (taskId) => request(`/admin/appeals/${taskId}/dismiss`, { method: 'POST' }),
  punishAppeal: (taskId) => request(`/admin/appeals/${taskId}/punish`, { method: 'POST' }),
  getPendingModerationTasks: () => request('/admin/moderation/tasks/pending'),
  approveModerationTask: (taskId, body = {}) =>
    request(`/admin/moderation/tasks/${taskId}/approve`, { method: 'POST', body }),
  rejectModerationTask: (taskId, body = {}) =>
    request(`/admin/moderation/tasks/${taskId}/reject`, { method: 'POST', body }),
  getTasks: (params) => request(`/tasks${buildQuery(params)}`),
  getTaskDetail: (taskId, fulfillmentId) => request(`/tasks/${taskId}${buildQuery({ fulfillmentId })}`),
  getAdminDashboardSummary: () => request('/admin/dashboard/summary'),
  getAdminDashboardTrends: (params) => request(`/admin/dashboard/trends${buildQuery(params)}`),
  getAdminTaskStatusStats: () => request('/admin/dashboard/task-status'),
  getAdminReportStatusStats: () => request('/admin/dashboard/report-status'),
  getAdminReportTargetTypeStats: () => request('/admin/dashboard/report-target-type'),
  getAdminDashboardTodos: () => request('/admin/dashboard/todos'),
  createTaskApplication: (taskId, body) =>
    request(`/tasks/${taskId}/applications`, { method: 'POST', body }),
  getTaskApplications: (taskId) => request(`/tasks/${taskId}/applications`),
  acceptTaskApplication: (taskId, applicationId) =>
    request(`/tasks/${taskId}/applications/${applicationId}/accept`, { method: 'POST' }),
  getMyTaskApplications: () => request('/task-applications/mine'),
  withdrawTaskApplication: (applicationId) =>
    request(`/task-applications/${applicationId}`, { method: 'DELETE' }),
  getNotifications: (params) => request('/notifications' + buildQuery(params)),
  getNotificationUnreadCount: () => request('/notifications/unread-count'),
  markNotificationRead: (id) => request('/notifications/' + id + '/read', { method: 'POST' }),
  markAllNotificationsRead: () => request('/notifications/read-all', { method: 'POST' }),
  getConversations: (params) => request(`/conversations${buildQuery(params)}`),
  getConversationUnreadCount: () => request('/conversations/unread-count'),
  createConversation: (body) => request('/conversations', { method: 'POST', body }),
  markConversationRead: (conversationId) => request(`/conversations/${conversationId}/read`, { method: 'POST' }),
  markAllConversationsRead: () => request('/conversations/read-all', { method: 'POST' }),
  getConversationMessages: (conversationId, params) =>
    request(`/conversations/${conversationId}/messages${buildQuery(params)}`),
  sendConversationMessage: (conversationId, data, files = []) =>
    request(`/conversations/${conversationId}/messages`, { method: 'POST', body: businessImageBody(data, files), timeoutMs: 60000 }),
  uploadAvatar: (file) => {
    const formData = new FormData()
    formData.append('file', file)
    return request('/users/me/avatar', { method: 'POST', body: formData, timeoutMs: 60000 })
  },
  blockUser: (userId) => request(`/blocks/${userId}`, { method: 'POST' }),
  unblockUser: (userId) => request(`/blocks/${userId}`, { method: 'DELETE' }),
  getBlockedUsers: () => request('/blocks'),
  checkBlock: (userId) => request(`/blocks/check/${userId}`)
}

export { API_BASE_URL, AUTH_STORAGE_KEY }
