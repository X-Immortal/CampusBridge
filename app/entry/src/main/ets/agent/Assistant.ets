import { KeyCode } from '@kit.InputKit'
import { LengthMetrics } from '@kit.ArkUI'
import { AssistantLine } from '../ui/AssistantLine'
import { Campus, Page, Route } from '../business/Campus'
import { Action, Header, IconButton, Ink, NextFrame, Notice } from '../ui/Common'
import { ChatModel, Line } from '../ui/ChatModel'
import { AssistantSpace } from './AssistantSpace'
import { sourcePrompts } from './context'
import { ChatHistory } from './ChatHistory'

const promptIcons: Resource[] = [$r('sys.symbol.magnifyingglass'), $r('sys.symbol.doc_plaintext_and_pencil'),
  $r('sys.symbol.checkmark_clipboard')]
const promptColors: string[] = [Ink.brand, Ink.gold, Ink.green]
const questions: string[] = ['帮我找找附近的互助任务', '帮我起草一个取快递的需求', '我有哪些任务要处理？']

@ComponentV2
struct Welcome {
  @Param prompts: string[] = questions
  @Param compact: boolean = false
  @Param related: boolean = false
  @Event choose: (q: string) => void = () => {}

  build() {
    Scroll() {
      Column({ space: 11 }) {
        if (!this.compact) {
          Image($r('app.media.assistant_welcome')).width(205).aspectRatio(238 / 124).objectFit(ImageFit.Contain)
            .accessibilityLevel('no')
          Text(this.related ? '想先了解什么？' : '今天需要什么帮助？').fontSize(23).fontColor(Ink.text)
            .fontWeight(FontWeight.Bold).margin({ bottom: 20 })
        }
        ForEach(this.prompts, (q: string, i: number) => {
          Row({ space: 12 }) {
            if (!this.related && i < promptIcons.length) {
              SymbolGlyph(promptIcons[i]).fontSize(20).fontColor([promptColors[i]])
            }
            Text(q).fontSize(15).fontColor(Ink.text).lineHeight(22).layoutWeight(1)
            SymbolGlyph($r('sys.symbol.arrow_up_left')).fontSize(15).fontColor([Ink.muted])
          }.width('100%').padding({ left: 16, right: 14, top: 14, bottom: 14 }).borderRadius(16)
            .backgroundColor(Ink.faint).accessibilityGroup(true).accessibilityText('填入问题 ' + q).onClick(() => this.choose(q))
        }, (q: string) => q)
      }.width('100%').constraintSize({ maxWidth: 470 })
        .padding({ left: 22, right: 22, top: this.compact ? 10 : 20, bottom: this.compact ? 18 : 74 })
    }.width('100%').height('100%').align(Alignment.Center).scrollBar(BarState.Off)
  }
}

@ComponentV2
struct Dialogue {
  @Require @Param chat: ChatModel
  @Param keyboard: boolean = false
  @Param reconnect: (() => void) | undefined = undefined
  @Param prompts: string[] = questions
  @Local private follow: boolean = true
  private scroller: ListScroller = new ListScroller()
  private scrolling: boolean = false
  private mounted: boolean = false
  private previewing: boolean = false

  aboutToAppear(): void {
    this.mounted = true
    this.bottom()
  }

  aboutToDisappear(): void {
    this.mounted = false
  }

  @Monitor('chat')
  switched(): void {
    this.follow = true
    this.bottom()
  }

  @Monitor('chat.change', 'chat.busy')
  bottom(): void {
    if (!this.mounted || !this.follow || this.scrolling || !this.chat.lines.length) return
    this.scrolling = true
    this.getUIContext().postFrameCallback(new NextFrame(() => {
      this.scrolling = false
      if (this.mounted && this.chat.visible && this.follow && this.chat.lines.length) {
        const pending = this.chat.snapshot?.pendingInterrupt
        const index = pending?.approvalId ? this.chat.lines.findIndex(line => line.id === pending.surfaceId) : -1
        if (index >= 0) this.scroller.scrollToIndex(index + 1, false, ScrollAlign.START)
        else this.scroller.scrollEdge(Edge.Bottom)
      }
    }))
  }

