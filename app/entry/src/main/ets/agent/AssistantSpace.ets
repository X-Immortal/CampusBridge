import { Attachment } from './context'
import { LocalCanvases } from './CanvasDrafts'
import { Network } from './Network'
import { apiOrigin } from '../business/Platform'
import { common } from '@kit.AbilityKit'
import { Campus } from '../business/Campus'
import { ChatModel } from '../ui/ChatModel'
import { Result, Rows } from '../ui/Rows'
import { ThreadSource, ThreadSummary } from './assistantApi'

interface Draft {
  text: string
  images: string[]
  references: Attachment[]
}

function historyRows(): Rows<ThreadSummary> {
  return new Rows<ThreadSummary>(20, (item: ThreadSummary) => item.threadId)
}

@ObservedV2
export class AssistantSpace {
  @Trace current?: ChatModel
  @Trace history: Rows<ThreadSummary> = historyRows()
  @Trace historyVersion: number = 0
  @Trace starting: boolean = false
  @Trace keyboard: boolean = false
  @Trace unread: Set<string> = new Set()
  private readonly network: Network = new Network(apiOrigin)
  private app?: Campus
  private context?: common.UIAbilityContext
  private owner: number = 0
  private generation: number = 0
  private running: Set<ChatModel> = new Set()
  private scoped: Set<ChatModel> = new Set()
  private drafts: Map<string, Draft> = new Map()

  initialize(app: Campus, context: common.UIAbilityContext): void {
    this.app = app
    this.context = context
    this.accountChanged()
  }

  accountChanged(): void {
    const user = this.app?.userId ?? 0
    if (this.owner && this.owner !== user) this.clear()
    this.owner = user
  }

  clear(): void {
    if (this.owner && this.context && this.owner !== this.app?.userId) LocalCanvases.clear(this.context.filesDir, this.owner)
    this.owner = 0
    this.generation++
    this.starting = false
    this.keyboard = false
    this.current?.close()
    this.current = undefined
    this.history = historyRows()
    this.running.forEach((chat: ChatModel) => chat.close())
    this.running.clear()
    this.scoped.forEach((chat: ChatModel) => chat.close())
    this.scoped.clear()
    this.unread.clear()
    this.drafts.clear()
  }

  async loadHistory(reset: boolean): Promise<void> {
    const app = this.app
    if (!app?.userId) return
    await this.history.load(async (page: number, size: number): Promise<Result<ThreadSummary>> => {
      const data = await app.api.assistant.threads(page, size)
      return { items: data.items, total: (page - 1) * data.size + data.items.length + (data.hasMore ? 1 : 0) }
    }, reset, true)
  }

  async start(): Promise<void> {
    const app = this.app
    if (!app?.userId || this.starting) return
    const generation = ++this.generation
    this.starting = true
    await this.loadHistory(true)
    if (generation !== this.generation) return
    this.starting = false
    if (!this.history.error) {
      if (!this.current?.draft && !this.current?.images.length && !this.current?.references.length && !this.current?.busy) this.select(this.history.items[0]?.threadId ?? '')
      else if (this.current && !this.current.threadId) this.current.notice = ''
    } else {
      if (!this.current) this.select('')
      if (this.current) this.current.notice = '校园助手暂时不可用，请稍后重试'
    }
  }

  create(source?: ThreadSource, id: string = ''): ChatModel {
    const chat = new ChatModel(this.network)
    if (this.context && this.app?.userId) {
      this.accountChanged()
      chat.open(this.context, this.app, source, id)
      if (source) this.scoped.add(chat)
      else {
        const draft = this.drafts.get(id)
        if (draft) {
          chat.draft = draft.text
          chat.images = draft.images
          chat.references = draft.references
        }
        this.drafts.delete(id)
      }
      chat.incoming = (id: string) => { this.unread.add(id) }
      chat.finished = (model: ChatModel): void => {
        if (model.threadId) this.historyVersion++
        if (model.threadId && !model.visible) this.unread.add(model.threadId)
        if (this.running.delete(model)) this.release(model)
      }
    }
    return chat
  }

  release(chat: ChatModel): void {
    if (!this.app?.userId) return
    this.scoped.delete(chat)
    chat.visible = false
    if (chat.busy) {
      this.running.add(chat)
      return
    }
    if ((chat.draft || chat.images.length || chat.references.length) && (chat.threadId || !chat.source)) {
      this.drafts.set(chat.threadId, { text: chat.draft, images: chat.images, references: chat.references })
    }
    chat.close()
  }

  select(id: string): void {
    this.generation++
    this.starting = false
    if (this.current?.threadId === id && id) {
      this.unread.delete(id)
      this.current.refresh()
      return
    }
    if (this.current) this.release(this.current)
    const active = Array.from(this.running).find((chat: ChatModel) => !!id && chat.threadId === id)
    if (active) this.running.delete(active)
    this.current = active ?? this.create(undefined, id)
    this.unread.delete(id)
  }

  generating(id: string): boolean {
    if (this.current?.threadId === id && this.current.busy) return true
    return Array.from(this.running).some((chat: ChatModel) => chat.threadId === id)
  }

  deleted(id: string): void {
    if (this.context && this.owner) LocalCanvases.clear(this.context.filesDir, this.owner, id)
    this.unread.delete(id)
    this.drafts.delete(id)
    if (this.current?.threadId === id) {
      this.current.draft = ''
      this.current.images = []
      this.current.references = []
      this.select('')
    }
  }
}
