import { LengthMetrics } from '@kit.ArkUI'
import { changeBlock } from '../account/Relations'
import { ConversationView, MessageContext, MessageView } from '../business/api'
import { Campus, issue, Page, Route } from '../business/Campus'
import { IconButton, Ink, NextFrame, Notice, toast } from '../ui/Common'
import { ChatBubble } from './ChatBubble'
import { ChatComposer } from './ChatComposer'
import { ChatLine, chatLines, missingTitles, resolveTitles, source, sourceKey } from './chat'
import { ThreadHistory } from './thread'

@ComponentV2
export struct Conversation {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Local chat: ConversationView | undefined = undefined
  @Local lines: ChatLine[] = []
  @Local choosingReport: boolean = false
  @Local loading: boolean = false
  @Local error: string = ''
  @Local syncError: string = ''
  @Local more: boolean = false
  @Local earlier: boolean = false
  @Local online: boolean | undefined = undefined
  @Local typing: boolean = false
  @Local readThrough: number = 0
  @Local titles: Map<string, string> = new Map()
  @Local quote: MessageContext | undefined = undefined
  @Local unseen: boolean = false
  private pending: Set<string> = new Set()
  private history?: ThreadHistory
  private presenceTimer: number = -1
  private typingTimer: number = -1
  private scroller: Scroller = new Scroller()
  private atEnd: boolean = true
  private owner: number = 0
  private disposed: boolean = false
  private ready: boolean = false

  aboutToAppear(): void {
    this.owner = this.app.userId
    this.disposed = false
    this.quote = this.route.postId ? source('POST', this.route.postId) : source('TASK', this.route.taskId)
    this.visible()
  }

  aboutToDisappear(): void {
    this.disposed = true
    this.clearPresence()
  }

  private active(): boolean {
    return !this.disposed && this.owner === this.app.userId && this.app.foreground && this.app.destination === this.route
  }

  private name(): string {
    return this.chat?.peerNickname || this.route.text || '同学'
  }

  private blocked(): boolean {
    return this.app.blocked.get(this.route.id!) === true
  }

  private clearPresence(): void {
    clearInterval(this.presenceTimer)
    clearTimeout(this.typingTimer)
    this.online = undefined
    this.typing = false
  }

  private inspect(): void {
    if (this.active() && this.chat?.id && !this.blocked()) this.app.live.signal(this.chat.id)
  }

  @Monitor('app.destination', 'app.foreground', 'app.live.opened')
  visible(): void {
    this.clearPresence()
    if (!this.active()) return
    this.presenceTimer = setInterval(() => this.inspect(), 30000)
    if (this.loading) return
    if (!this.ready) {
      this.open()
    } else {
      this.inspect()
      this.catchUp()
      this.checkBlock()
      this.fetchTitles(true)
    }
  }

  @Monitor('app.live.connected', 'app.relationsVersion')
  statusChanged(): void {
    if (this.blocked() || !this.app.live.connected) this.clearPresence()
    else if (this.active()) {
      clearInterval(this.presenceTimer)
      this.presenceTimer = setInterval(() => this.inspect(), 30000)
      this.inspect()
    }
  }

  @Monitor('app.live.latest')
  receive(): void {
    const frame = this.app.live.latest
    if (!this.chat?.id || frame?.conversationId !== this.chat.id || !this.active()) return
    if (frame.type === 'MESSAGE' && frame.message) {
      this.history?.merge([frame.message])
      this.catchUp()
    } else if (frame.type === 'READ') {
      this.readThrough = Math.max(this.readThrough, frame.messageId ?? 0)
    } else if (frame.type === 'PRESENCE') {
      this.online = frame.online
    } else if (frame.type === 'TYPING') {
      clearTimeout(this.typingTimer)
      this.typing = !!frame.typing
      if (this.typing) this.typingTimer = setTimeout(() => { this.typing = false }, 4000)
    }
  }

  private async checkBlock(): Promise<void> {
    const version = this.app.relationsVersion
    try {
      const blocked = (await this.app.api.chat.checkBlock(this.route.id!)).data.data?.blocked
      if (!this.active() || version !== this.app.relationsVersion) return
      this.app.blocked.set(this.route.id!, !!blocked)
      if (blocked) this.clearPresence()
      else this.inspect()
    } catch (error) {
      if (this.active()) toast(this.getUIContext(), issue(error as Error))
    }
  }

  private refreshed(): void {
    this.app.chatVersion++
    this.app.refreshCounts()
  }