  private async earlier(): Promise<void> {
    if (!this.chat.snapshot?.hasMore || this.chat.loading || this.chat.busy) return
    const chat = this.chat
    const first = chat.lines[0]?.id
    let offset: number = 0
    try {
      offset = this.scroller.getItemRect(1).y
    } catch (error) {
      offset = 0
    }
    this.follow = false
    await chat.older()
    if (chat !== this.chat || !this.mounted) return
    const index = chat.lines.findIndex((item: Line) => item.id === first)
    if (index <= 0) return
    this.getUIContext().postFrameCallback(new NextFrame(() => {
      if (this.mounted && this.chat === chat) this.scroller.scrollToIndex(index + 1, false, ScrollAlign.START,
        { extraOffset: LengthMetrics.vp(-offset) })
    }))
  }

  private choose(q: string): void {
    const chat = this.chat
    chat.draft = q
    this.getUIContext().postFrameCallback(new NextFrame((): void => {
      if (!this.mounted || chat !== this.chat || !chat.visible || chat.busy || chat.draft !== q) return
      this.getUIContext().getFocusController().requestFocus('assistantInput-' + this.getUniqueId())
    }))
  }

  @Computed
  get canSend(): boolean {
    return !!this.chat.draft.trim() && !this.chat.needsSync && !this.chat.loading && !this.chat.busy
  }

  private send(): void {
    if (!this.canSend) return
    this.follow = true
    try {
      this.getUIContext().getFocusController().clearFocus()
    } catch (error) {
      this.previewing = false
    }
    this.chat.send(this.chat.draft.trim())
    this.bottom()
  }

  @Builder
  body() {
    Stack({ alignContent: Alignment.Bottom }) {
      List({ scroller: this.scroller, space: 14 }) {
        ListItem() {
          if (this.chat.snapshot?.hasMore) {
            Text(this.chat.loading ? '加载中…' : '查看更早的消息').fontSize(13).fontColor(Ink.brand)
              .textAlign(TextAlign.Center).width('100%').height(36).onClick(() => this.earlier())
          } else {
            Blank().height(1)
          }
        }
        ForEach(this.chat.lines, (item: Line) => {
          ListItem() {
            AssistantLine({ item: item, typing: item.id === this.chat.streaming })
              .onSizeChange(() => this.bottom())
          }
        }, (item: Line) => item.instance + ':' + item.key)
        ListItem() {
          if (this.chat.outcome && !this.chat.busy && !this.chat.snapshot?.pendingInterrupt) {
            Row({ space: 8 }) {
              Text(this.chat.outcome.text).fontSize(14).fontColor(Ink.secondary).layoutWeight(1)
              Button(this.chat.outcome.label).backgroundColor(Ink.soft).fontColor(Ink.brand)
                .fontSize(14).height(38).onClick(() => this.chat.showRecord())
            }.width('100%').padding({ bottom: 10 })
          } else if (this.chat.stopped) {
            Text('已停止生成').fontSize(13).fontColor(Ink.muted)
          } else if (this.chat.busy && (!this.chat.streaming || this.chat.progress)) {
            Row({ space: 8 }) {
              LoadingProgress().color(Ink.brand).height(18).width(18)
              Text(this.chat.stopping ? '正在停止' : this.chat.progress || '正在思考…')
                .fontColor(Ink.muted).fontSize(14)
            }.height(30)
          } else {
            Blank().height(1)
          }
        }
      }.width('100%').height('100%').padding({ left: 16, right: 16 })
        .onWillScroll((offset: number, _state: ScrollState, source: ScrollSource) => {
          if (offset < 0 && (source === ScrollSource.DRAG || source === ScrollSource.FLING)) this.follow = false
        })
        .onDidScroll((offset: number, _state: ScrollState) => {
          if (offset > 0 && this.scroller.isAtEnd()) this.follow = true
        }).onSizeChange(() => this.bottom())
      if (!this.follow && !this.chat.snapshot?.pendingInterrupt?.approvalId) {
        Button('回到最新').fontSize(13).fontColor(Ink.brand).backgroundColor(Ink.paper)
          .border({ width: 0.8, color: Ink.brandLine, radius: 20 }).margin({ bottom: 8 }).height(36)
          .onClick(() => {
            this.follow = true
            this.bottom()
          })
      }
    }.width('100%').layoutWeight(1)
  }

