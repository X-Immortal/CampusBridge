import { openNotification } from '../messages/OpenNotification'
import { CanvasModel } from '../agent/CanvasModel'
import { Answer, compose, Content, MessageInput, Picture, QuestionCard, Reference, Submission } from '../agent/messages'
import { changesBusiness, ResultView, toolResult } from '../agent/results'
import { readUploads } from './Attachments'
import { common } from '@kit.AbilityKit'
import { util } from '@kit.ArkTS'
import { ISurfaceManagerListener, Surface, SurfaceManager } from '@agenui/agenui'
import { Approval, ThreadDetail, ThreadSource } from '../agent/assistantApi'
import { attachment, Attachment, blocks, DisplayBlock, sources, referenceId } from '../agent/context'
import { Proposal } from '../agent/approval'
import { ReviewSession } from '../agent/ReviewSession'
import { Conversation } from '../agent/conversation'
import { formAnswer, latestHistory, olderHistory, withToolCalls } from '../agent/history'
import { Network } from '../agent/Network'
import { CanvasEvent, Projection, readAction } from '../agent/projection'
import { fieldUpdate, FieldValue, nativeTarget } from '../agent/cards'
import { sample } from '../agent/sample'
import { Campus, Page } from '../business/Campus'
import { apiOrigin } from '../business/Platform'
import { ServiceError } from '../business/session'
import { attachCards, detachCards } from './BusinessCards'

@ObservedV2
export class Line {
  @Trace content: string = ''
  @Trace blocks: DisplayBlock[] = []
  @Trace references: Attachment[] = []
  @Trace question?: QuestionCard
  @Trace status: string = ''
  @Trace reply: string = ''
  @Trace questionId: string = ''
  @Trace result?: ResultView
  @Trace height: number = 0
  @Trace ready: boolean = false
  pending: string[] = []
  attached: boolean = false
  attach?: () => void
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
    if (error.code === 'AUTHENTICATION_REQUIRED') return '登录状态已变化，请核对已保存的结果'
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
  @Trace canvasModel?: CanvasModel
  private directory: string = ''
  @Trace reviews: ReviewSession[] = []
  @Trace references: Attachment[] = []
  @Trace images: string[] = []
  @Trace sending: boolean = false
  @Trace live: boolean = false
  private accepted?: () => void
  private poll: number = -1
  private network: Network
  private labels: Map<string, string> = new Map()

  constructor(network: Network = new Network(apiOrigin)) {
    this.network = network
  }

  @Computed
  get running(): boolean {
    return this.busy ? this.live : this.snapshot?.executionState === 'running'
  }

  @Computed
  get waiting(): boolean {
    return !this.busy && this.snapshot?.executionState === 'waiting'
  }

  @Computed
  get canControl(): boolean {
    return this.waiting || (this.running && (this.live || this.snapshot?.isInitiator === true))
  }

  @Computed
  get writable(): boolean {
    return !this.loading && !this.needsSync && !this.stopping && !this.sending &&
      (this.running ? this.canControl : !this.busy && !this.waiting)
  }

  private presented: boolean = false

  get visible(): boolean {
    return this.presented
  }

  set visible(value: boolean) {
    this.presented = value
    if (!value) this.reviews.forEach((review: ReviewSession) => review.pause())
    this.schedule()
  }
  incoming?: (id: string) => void
  finished?: (model: ChatModel) => void
  app?: Campus
  private user: number = 0
  private byId: Map<string, Line> = new Map()
  private restoring?: Line[]
  private manager?: SurfaceManager
  private conversation?: Conversation
  private closed: boolean = false

  open(context: common.UIAbilityContext, app?: Campus, source?: ThreadSource, id: string = ''): void {
    this.directory = context.filesDir
    this.app = app
    this.user = app?.userId ?? 0
    this.source = source
    this.references = sources(source)
    this.threadId = id
    const manager = new SurfaceManager(context)
    this.manager = manager
    attachCards(manager.getInstanceId(), app,
      (id: string, path: string, value: FieldValue) => {
        if (this.valid() && this.byId.has(id)) this.render([fieldUpdate(id, path, value)])
      })
    const listener: ISurfaceManagerListener = {
      onCreateSurface: (surface: Surface) => {
        surface.animationEnabled = false
        const line = this.byId.get(surface.surfaceId)
        if (line) line.ready = true
      },
      onContentSizeChanged: (id: string, _width: number, height: number) => {
        const line = this.byId.get(id)
        if (line?.role === 'surface' && height > 0) line.height = height
      },
      onReceiveActionEvent: (event: string) => this.action(event),
      onError: (_surface: Surface | null, _code: number, _message: string) => this.error('卡片暂时无法显示')
    }
    manager.addListener(listener)
    if (app) {
      if (id) {
        this.connect(app)
        this.refresh()
      }
    } else {
      this.conversation = sample(this.network,
        (value: string) => util.TextEncoder.create().encodeInto(value).buffer as ArrayBuffer, this)
      this.send('附近有什么互助任务？')
    }
  }