  private async open(): Promise<void> {
    if (this.loading || !this.active()) return
    this.loading = true
    this.error = ''
    try {
      const api = this.app.api.chat
      const id = this.route.conversationId ?? (await api.createConversation({ peerUserId: this.route.id! })).data.data?.id
      if (!id) throw new Error()
      if (!this.active()) return
      const chat = (await api.markConversationRead(id)).data.data
      if (!chat?.id || chat.peerUserId !== this.route.id) throw new Error()
      if (!this.active()) return
      this.chat = chat
      this.checkBlock()
      this.history = new ThreadHistory(id, api, () => this.active(),
        (messages: MessageView[], prepend: number) => this.changed(messages, prepend))
      this.fetchTitles()
      await this.history.history()
      if (!this.active()) return
      this.more = this.history.hasOlder
      this.ready = true
      this.refreshed()
      this.inspect()
    } catch (error) {
      this.error = issue(error as Error)
    } finally {
      this.loading = false
    }
  }

  private async markRead(): Promise<void> {
    try {
      const chat = (await this.app.api.chat.markConversationRead(this.chat!.id!)).data.data
      if (chat && this.active()) {
        this.chat = chat
        this.refreshed()
        toast(this.getUIContext(), '已标为已读')
      }
    } catch (error) {
      if (this.active()) toast(this.getUIContext(), issue(error as Error))
    }
  }

  private async earlierMessages(): Promise<void> {
    if (this.earlier || !this.history || !this.active()) return
    this.earlier = true
    try {
      await this.history.history()
      this.more = this.history.hasOlder
    } catch (error) {
      if (this.active()) toast(this.getUIContext(), issue(error as Error))
    } finally {
      this.earlier = false
    }
  }

  private async catchUp(): Promise<void> {
    if (!this.active() || !this.history) return
    try {
      if (await this.history.catchUp()) {
        this.syncError = ''
        this.refreshed()
      }
    } catch (error) {
      this.syncError = issue(error as Error)
    }
  }

  private async fetchTitles(refresh: boolean = false): Promise<void> {
    const needed = missingTitles(this.history?.messages ?? [], this.quote,
      refresh ? new Map<string, string>() : this.titles, this.pending)
    while (needed.length && this.active()) {
      const batch = needed.splice(0, 100)
      batch.forEach((item: MessageContext) => this.pending.add(sourceKey(item.type, item.id)))
      try {
        const result = await resolveTitles(this.app.api.discovery, batch)
        if (this.active()) result.forEach((title: string, key: string) => this.titles.set(key, title))
      } catch (error) {
        return
      } finally {
        batch.forEach((item: MessageContext) => this.pending.delete(sourceKey(item.type, item.id)))
      }
    }
  }

  private readingOffset(): number {
    // 第一条的时间分段可能消失，按第二条消息原来的位置恢复阅读进度。
    try {
      return this.scroller.getItemRect(2).y
    } catch (error) {
      return 0
    }
  }

  private changed(messages: MessageView[], prepend: number): void {
    const follow = this.atEnd
    const anchor = prepend ? this.readingOffset() : 0
    this.lines = chatLines(messages)
    this.fetchTitles()
    if (prepend) {
      this.getUIContext().postFrameCallback(new NextFrame(() => {
        if (this.active()) this.scroller.scrollToIndex(prepend + 2, false, ScrollAlign.START,
          { extraOffset: LengthMetrics.vp(-anchor) })
      }))
    } else if (follow) this.bottom()
    else this.unseen = true
  }

  private bottom(): void {
    if (!this.lines.length || !this.active()) return
    this.unseen = false
    this.atEnd = true
    this.getUIContext().postFrameCallback(new NextFrame(() => {
      if (this.active() && !this.loading) this.scroller.scrollEdge(Edge.Bottom)
    }))
  }

  private sent(message: MessageView): void {
    this.atEnd = true
    this.history?.merge([message])
    this.bottom()
    this.catchUp()
  }

  private profile(): void {
    this.app.open(Page.Profile, { id: this.route.id })
  }

