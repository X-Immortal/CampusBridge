import type { ChatApi, MessageContext, MessagePage, MessageView } from '../business/api'
import type { UploadFile } from '../business/multipart'
import { mergeMessages } from './chat'

const pageSize = 30

export class ThreadHistory {
  messages: MessageView[] = []
  hasOlder = false
  private cursor?: number
  private pending = false
  private updating = false

  constructor(private id: string, private api: ChatApi, private active: () => boolean,
    private changed: (messages: MessageView[], prepend: number) => void) {}

  merge(items: MessageView[], older = false) {
    const previous = this.messages.length
    this.messages = mergeMessages(this.messages, items, this.id)
    if (previous !== this.messages.length) this.changed(this.messages, older ? this.messages.length - previous : 0)
  }

  async history() {
    if (!this.active()) return
    const before = this.cursor === undefined ? undefined : this.messages[0]?.sequence
    const result = (await this.api.listMessages(this.id, before, undefined, pageSize)).data.data
    if (!this.active()) return
    const items = result?.items ?? []
    this.hasOlder = !!result?.hasMore
    this.cursor ??= items[items.length - 1]?.sequence ?? 0
    this.merge(items, !!before)
    if (this.pending) await this.catchUp()
  }

  // 只有按顺序补拉到的最后一条才能推进游标，实时推送可能先于中间一页到达。
  async catchUp(): Promise<boolean> {
    this.pending = true
    if (this.cursor === undefined || this.updating || !this.active()) return false
    this.updating = true
    try {
      while (this.pending && this.active()) {
        this.pending = false
        const cursor: number = this.cursor
        const page: MessagePage | undefined = (await this.api.listMessages(this.id, undefined, cursor, pageSize)).data.data
        if (!this.active()) return false
        const items = page?.items ?? []
        this.merge(items)
        const last: number = items[items.length - 1]?.sequence ?? cursor
        if (last > cursor) {
          this.cursor = last
          if (page?.hasMore) this.pending = true
        }
      }
      return true
    } finally {
      this.updating = false
    }
  }
}

export async function deliver(api: ChatApi, id: string, text: string, file: UploadFile | undefined,
  context: MessageContext | undefined, sent: (message: MessageView, image: boolean) => boolean) {
  if (file) {
    const message = (await api.sendImageMessage(id, file, context)).data.data
    if (!message?.id) throw new Error('未收到图片发送结果')
    if (!sent(message, true)) return
  }
  const content = text.trim()
  if (content) {
    const message = (await api.sendMessage(id, { content, context: file ? undefined : context })).data.data
    if (!message?.id) throw new Error('未收到消息发送结果')
    sent(message, false)
  }
}