  @Builder
  input() {
    if (this.chat.source?.title && !this.chat.snapshot?.pendingInterrupt?.approvalId) {
      Row({ space: 8 }) {
        SymbolGlyph($r('sys.symbol.doc_text')).fontSize(16).fontColor([Ink.brand])
        Text(this.chat.source?.title).fontSize(14).fontColor(Ink.secondary).maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis }).layoutWeight(1)
      }.width('100%').padding({ left: 20, right: 20, top: 6, bottom: 4 })
    }
    if (this.chat.review?.uncertain && !this.chat.review.dismissed && !this.chat.busy) {
      Row() {
        Text('结果待核对').fontColor(Ink.gold).fontSize(14).layoutWeight(1)
        Button('查看记录').backgroundColor(Color.Transparent).fontColor(Ink.brand).fontSize(14)
          .onClick(() => {
            if (this.chat.review?.uncertain) this.chat.review.view(this.chat.review.uncertain)
          })
        IconButton({ label: '关闭提醒', icon: $r('sys.symbol.xmark'), diameter: 14,
          action: () => {
            if (this.chat.review) this.chat.review.dismissed = true
          } })
      }.width('100%').padding({ left: 20, right: 6 })
    }
    if (this.chat.snapshot?.pendingInterrupt && !this.chat.busy &&
      (this.chat.snapshot?.pendingInterrupt?.reason !== 'tool_approval' || !this.chat.review?.current)) {
      Row({ space: 12 }) {
        Text(this.chat.snapshot?.pendingInterrupt?.message).fontSize(14).fontColor(Ink.secondary)
          .layoutWeight(1).maxLines(3).textOverflow({ overflow: TextOverflow.Ellipsis })
        if (this.chat.snapshot?.pendingInterrupt?.reason === 'ask_user') {
          Button('取消本轮').fontSize(14).fontColor(Ink.brand).backgroundColor(Color.Transparent)
            .onClick(() => this.chat.dismiss())
        }
      }.padding({ left: 18, right: 8, top: 6, bottom: 6 }).width('100%')
    }
    if (this.chat.busy || !this.chat.snapshot?.pendingInterrupt ||
        this.chat.snapshot?.pendingInterrupt?.reason === 'ask_user') {
      Row({ space: 6 }) {
        TextArea({ text: this.chat.draft,
          placeholder: this.chat.snapshot?.pendingInterrupt?.reason === 'ask_user' ? '补充信息…' : '问问校园助手…' })
          .id('assistantInput-' + this.getUniqueId())
          .fontSize(16).fontColor(Ink.text).maxLines(5).maxLength(8000).backgroundColor(Color.Transparent)
          .padding({ left: 12, right: 4, top: 11, bottom: 11 }).layoutWeight(1)
          .onChange((text: string, preview: PreviewText) => {
            this.previewing = !!preview?.value
            this.chat.draft = text
          })
          .onKeyPreIme((event: KeyEvent): boolean => {
            if (event.type !== KeyType.Down || event.keyCode !== KeyCode.KEYCODE_ENTER ||
              this.previewing || event.getModifierKeyState?.(['Shift'])) return false
            this.send()
            return true
          })
        IconButton({ icon: this.chat.busy ? $r('sys.symbol.stop_circle_fill') : $r('sys.symbol.arrow_up_circle_fill'),
          label: this.chat.busy ? '停止' : '发送', diameter: 35,
          tint: this.chat.busy || this.canSend ? Ink.brand : Ink.brandLine,
          action: () => {
            if (this.chat.busy) this.chat.cancel()
            else this.send()
          } }).enabled(this.chat.busy ? !this.chat.stopping : this.canSend)
      }.width('100%').alignItems(VerticalAlign.Bottom).padding(5).borderRadius(26).backgroundColor(Ink.paper)
        .border({ width: 1, color: this.keyboard ? Ink.brandLine : Ink.line })
        .shadow({ radius: 14, color: '#0D472754', offsetY: 3 }).margin({ top: 6, bottom: 11 })
    }
  }

  build() {
    Column() {
      if (this.chat.lines.length || this.chat.busy) {
        this.body()
      } else if (this.chat.loading || this.chat.needsSync) {
        Notice({ busy: this.chat.loading, title: '无法读取对话', body: this.chat.notice, label: '重新查询',
          action: () => this.chat.refresh() }).layoutWeight(1)
      } else {
        Welcome({ prompts: this.prompts, compact: this.keyboard, related: !!this.chat.source,
          choose: (q: string) => this.choose(q) }).layoutWeight(1)
      }
      if (this.chat.notice && (!this.chat.needsSync || this.chat.lines.length)) {
        Row({ space: 6 }) {
          SymbolGlyph($r('sys.symbol.exclamationmark_circle')).fontSize(15).fontColor([Ink.muted])
          Text(this.chat.notice).fontColor(this.chat.lines.length ? Ink.red : Ink.secondary).fontSize(13).lineHeight(20)
            .layoutWeight(1)
          Button(this.chat.threadId ? '重新查询' : this.reconnect ? '重新连接' : '知道了')
            .fontSize(14).fontColor(Ink.brand)
            .backgroundColor(Color.Transparent).onClick(() => {
              if (this.chat.threadId) this.chat.refresh()
              else if (this.reconnect) this.reconnect()
              else this.chat.notice = ''
            })
        }.padding({ left: 19, right: 4 }).width('100%')
      }
      Column() {
        this.input()
      }.padding({ left: 12, right: 12 }).width('100%')
    }.width('100%').height('100%')
  }
}