  @Builder
  header() {
    Row() {
      IconButton({ icon: $r('sys.symbol.chevron_left'), label: '返回', action: () => {
        if (!this.app.leaveChecks.get(this.route)?.()) this.app.back()
      } })
      Text(this.name()).fontSize(18).fontColor(Ink.text).fontWeight(FontWeight.Bold).flexShrink(1)
        .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).onClick(() => this.profile())
      if (this.blocked()) {
        Text('已拉黑').fontSize(13).fontColor(Ink.red).margin({ left: 9 })
      } else if (this.typing || this.online !== undefined) {
        Row({ space: 5 }) {
          Circle().width(6).height(6).fill(this.online ? Ink.green : '#A1A9B8')
          Text(this.typing ? '正在输入…' : this.online ? '在线' : '离线').fontSize(12).fontColor(Ink.muted)
        }.margin({ left: 9 })
      }
      Blank()
      if (this.chat) {
        SymbolGlyph($r('sys.symbol.ellipsis_circle')).fontSize(21).fontColor([Ink.text]).padding(11)
          .accessibilityText('更多会话操作')
          .bindMenu([{ value: '查看主页', action: () => this.profile() },
            { value: '标为已读', action: () => this.markRead() },
            { value: '举报消息', enabled: this.more || this.lines.some(line => line.message.senderId !== this.app.userId),
              action: () => {
                this.getUIContext().getFocusController().clearFocus()
                this.choosingReport = true
              } },
            { value: '举报对方', action: () => this.app.report('USER', this.route.id, this.name()) },
            { value: this.blocked() ? '解除拉黑' : '拉黑对方',
              action: () => changeBlock(this.getUIContext(), this.app, this.route.id!, this.name(), !this.blocked()) }])
      }
    }.padding({ left: 4, right: 6 }).height(54).width('100%').backgroundColor(Ink.paper)
  }

  @Builder
  logView() {
    Stack({ alignContent: Alignment.Bottom }) {
      List({ scroller: this.scroller, space: 16, initialIndex: this.lines.length }) {
        ListItem() {
          if (this.more) {
            Button(this.earlier ? '正在加载…' : '加载更早的消息').fontSize(13).fontColor(Ink.brand)
              .backgroundColor(Color.Transparent).enabled(!this.earlier).onClick(() => this.earlierMessages())
          } else if (!this.lines.length) {
            Text('暂无消息，发一句打个招呼吧').fontSize(14).fontColor(Ink.muted).padding({ top: 48 })
          }
        }.width('100%')
        ForEach(this.lines, (line: ChatLine) => {
          ListItem() {
            Column({ space: 16 }) {
              if (line.time) {
                Text(line.time).fontSize(12).fontColor(Ink.muted).lineHeight(20)
              }
              ChatBubble({ app: this.app, message: line.message, name: this.name(), avatar: this.chat?.peerAvatarUrl,
                read: this.readThrough >= (line.message.id ?? 0),
                choosingReport: this.choosingReport, exitReport: () => { this.choosingReport = false },
                title: this.titles.get(sourceKey(line.message.contextType, line.message.contextId)) })
            }.width('100%')
          }
        }, (line: ChatLine) => line.message.id + ':' + line.time)
      }.width('100%').height('100%').padding({ left: 12, right: 12, bottom: 18 }).scrollBar(BarState.Off)
        .onAppear(() => this.bottom())
        .onScrollIndex((_first: number, last: number) => {
          this.atEnd = last >= this.lines.length
          if (this.atEnd) this.unseen = false
        }).onSizeChange(() => { if (this.atEnd) this.bottom() })
      if (this.unseen) {
        Button('查看新消息').fontSize(14).fontColor(Ink.brand).backgroundColor(Ink.paper)
          .margin({ bottom: 10 }).onClick(() => this.bottom())
      }
    }.layoutWeight(1).width('100%').backgroundColor('#F4F5F8')
  }

  build() {
    Column() {
      this.header()
      Divider().color(Ink.line)
      if (this.loading || this.error || !this.chat) {
        Notice({ busy: !this.error, title: '无法打开会话', body: this.error, label: '重试', action: () => this.open() })
          .layoutWeight(1)
      } else {
        if (this.syncError) {
          Row({ space: 8 }) {
            Text(this.syncError).layoutWeight(1).fontSize(13).fontColor(Ink.gold)
            Button('重新获取消息').fontSize(13).fontColor(Ink.brand).backgroundColor(Color.Transparent)
              .onClick(() => this.catchUp())
          }.padding({ left: 12, right: 8 }).width('100%')
        }
        this.logView()
        Divider().color(Ink.line)
        ChatComposer({ app: this.app, route: this.route, conversationId: this.chat.id!, blocked: this.blocked(),
          choosingReport: this.choosingReport, exitReport: () => { this.choosingReport = false },
          quote: this.quote, title: this.titles.get(sourceKey(this.quote?.type, this.quote?.id)),
          clearQuote: () => { this.quote = undefined }, sent: (message: MessageView) => this.sent(message) })
      }
    }.width('100%').height('100%').backgroundColor(Ink.paper)
  }
}
