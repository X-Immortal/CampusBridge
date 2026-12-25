import { common } from '@kit.AbilityKit'
import { util } from '@kit.ArkTS'
import { ISurfaceManagerListener, Surface, SurfaceManager } from '@agenui/agenui'
import { ThreadDetail, ThreadSource } from '../agent/assistantApi'
import { Conversation } from '../agent/conversation'
import { latestHistory, olderHistory } from '../agent/history'
import { Network } from '../agent/Network'
import { Projection } from '../agent/projection'
import { sample } from '../agent/sample'
import { Campus } from '../business/Campus'
import { apiOrigin } from '../business/Platform'
import { ServiceError } from '../business/session'
import { registerTaskCard } from './TaskCard'

@ObservedV2
export class Line {
  @Trace content: string = ''
  deferred?: string[]
  mount?: () => void
  id: string
  readonly key: string
  readonly role: string
  readonly instance: number

  constructor(id: string, role: string, instance: number = 0) {
    this.id = id
    this.key = id
    this.role = role
    this.instance = instance
  }
}

export function assistantIssue(error: Error): string {
  if (error instanceof ServiceError) {
    if (error.code === 'APPROVAL_STALE') return '操作已变化，请核对最新进展'
    if (error.code === 'WRITE_ALREADY_ATTEMPTED') return '结果待核对，请先查看业务记录'
    if (error.status === 404 && error.code === 'RESOURCE_NOT_FOUND') return error.message
    if (error.status && error.status !== 404 && error.status < 500) return error.message
  }
  return '校园助手暂时不可用，请稍后重试'
}

@ObservedV2
export class ChatModel implements Projection {
  @Trace lines: Line[] = []
  @Trace threadId: string = ''
  @Trace snapshot?: ThreadDetail
  @Trace draft: string = ''
  @Trace loading: boolean = false
  @Trace busy: boolean = false
  @Trace stopping: boolean = false
  @Trace stopped: boolean = false
  @Trace progress: string = ''
  @Trace notice: string = ''
  @Trace change: number = 0
  @Trace needsSync: boolean = false
  @Trace source?: ThreadSource
  @Trace streaming: string = ''
  visible: boolean = false
  finished?: (model: ChatModel) => void
  private app?: Campus
  private user: number = 0
  private readonly network: Network = new Network(apiOrigin)
  private byId: Map<string, Line> = new Map()
  private restoring?: Line[]
  private generated: Line[] = []
  private manager?: SurfaceManager
  private conversation?: Conversation
  private closed: boolean = false

  open(context: common.UIAbilityContext, app?: Campus, source?: ThreadSource, id: string = ''): void {
    this.app = app
    this.user = app?.userId ?? 0
    this.source = source
    this.threadId = id
    registerTaskCard()
    const manager = new SurfaceManager(context)
    this.manager = manager
    const listener: ISurfaceManagerListener = {
      onReceiveActionEvent: (event: string) => this.action(event),
      onError: (_surface: Surface | null, _code: number, _message: string) => this.error('卡片暂时无法显示')
    }
    manager.addListener(listener)
    if (app) {
      if (id) {
        this.conversation = new Conversation(id, this.network, app.api, this)
        this.refresh()
      }
    } else {
      this.conversation = sample(this.network,
        (value: string) => util.TextEncoder.create().encodeInto(value).buffer as ArrayBuffer, this)
      this.send('附近有什么互助任务？')
    }
  }

  private valid(): boolean {
    return !this.closed && (!this.app || (!!this.user && this.user === this.app.userId))
  }

  private line(id: string, role: string, instance: number = 0): Line {
    let item = this.byId.get(id)
    if (!item && this.restoring && role !== 'surface') {
      const index = this.generated.findIndex((line: Line) => line.role === role)
      if (index >= 0) {
        item = this.generated.splice(index, 1)[0]
        item.id = id
      }
    }
    if (!item) {
      item = new Line(id, role, instance)
      if (!this.restoring && role !== 'surface') this.generated.push(item)
      this.byId.set(id, item)
      if (!this.restoring) this.lines.push(item)
    }
    if (this.restoring) this.restoring.push(item)
    else this.change++
    return item
  }

  text(id: string, role: string, content: string): void {
    if (!this.valid()) return
    this.line(id, role).content = content
    if (!this.restoring && role === 'assistant') this.streaming = id
  }