@ComponentV2
export struct Assistant {
  @Require @Param app: Campus
  @Require @Param space: AssistantSpace
  @Local history: boolean = false
  private shown?: ChatModel
  private selection?: () => void

  aboutToAppear(): void {
    this.syncVisibility()
  }

  aboutToDisappear(): void {
    if (this.shown) this.shown.visible = false
    this.shown = undefined
  }

  @Monitor('app.taskVersion', 'app.alertVersion', 'app.minute')
  recheck(): void {
    this.space.current?.recheck()
  }

  @Monitor('app.userId', 'app.tab', 'app.destination', 'app.foreground', 'space.current', 'history')
  syncVisibility(): void {
    const chat = this.space.current
    const shown = this.app.foreground && this.app.tab === 2 && !this.app.destination && !this.history
    if (this.shown && this.shown !== chat) this.shown.visible = false
    if (shown && this.app.userId && !chat) this.space.start()
    if (chat) {
      const returning = !chat.visible && shown && this.shown === chat
      chat.visible = shown
      if (shown && chat.threadId) this.space.unread.delete(chat.threadId)
      if (returning && chat.threadId && !chat.busy && !this.selection) chat.refresh()
    }
    this.shown = chat
  }

  private newChat(q: string = ''): void {
    this.app.signedIn(() => {
      this.space.select('')
      if (q && this.space.current) this.space.current.draft = q
    })
  }

  @Builder
  sheet() {
    ChatHistory({ app: this.app, space: this.space, dismiss: (then: () => void) => {
      this.selection = then
      this.history = false
    } })
  }

