import type { AxiosInstance } from '@ohos/axios'
import type { CreateTaskRequestCampusEnum, CreateTaskRequestCategoryEnum, TaskDetailViewMyRoleEnum } from '../business/api'
import type { Thread } from './projection'

export interface ThreadSource {
  title?: string
  draftId?: number
  draftVersion?: number
  taskId?: number
  termsVersion?: number
  proofId?: number
}

export interface ThreadSummary {
  threadId: string
  title: string | null
  activeDraftId: number | null
  status: 'ACTIVE' | 'ARCHIVED'
  lastMessagePreview: string | null
  createdAt: string
  updatedAt: string
}

export interface TaskContext {
  taskId: number
  termsVersion: number | null
  proofId: number | null
  roleInTask: TaskDetailViewMyRoleEnum | null
}

export interface Approval {
  approvalId: string
  actionName: string
  riskSummary: string
  summary: Record<string, unknown>
}

export interface ThreadDetail extends ThreadSummary, Thread {
  hasMore: boolean
  nextBefore: string | null
  activeDraftVersion: number | null
  activeTaskContext: TaskContext | null
  pendingApproval: Approval | null
}

export interface ArchivePage<T> {
  items: T[]
  page: number
  size: number
  hasMore: boolean
}

export interface Memory {
  memoryId: string
  category: 'PREFERENCE' | 'EXPERIENCE' | 'CONSTRAINT'
  source: 'USER_DECLARED' | 'AGENT_INFERRED'
  content: string
  updatedAt: string
}

export interface Privacy {
  avoidPreciseDormInPublicText?: boolean | null
}

export interface Preferences {
  preferredCampuses?: CreateTaskRequestCampusEnum[] | null
  preferredTaskCategories?: CreateTaskRequestCategoryEnum[] | null
  typicalAvailableWindows?: string[] | null
  rewardPreference?: string | null
  communicationStyle?: string | null
  privacyPreferences?: Privacy | null
}

export interface PreferencesView extends Preferences {
  updatedAt?: string | null
}

export interface Memories extends ArchivePage<Memory> {
  profile: PreferencesView
}

function threadPath(id: string): string {
  return '/threads/' + encodeURIComponent(id)
}

export class AssistantApi {
  constructor(private http: AxiosInstance) {}

  private async request<T>(method: string, path: string, data?: object, params?: object): Promise<T> {
    const response = await this.http.request<{ code: string, data: T }>({
      method, url: '/api/agent/v1' + path, data, params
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
    // 只携带已保存的业务引用，原生编辑内容和凭证留在业务页。
    const { title, draftId, draftVersion, taskId, termsVersion, proofId } = source
    return this.request('POST', '/threads', {
      title: title?.trim().slice(0, 120) || undefined, draftId, draftVersion, taskId, termsVersion, proofId
    })
  }

  thread(id: string, before?: string, limit = 30): Promise<ThreadDetail> {
    return this.request('GET', threadPath(id), undefined, { before, limit })
  }

  archive(id: string): Promise<void> {
    return this.request('DELETE', threadPath(id))
  }

  cancel(threadId: string, runId: string): Promise<void> {
    return this.request('POST', threadPath(threadId) + '/runs/' + encodeURIComponent(runId) + '/cancel')
  }

  memories(page = 1): Promise<Memories> {
    return this.request('GET', '/memories', undefined, { page, size: 20 })
  }

  updateProfile(patch: Preferences): Promise<PreferencesView> {
    return this.request('PATCH', '/memories/profile', patch)
  }

  forget(memoryId: string): Promise<void> {
    return this.request('DELETE', '/memories/' + encodeURIComponent(memoryId))
  }
}
