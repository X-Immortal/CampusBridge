import type { components } from './generated/agent'
import { request } from './http'

export type AgentSchema<K extends keyof components['schemas']> = components['schemas'][K]
export type TimelineItem = AgentSchema<'ThreadDetail'>['timeline'][number]
export type Canvas = AgentSchema<'Canvas'>
export type QuestionReply = Record<string, string | string[]>
export const agentPrefix = '/api/agent/v1'

// Each document owns its controls, including tabs opened by duplicating another tab.
function windowUuid() {
  if (crypto.randomUUID) return crypto.randomUUID()
  const bytes = crypto.getRandomValues(new Uint8Array(16))
  bytes[6] = (bytes[6] & 15) | 64
  bytes[8] = (bytes[8] & 63) | 128
  return Array.from(bytes, (byte, i) =>
    ([4, 6, 8, 10].includes(i) ? '-' : '') + byte.toString(16).padStart(2, '0')
  ).join('')
}
export const windowHeaders = { 'X-Window-Id': windowUuid() }
const config = { baseURL: agentPrefix, headers: windowHeaders }
export const threadPath = (id: string) => '/threads/' + encodeURIComponent(id)
const canvasPath = (id: string, surfaceId: string) => threadPath(id) + '/canvases/' + encodeURIComponent(surfaceId)

export function listThreads(page = 1) {
  return request<AgentSchema<'PageResult_ThreadView_'>>({ ...config, url: '/threads', params: { page } })
}

export function createThread(data: AgentSchema<'CreateThread'>) {
  return request<AgentSchema<'ThreadView'>>({ ...config, url: '/threads', method: 'POST', data })
}

export function threadDetail(id: string) {
  return request<AgentSchema<'ThreadDetail'>>({ ...config, url: threadPath(id), params: { limit: 100 } })
}

export function timelinePage(id: string, before: string) {
  return request<AgentSchema<'TimelinePage'>>({ ...config, url: threadPath(id), params: { before, limit: 100 } })
}

export function updateThread(id: string, data: AgentSchema<'UpdateThread'>) {
  return request<AgentSchema<'ThreadView'>>({ ...config, url: threadPath(id), method: 'PATCH', data })
}

export function archiveThread(id: string) {
  return request<void>({ ...config, url: threadPath(id), method: 'DELETE' })
}

export function steer(id: string, data: AgentSchema<'SteerInput'>) {
  return request<AgentSchema<'SteerResult'>>({ ...config, url: threadPath(id) + '/steer', method: 'POST', data })
}

export function stopRun(id: string) {
  return request<AgentSchema<'StopResult'>>({ ...config, url: threadPath(id) + '/stop', method: 'POST', timeout: 0 })
}

export function getCanvas(id: string, surfaceId: string) {
  return request<Canvas>({ ...config, url: canvasPath(id, surfaceId) })
}

export function saveCanvas(id: string, surfaceId: string, data: AgentSchema<'CanvasChange'>) {
  return request<Canvas | AgentSchema<'CanvasInfo'>>({ ...config, url: canvasPath(id, surfaceId), method: 'PATCH', data })
}

export function assistantSettings(data?: Partial<AgentSchema<'AssistantSettings'>>) {
  return request<AgentSchema<'AssistantSettings'>>({ ...config, url: '/settings', method: data ? 'PATCH' : 'GET', data })
}

export function clearMemories() {
  return request<void>({ ...config, url: '/memories', method: 'DELETE' })
}
