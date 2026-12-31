import type { Attachment } from './context'
import type { AxiosInstance } from '@ohos/axios'
import type { SteerInput } from './messages'
import type { Thread } from './projection'

export interface ThreadSource {
  title?: string
  draftId?: number
  draftVersion?: number
  taskId?: number
  termsVersion?: number
  proofId?: number
  attachments?: Attachment[]
}

export interface ThreadSummary {
  threadId: string
  title: string | null
  status: 'ACTIVE' | 'ARCHIVED'
  lastMessagePreview: string | null
  createdAt: string
  updatedAt: string
}

export interface Approval {
  toolCallId: string
  actionName: string
  actionTitle: string
  riskSummary: string
  summary: Record<string, unknown>
  allowedDecisions?: ('approve' | 'reject')[]
}

export interface Canvas {
  surfaceId: string
  revision: number
  open: boolean
  operations: unknown[]
}

export interface CanvasChange {
  revision: number
  data?: object
  open?: boolean
}

export interface ThreadDetail extends ThreadSummary, Thread {
  hasMore: boolean
  nextBefore: string | null
  executionState: 'idle' | 'running' | 'waiting'
  isInitiator: boolean
  canvases: Canvas[]
}

export interface ArchivePage<T> {
  items: T[]
  page: number
  size: number
  hasMore: boolean
}

export interface AssistantSettings {
  confirmImportantActions: boolean
  memoryEnabled: boolean
}

function threadPath(id: string): string {
  return '/threads/' + encodeURIComponent(id)
}

export class AssistantApi {
  constructor(private http: AxiosInstance) {}

  private async request<T>(method: string, path: string, data?: object, params?: object, windowId?: string): Promise<T> {
    const response = await this.http.request<{ code: string, data: T }>({
      method, url: '/api/agent/v1' + path, data, params,
      headers: windowId ? { 'X-Window-Id': windowId } : undefined
    })
    if (response.data?.code !== 'SUCCESS' || response.data.data === undefined) {
      throw new Error('校园助手暂时不可用')
    }
    return response.data.data
  }

  threads(page = 1, size = 20): Promise<ArchivePage<ThreadSummary>> {
    return this.request('GET', '/threads', undefined, { page, size })
  }

  create(source: ThreadSource = {}): Promise<ThreadSummary> {
    return this.request('POST', '/threads', { title: source.title?.trim().slice(0, 120) || undefined })
  }

  thread(id: string, windowId: string, before?: string, limit = 30): Promise<ThreadDetail> {
    return this.request('GET', threadPath(id), undefined, { before, limit }, windowId)
  }

  archive(id: string): Promise<void> {
    return this.request('DELETE', threadPath(id))
  }

  steer(id: string, windowId: string, input: SteerInput): Promise<{ messageId: string }> {
    return this.request('POST', threadPath(id) + '/steer', input, undefined, windowId)
  }

  stop(id: string, windowId: string): Promise<{ cancelled: boolean }> {
    return this.request('POST', threadPath(id) + '/stop', undefined, undefined, windowId)
  }

  canvas(id: string, surfaceId: string): Promise<Canvas> {
    return this.request('GET', threadPath(id) + '/canvases/' + encodeURIComponent(surfaceId))
  }

  saveCanvas(id: string, surfaceId: string, change: CanvasChange): Promise<Canvas> {
    return this.request('PATCH', threadPath(id) + '/canvases/' + encodeURIComponent(surfaceId), change)
  }

  settings(): Promise<AssistantSettings> {
    return this.request('GET', '/settings')
  }

  updateSettings(patch: Partial<AssistantSettings>): Promise<AssistantSettings> {
    return this.request('PATCH', '/settings', patch)
  }

  clearMemories(): Promise<void> {
    return this.request('DELETE', '/memories')
  }
}
