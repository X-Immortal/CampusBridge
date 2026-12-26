import { common } from '@kit.AbilityKit'
import { Campus } from '../business/Campus'
import { assistantIssue, ChatModel } from '../ui/ChatModel'
import { ThreadSource } from './assistantApi'

@ObservedV2
export class AssistantSpace {
  @Trace current?: ChatModel
  @Trace starting: boolean = false
  @Trace keyboard: boolean = false
  @Trace notice: string = ''
  @Trace unread: Set<string> = new Set()
  private app?: Campus
  private context?: common.UIAbilityContext
  private generation: number = 0
  private running: Set<ChatModel> = new Set()
  private scoped: Set<ChatModel> = new Set()
  private drafts: Map<string, string> = new Map()

  initialize(app: Campus, context: common.UIAbilityContext): void {
    this.app = app
    this.context = context
  }

  clear(): void {
    this.generation++
    this.starting = false
    this.keyboard = false
    this.notice = ''
    this.current?.close()
    this.current = undefined
    this.running.forEach((chat: ChatModel) => chat.close())
    this.running.clear()
    this.scoped.forEach((chat: ChatModel) => chat.close())
    this.scoped.clear()
    this.unread.clear()
    this.drafts.clear()
  }

  async start(): Promise<void> {
    const app = this.app
    if (!app?.userId || this.starting) return
    const generation = ++this.generation
    this.starting = true
    this.notice = ''
    try {
      const result = await app.api.assistant.threads()
      if (generation === this.generation) this.select(result.items[0]?.threadId ?? '')
    } catch (error) {
      if (generation === this.generation) {
        if (!this.current) this.select('')
        this.notice = assistantIssue(error as Error)
      }
    } finally {
      if (generation === this.generation) this.starting = false
    }
  }

  create(source?: ThreadSource, id: string = ''): ChatModel {
    const chat = new ChatModel()
    if (this.context && this.app?.userId) {
      chat.open(this.context, this.app, source, id)
      if (source) this.scoped.add(chat)
      chat.draft = this.drafts.get(id) ?? ''
      chat.finished = (model: ChatModel): void => {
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
    if (chat.threadId && chat.draft) this.drafts.set(chat.threadId, chat.draft)
    else this.drafts.delete(chat.threadId)
    chat.close()
  }

  select(id: string): void {
    this.generation++
    this.starting = false
    this.notice = ''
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
    this.unread.delete(id)
    this.drafts.delete(id)
    if (this.current?.threadId === id) {
      this.current.draft = ''
      this.select('')
    }
  }
}