  private connect(app: Campus): void {
    this.conversation = new Conversation(this.threadId, this.network, app.api, this)
    this.canvasModel = new CanvasModel(app.api.assistant, this.directory, this.user, this.threadId, () => this.refresh())
  }

  canvas(event: CanvasEvent): void {
    this.canvasModel?.receive(event).catch(() => this.error('编辑区更新中断，请重新查询'))
  }

  private valid(): boolean {
    return !this.closed && (!this.app || (!!this.user && this.user === this.app.userId))
  }

  private line(id: string, role: string, instance: number = 0): Line {
    let item = this.byId.get(id)
    if (!item) {
      item = new Line(id, role, instance)
      this.byId.set(id, item)
      if (!this.restoring) {
        this.lines.push(item)
        if (!this.visible && this.threadId && role !== 'user') this.incoming?.(this.threadId)
      }
    }
    if (this.restoring) this.restoring.push(item)
    else this.change++
    return item
  }

  started(): void {
    if (!this.valid()) return
    this.live = true
    this.accepted?.()
    this.accepted = undefined
  }

  message(id: string, content: Content, references: Reference[], questionId?: string): void {
    if (!this.valid()) return
    const item = this.line(id, 'user')
    item.blocks = blocks(content)
    item.references = references.map((ref: Reference) => {
      const value = attachment(ref)
      value.label = this.labels.get(JSON.stringify(ref)) ?? value.label
      return value
    })
    item.questionId = questionId ?? ''
  }

  question(card: QuestionCard, status: string, reply?: string): void {
    if (!this.valid()) return
    const line = this.line('question:' + card.questionId, 'question')
    line.question = card
    line.status = status
    line.reply = reply ?? ''
    this.progress = ''
  }