  surface(id: string, operations: string[], created: boolean): void {
    const manager = this.manager
    if (!manager || !this.valid()) return
    const line = this.line(id, 'surface', manager.getInstanceId())
    const changes = created ? operations.slice(1) : operations
    const saved = changes.join('\n')
    if (this.restoring && saved && saved === line.content) return
    line.content = saved
    // 从历史恢复时先创建 Surface，等容器绑定后再交给 AGenUI 测量内容。
    if (this.restoring && created) {
      this.render([operations[0]])
      line.deferred = changes
      line.mount = () => {
        if (line.deferred && this.byId.get(id) === line) this.render(line.deferred)
        line.deferred = undefined
        line.mount = undefined
      }
    } else if (line.deferred) {
      line.deferred.push(...changes)
    } else {
      this.render(operations)
    }
    this.progress = ''
  }

  private render(operations: string[]): void {
    const manager = this.manager
    if (!manager) return
    manager.beginTextStream()
    try {
      operations.forEach((op: string) => manager.receiveTextChunk(op))
    } finally {
      manager.endTextStream()
    }
  }

  remove(id: string, operation: string): void {
    this.manager?.receiveTextChunk(operation)
    const index = this.lines.findIndex((line: Line) => line.id === id)
    if (index >= 0) this.lines.splice(index, 1)
    this.byId.delete(id)
  }

  error(message: string): void {
    this.notice = message
  }

  activity(label: string): void {
    this.progress = label
  }

  private restore(detail: ThreadDetail): void {
    this.snapshot = detail
    const restored: Line[] = []
    this.restoring = restored
    try {
      this.conversation?.restore(detail)
    } finally {
      this.restoring = undefined
    }
    this.generated = []
    this.lines = restored
    this.byId.clear()
    restored.forEach((line: Line) => this.byId.set(line.id, line))
    this.needsSync = false
    this.change++
  }

  private async sync(): Promise<void> {
    if (!this.threadId || !this.app || !this.valid()) return
    const detail = await this.app.api.assistant.thread(this.threadId)
    if (this.valid()) this.restore(latestHistory(this.snapshot, detail))
  }

  async refresh(): Promise<void> {
    if (this.loading || this.busy || !this.threadId || !this.valid()) return
    this.loading = true
    this.notice = ''
    try {
      await this.sync()
    } catch (error) {
      this.needsSync = true
      this.notice = assistantIssue(error as Error)
    } finally {
      this.loading = false
    }
  }

  async older(): Promise<void> {
    const snapshot = this.snapshot
    if (!snapshot?.nextBefore || !this.app || this.busy || this.loading || !this.valid()) return
    this.loading = true
    try {
      const more = await this.app.api.assistant.thread(this.threadId, snapshot.nextBefore)
      if (this.valid() && snapshot === this.snapshot) this.restore(olderHistory(snapshot, more))
    } catch (error) {
      this.notice = assistantIssue(error as Error)
    } finally {
      this.loading = false
    }
  }

  send(text: string): void {
    if (!text.trim()) return
    this.perform((chat: Conversation) => {
      if (this.snapshot?.pendingInterrupt?.reason === 'ask_user') this.text(this.network.id(), 'user', text)
      return chat.send(text)
    }, text)
  }

  private action(event: string): void {
    this.perform((chat: Conversation) => chat.action(event))
  }

  dismiss(): void {
    const pending = this.snapshot?.pendingInterrupt
    if (pending?.reason === 'ask_user') this.perform((chat: Conversation) => chat.dismissQuestion(pending.interruptId))
  }

  cancel(): void {
    if (!this.busy || this.stopping) return
    this.stopping = true
    this.conversation?.cancel().catch((error: Error) => {
      if (!(error instanceof ServiceError && error.status === 404)) this.error('已停止显示，请重新核对本轮进展')
    })
  }

  close(): void {
    this.closed = true
    this.finished = undefined
    this.conversation?.dispose().catch(() => {})
    this.manager?.destroy()
    this.manager = undefined
  }

  private async perform(run: (chat: Conversation) => Promise<void>, text: string = ''): Promise<void> {
    if (!this.valid() || this.busy || this.loading || this.needsSync) return
    this.busy = true
    this.stopped = false
    this.notice = ''
    this.progress = ''
    if (text) this.draft = ''
    try {
      if (!this.threadId && this.app) {
        const created = await this.app.api.assistant.create(this.source)
        if (!this.valid()) return
        this.threadId = created.threadId
        this.conversation = new Conversation(this.threadId, this.network, this.app.api, this)
      }
      if (this.stopping || !this.conversation) {
        if (text && !this.draft) this.draft = text
        return
      }
      await run(this.conversation)
    } catch (error) {
      if (text && !this.draft && !this.stopping) this.draft = text
      if (!this.stopping) this.notice = assistantIssue(error as Error)
    } finally {
      this.progress = ''
      try {
        await this.sync()
      } catch (error) {
        this.needsSync = true
        this.notice = '会话进度待核对，请重新查询'
      }
      this.streaming = ''
      this.stopped = this.stopping
      this.stopping = false
      this.busy = false
      if (this.valid()) this.finished?.(this)
    }
  }
}