  @Monitor('app.wide')
  resize(): void {
    if (this.app.wide) this.history = false
  }

  @Builder
  content() {
    Column() {
      Row({ space: 6 }) {
        if (!this.app.wide || !this.app.userId) {
          Stack({ alignContent: Alignment.TopEnd }) {
            IconButton({ icon: $r('sys.symbol.line_3_horizontal'), label: '历史会话',
              action: () => this.app.signedIn(() => { this.history = true }) })
            if (this.space.unread.size) {
              Circle().width(7).height(7).fill(Ink.red).margin({ right: 4, top: 6 })
            }
          }
        }
        Text('校园助手').fontColor(Ink.text).fontSize(20).fontWeight(FontWeight.Bold).layoutWeight(1)
        IconButton({ icon: $r('sys.symbol.square_and_pencil'), label: '新建对话',
          action: () => this.newChat() })
      }.height(56).width('100%').padding({ left: this.app.wide && this.app.userId ? 18 : 8, right: 8 })
      if (!this.app.userId) {
        Welcome({ choose: (q: string) => this.newChat(q) }).layoutWeight(1)
        Column() {
          Action({ label: '登录后与助手对话', action: () => this.app.open(Page.Auth) })
        }.width('100%').padding({ left: 18, right: 18, bottom: 14 })
      } else if (this.space.starting) {
        Notice({ busy: true }).layoutWeight(1)
      } else if (this.space.current) {
        Dialogue({ chat: this.space.current, keyboard: this.space.keyboard, reconnect: () => this.space.start() }).layoutWeight(1)
      }
    }.width('100%').height('100%').constraintSize({ maxWidth: 760 })
  }

  build() {
    GridRow({ columns: 3, breakpoints: { value: ['700vp'], reference: BreakpointsReference.ComponentSize } }) {
      GridCol({ span: { xs: 0, sm: this.app.userId ? 1 : 0 } }) {
        if (this.app.wide && this.app.userId) {
          Row() {
            ChatHistory({ app: this.app, space: this.space }).layoutWeight(1)
            Divider().vertical(true).height('100%').color(Ink.line)
          }.height('100%').width('100%')
        }
      }.height('100%')
      GridCol({ span: { xs: 3, sm: this.app.userId ? 2 : 3 } }) {
        this.content()
      }.height('100%')
    }.width('100%').height('100%').constraintSize({ maxWidth: 1140 }).bindSheet($$this.history, this.sheet(), {
      height: SheetSize.LARGE, backgroundColor: Ink.paper, onDisappear: () => {
        const selected = this.selection
        this.selection = undefined
        if (this.app.userId) selected?.()
      }
    })
  }
}

@ComponentV2
export struct TaskAssistant {
  @Require @Param app: Campus
  @Require @Param space: AssistantSpace
  @Require @Param route: Route
  @Local chat?: ChatModel

  aboutToAppear(): void {
    this.chat = this.space.create(this.route.source)
    this.syncVisibility()
  }

  aboutToDisappear(): void {
    if (this.chat) this.space.release(this.chat)
  }

  @Monitor('app.taskVersion', 'app.alertVersion', 'app.minute')
  recheck(): void {
    this.chat?.recheck()
  }

  @Monitor('app.destination', 'app.foreground')
  syncVisibility(): void {
    const chat = this.chat
    if (!chat) return
    const shown = this.app.foreground && this.app.destination === this.route
    const returning = !chat.visible && shown
    chat.visible = shown
    if (returning && chat.threadId) {
      this.space.unread.delete(chat.threadId)
      chat.refresh()
    }
  }

  build() {
    Column() {
      Header({ app: this.app, title: '校园助手' })
      if (this.chat) {
        Dialogue({ chat: this.chat, keyboard: this.space.keyboard, prompts: sourcePrompts(this.route.focus) }).layoutWeight(1)
          .constraintSize({ maxWidth: 760 })
      }
    }.width('100%').height('100%')
  }
}