  decision(id: string, approval: Approval, approved: boolean): void {
    if (!this.valid()) return
    this.line(id, 'record').content = approval.actionTitle + (approved ? ' · 已同意' : ' · 已拒绝')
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
    if (created) {
      // 先由引擎创建 Surface，等 ArkUI 的宿主收到初始宽度后再构造业务组件。
      line.attach = () => {
        if (this.byId.get(id) !== line || line.attached) return
        line.attached = true
        this.render(line.pending)
        line.pending = []
        line.attach = undefined
      }
      this.render([operations[0]])
    }
    if (!line.attached) line.pending.push(...changes)
    else this.render(changes)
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

  result(name: string, content: string, callId: string, failed: boolean, args?: object): void {
    if (!this.valid() || !this.app) return
    const line = this.line('result:' + callId, 'record')
    line.result = toolResult(this.app.api, name, content, failed, args)
    line.content = line.result.text
    if (this.canvasModel && (name === 'create_task_draft' || name === 'update_task_draft')) {
      this.canvasModel.draftReceipt = line.result
    }
    if (this.restoring || line.result.failed) return
    if (name === 'reply_to_post' || name === 'publish_community_post') this.app.feedVersion++
    else if (changesBusiness(name)) {
      this.app.taskChanged()
      this.app.pointsVersion++
    }
  }

  view(ref: Reference): void {
    const app = this.app
    if (!app) return
    const id = referenceId(ref)
    if (ref.type === 'draft') app.open(Page.TaskEdit, { id, text: 'draft' })
    else if (ref.type === 'user') app.open(Page.Profile, { id })
    else if (ref.type === 'post') app.open(Page.Post, { id })
    else if (ref.type === 'reply') app.open(Page.Post, { id: ref.postId, replyId: id })
    else if (ref.type === 'notification') this.notification(id)
    else app.open(Page.Task, { id: ref.taskId, proofId: ref.type === 'proof' ? id : undefined,
      applicationId: ref.type === 'application' ? id : undefined,
      negotiationId: ref.type === 'negotiation' ? id : undefined })
  }

  private async notification(id: number): Promise<void> {
    try {
      const app = this.app
      if (!app) return
      const item = (await app.api.notifications.getNotification(id)).data.data
      if (!this.valid() || !this.visible || !item) return
      if (item.targetUnavailable || !item.relatedId) this.notice = item.title + ' · ' + item.content
      else await openNotification(app, item, false, () => this.valid() && this.visible)
    } catch (error) {
      this.notice = '通知已不可见'
    }
  }

  private restore(detail: ThreadDetail): void {
    if (detail.executionState !== 'idle') this.stopped = false
    this.snapshot = detail
    this.canvasModel?.restore(detail.canvases, detail.executionState === 'idle')
    const restored: Line[] = []
    this.restoring = restored
    try {
      this.conversation?.restore(detail)
    } finally {
      this.restoring = undefined
    }
    this.lines = restored
    this.byId.clear()
    restored.forEach((line: Line) => this.byId.set(line.id, line))
    this.needsSync = false
    this.change++
  }

  private schedule(): void {
    clearTimeout(this.poll)
    if (this.valid() && this.visible && !this.busy && !this.needsSync && this.running) {
      this.poll = setTimeout(() => this.refresh(), 3000)
    }
  }

  private async sync(): Promise<void> {
    const app = this.app
    if (!this.threadId || !app || !this.valid()) return
    const detail = await app.api.assistant.thread(this.threadId, this.network.windowId)
    if (!this.valid()) return
    await this.restoreHistory(latestHistory(this.snapshot, detail))
    if (!this.valid()) return
    this.reviews = detail.pendingInterrupts.filter(item => !!item.approval).map(item =>
      this.reviews.find((review: ReviewSession) => review.interruptId === item.interruptId) ??
        new ReviewSession(app, this.network.windowId, item.interruptId, this.source, () => this.threadId,
          () => this.refresh(), (value: Proposal, approve: boolean) => this.decide(value, approve)))
    await Promise.all(this.reviews.map((review: ReviewSession) => review.restore(detail, this.visible)))
  }

  private async restoreHistory(detail: ThreadDetail): Promise<void> {
    const app = this.app
    if (!app) return
    let complete = detail
    try {
      complete = await withToolCalls(detail, (before: string) => {
        if (!this.valid()) throw new Error('会话已关闭')
        return app.api.assistant.thread(this.threadId, this.network.windowId, before)
      })
    } catch (error) {
      if (!this.valid()) return
      this.notice = '部分回执缺少操作详情，可加载更早的消息'
    }
    if (this.valid()) this.restore(complete)
  }

  recheck(): void {
    if (this.visible && !this.needsSync && (this.waiting || this.running)) this.refresh()
  }

  async refresh(): Promise<void> {
    if (this.loading || this.busy || !this.threadId || !this.valid()) return
    this.reviews.forEach((review: ReviewSession) => review.pause())
    this.loading = true
    this.notice = ''
    try {
      await this.sync()
    } catch (error) {
      this.needsSync = true
      this.notice = assistantIssue(error as Error)
    } finally {
      this.loading = false
      this.schedule()
    }
  }

  async older(): Promise<void> {
    const snapshot = this.snapshot
    if (!snapshot?.nextBefore || !this.app || this.busy || this.loading || !this.valid()) return
    this.loading = true
    try {
      const more = await this.app.api.assistant.thread(this.threadId, this.network.windowId, snapshot.nextBefore)
      if (this.valid() && snapshot === this.snapshot) await this.restoreHistory(olderHistory(snapshot, more))
    } catch (error) {
      this.notice = assistantIssue(error as Error)
    } finally {
      this.loading = false
      this.schedule()
    }
  }

  async send(text: string): Promise<void> {
    if (!this.writable || (!text.trim() && !this.images.length)) return
    const running = this.running
    this.sending = true
    try {
      const pictures: Picture[] = []
      if (this.images.length) {
        const encoder = new util.Base64Helper()
        for (const file of await readUploads(this.images)) {
          pictures.push({ type: 'image', source: { type: 'data', mimeType: file.type,
            value: await encoder.encodeToString(new Uint8Array(file.bytes)) } })
        }
      }
      if (!this.valid()) return
      if (this.running !== running || this.waiting || this.stopping || this.needsSync) {
        this.sending = false
        this.notice = '会话状态已变化，请核对后再发送'
        return
      }
      const input: MessageInput = { text, pictures, references: this.references.map(item => item.reference) }
      this.dispatch(input, () => {
        this.references.forEach(item => this.labels.set(JSON.stringify(item.reference), item.label))
        this.draft = ''
        this.images = []
        this.references = []
        this.sending = false
      })
    } catch (error) {
      this.sending = false
      this.error((error as Error).message)
    }
  }

  private dispatch(input: Submission, accepted?: () => void): void {
    if (this.running) this.steer(input, accepted)
    else this.perform(async (chat: Conversation) => {
      const context = await this.canvasModel?.context(true)
      if (this.valid()) await chat.submit(input, context)
    }, accepted)
  }

  private async steer(input: Submission, accepted?: () => void): Promise<void> {
    if (!this.app || !this.canControl || this.stopping || !this.valid()) {
      this.sending = false
      return
    }
    this.sending = true
    try {
      const context = await this.canvasModel?.context(false)
      if (!this.valid() || !this.running || !this.canControl || this.stopping) return
      const body = compose(input, () => this.network.id(), context)
      const result = await this.app.api.assistant.steer(this.threadId, this.network.windowId, body)
      if (!this.valid()) return
      accepted?.()
      if (this.live) this.conversation?.steered(result.messageId, body)
    } catch (error) {
      this.notice = assistantIssue(error as Error)
      if (error instanceof ServiceError && error.status === 409 && this.live) await this.checkControl()
    } finally {
      this.sending = false
      if (!this.busy) this.refresh()
    }
  }

  private async checkControl(): Promise<void> {
    const chat = this.conversation
    if (!chat || !this.app) return
    try {
      const latest = await this.app.api.assistant.thread(this.threadId, this.network.windowId, undefined, 1)
      if (!this.valid() || !this.live || chat !== this.conversation) return
      // 仍有执行权时保留正在生成的内容。失去执行权后由原流的结束流程重新读取会话。
      if (latest.executionState !== 'running' || !latest.isInitiator) await chat.detach()
    } catch (error) {
      this.notice = assistantIssue(error as Error)
    }
  }

  resume(): void {
    if (this.writable && !this.running) this.dispatch({ continue: true })
  }

  answer(card: QuestionCard, answer: Answer): void {
    if (!this.valid() || this.sending || this.stopping || this.needsSync || this.loading) return
    if (card.mode === 'sync' && this.waiting) {
      this.perform((chat: Conversation) => chat.answer(card, answer))
    } else if (card.mode === 'async' && this.writable) {
      this.dispatch({ userAction: { name: 'answer', questionId: card.questionId, answer } }, () => {
        this.question(card, 'answered', formAnswer(answer))
      })
    }
  }

  action(event: string): void {
    try {
      const action = readAction(event)
      const app = this.app
      if (action.name === 'navigateNative') {
        const target = nativeTarget(action)
        if (!app || !target) return this.error('暂时无法打开这条记录')
        if (target.page === 'verification') app.open(Page.Verification)
        else if (target.page === 'taskDrafts') app.open(Page.Drafts)
        else if (target.page === 'privateChat') app.open(Page.Conversation, { id: target.userId })
        else app.open(Page.Task, { id: target.taskId, proofId: target.proofId })
        return
      }
      if (this.writable) this.dispatch({ userAction: action })
    } catch (error) {
      this.error('暂时无法处理这张卡片')
    }
  }

  async cancel(): Promise<void> {
    if (!this.app) {
      await this.conversation?.dispose()
      return
    }
    if (!this.valid() || !this.canControl || this.stopping) return
    this.stopping = true
    try {
      const result = await this.app.api.assistant.stop(this.threadId, this.network.windowId)
      this.stopped = result.cancelled
      if (!result.cancelled && this.live) await this.checkControl()
    } catch (error) {
      this.error(assistantIssue(error as Error))
      if (error instanceof ServiceError && error.status === 409 && this.live) await this.checkControl()
    } finally {
      this.stopping = false
      if (!this.busy) await this.refresh()
    }
  }

  close(): void {
    this.closed = true
    this.canvasModel?.close()
    clearTimeout(this.poll)
    this.reviews.forEach((review: ReviewSession) => review.pause())
    this.incoming = undefined
    this.finished = undefined
    this.conversation?.dispose().catch(() => {})
    if (this.manager) detachCards(this.manager.getInstanceId())
    this.manager?.destroy()
    this.manager = undefined
  }

  private decide(value: Proposal, approve: boolean): void {
    if (!this.visible || !this.waiting || this.loading || this.needsSync || !this.valid()) return
    this.perform((chat: Conversation) => chat.decide(value.interruptId, value.approval.toolCallId, approve))
  }

  private async perform(run: (chat: Conversation) => Promise<void>, accepted?: () => void): Promise<void> {
    if (!this.valid() || this.busy || this.loading || this.needsSync || this.stopping) {
      this.sending = false
      return
    }
    this.busy = true
    this.accepted = accepted
    this.stopped = false
    this.notice = ''
    this.progress = ''
    try {
      if (!this.threadId && this.app) {
        const created = await this.app.api.assistant.create(this.references.length ? this.source : undefined)
        if (!this.valid()) return
        this.threadId = created.threadId
        this.connect(this.app)
      }
      if (this.conversation) await run(this.conversation)
    } catch (error) {
      if (error instanceof ServiceError && error.code === 'RUN_CANCELLED') this.stopped = true
      else if (this.canvasModel?.editors.some(item => item.dirty)) this.notice = '编辑区尚未保存，请先核对修改'
      else this.notice = assistantIssue(error as Error)
    } finally {
      this.live = false
      if (this.accepted) this.sending = false
      this.accepted = undefined
      this.progress = ''
      try {
        await this.sync()
      } catch (error) {
        this.needsSync = true
        this.notice = '会话进度待核对，请重新查询'
      }
      this.streaming = ''
      this.busy = false
      this.schedule()
      if (this.valid()) this.finished?.(this)
    }
  }
}
