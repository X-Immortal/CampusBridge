import { Campus, issue, Page } from '../business/Campus'
import { ConversationView, UserSearchView } from '../business/api'
import { relative } from '../business/format'
import { Avatar, Ink, Notice, toast } from '../ui/Common'
import { Rows, Tail } from '../ui/Rows'
import { Alerts } from './Alerts'
import { preferredChannel } from './presentation'

@ComponentV2
struct Count {
  @Require @Param value: number

  build() {
    if (this.value > 0) {
      Text(this.value > 99 ? '99+' : String(this.value)).fontColor(Ink.paper).fontSize(11)
        .textAlign(TextAlign.Center).height(18).constraintSize({ minWidth: 18 }).padding({ left: 5, right: 5 })
        .borderRadius(9).backgroundColor(Ink.red).maxFontScale(1.15)
    }
  }
}

@ComponentV2
export struct Inbox {
  @Require @Param app: Campus
  @Local channel: number = -1
  @Local marking: boolean = false
  @Local entry: number = 0
  private check: number = 0

  aboutToAppear(): void {
    this.enter()
  }

  aboutToDisappear(): void {
    this.check++
  }

  @Monitor('app.tab')
  async enter(): Promise<void> {
    const check = ++this.check
    if (this.app.tab !== 3 || !this.app.userId) return
    await this.app.refreshCounts()
    if (check !== this.check || !this.app.userId || this.app.tab !== 3) return
    this.channel = preferredChannel(this.app.chats, this.app.alerts)
    this.entry++
  }

  private choose(channel: number): void {
    this.check++
    if (channel === this.channel) return
    const change = (): void => {
      this.app.closeDetail()
      this.channel = channel
      this.entry++
    }
    if (this.app.split && this.app.selection && this.app.leaveChecks.get(this.app.selection)?.(change)) return
    change()
  }

  private async readAll(): Promise<void> {
    if (this.marking) return
    this.marking = true
    try {
      await this.app.api.chat.markAllConversationsRead()
      this.app.chatVersion++
      this.app.refreshCounts()
      toast(this.getUIContext(), '全部私信已标为已读')
    } catch (error) {
      toast(this.getUIContext(), issue(error as Error))
    } finally {
      this.marking = false
    }
  }

  build() {
    Column() {
      Row({ space: 23 }) {
        ForEach(['私信', '通知'], (label: string, i: number) => {
          Row({ space: 6 }) {
            Text(label).fontSize(this.channel === i ? 22 : 18).fontColor(this.channel === i ? Ink.text : Ink.muted)
              .fontWeight(this.channel === i ? FontWeight.Bold : FontWeight.Medium)
              .maxFontScale(1.35).animation({ duration: 150, curve: Curve.EaseOut })
            Count({ value: i === 0 ? this.app.chats : this.app.alerts })
          }.height(48).accessibilityGroup(true).accessibilitySelected(this.channel === i).onClick(() => this.choose(i))
        })
        Blank()
        if (this.channel === 0) {
          SymbolGlyph($r('sys.symbol.ellipsis_circle')).fontColor([Ink.text]).fontSize(21).padding(11)
            .accessibilityText('更多私信操作').enabled(!this.marking)
            .bindMenu([{ value: '全部私信标为已读', action: () => this.readAll() },
              { value: '黑名单', action: () => this.app.open(Page.Blocked) }])
        }
      }.width('100%').height(54).padding({ left: 18, right: 6 })
      if (this.channel < 0) {
        Notice({ skeleton: 'people', busy: true }).layoutWeight(1)
      } else if (this.channel === 0) {
        Conversations({ app: this.app }).layoutWeight(1)
      } else {
        Alerts({ app: this.app, entry: this.entry }).layoutWeight(1)
      }
    }.width('100%').height('100%')
  }
}

@ComponentV2
struct Conversations {
  @Require @Param app: Campus
  @Local entries: Rows<ConversationView> = new Rows<ConversationView>(20, (row: ConversationView) => row.id ?? '')
  @Local users: Rows<UserSearchView> = new Rows<UserSearchView>(20)
  @Local query: string = ''
  private timer: number = -1

  aboutToAppear(): void {
    this.load(true)
  }

  aboutToDisappear(): void {
    clearTimeout(this.timer)
  }

  @Monitor('app.chatVersion', 'app.tab')
  refresh(): void {
    if (this.app.tab === 3) this.load(true, true)
  }

  private load(reset: boolean, keep: boolean = false): void {
    this.entries.load(async (page: number, size: number) => (await this.app.api.chat.listConversations(page, size)).data.data, reset, keep)
  }

  private search(input: string): void {
    clearTimeout(this.timer)
    this.query = input
    if (!input.trim()) return
    this.users = new Rows<UserSearchView>(20)
    this.users.busy = true
    this.timer = setTimeout(() => this.find(), 220)
  }

  private find(): void {
    clearTimeout(this.timer)
    if (!this.query.trim()) return
    this.users.load(async () => (await this.app.api.profile.searchUsers(this.query.trim(), 1, 20)).data.data, true)
  }

  @Builder
  bar() {
    Search({ value: this.query, placeholder: '搜索同学昵称' }).fontColor(Ink.text).placeholderColor(Ink.muted)
      .placeholderFont({ size: 14 }).textFont({ size: 14 }).height(39).borderRadius(20)
      .backgroundColor(Ink.faint).margin({ left: 16, right: 16, top: 6, bottom: 6 })
      .onChange((v: string) => this.search(v)).onSubmit(() => this.find())
  }

  @Builder
  person(user: UserSearchView) {
    Row({ space: 12 }) {
      Avatar({ name: user.nickname ?? '同学', userId: user.userId ?? '', url: user.avatarUrl, diameter: 48 })
        .onClick(() => this.app.open(Page.Profile, { id: user.userId }))
      Column({ space: 6 }) {
        Text(user.nickname || '同学').fontColor(Ink.text).fontSize(16).fontWeight(FontWeight.Bold)
        if (user.campus || user.college) {
          Text([user.campus, user.college].filter(Boolean).join(' · ')).fontSize(13).fontColor(Ink.muted)
        }
      }.layoutWeight(1).alignItems(HorizontalAlign.Start)
      Text('私信').fontSize(14).fontColor(Ink.brand).height(40)
    }.width('100%').padding({ left: 17, right: 20, top: 13, bottom: 13 }).onClick(() => {
      this.query = ''
      this.app.selectDetail(Page.Conversation, { id: user.userId, text: user.nickname })
    })
  }

  @Builder
  results() {
    if (!this.users.items.some((user: UserSearchView) => user.userId !== this.app.userId)) {
      Notice({ skeleton: 'people', title: this.users.error || '没有找到相关同学', busy: this.users.busy,
        label: this.users.error ? '重试' : '', action: () => this.find() }).layoutWeight(1)
    } else {
      List() {
        ForEach(this.users.items.filter((user: UserSearchView) => user.userId !== this.app.userId), (user: UserSearchView) => {
          ListItem() { this.person(user) }
        }, (user: UserSearchView) => String(user.userId))
      }.layoutWeight(1).width('100%')
    }
  }

  @Builder
  preview(chat: ConversationView) {
    Row({ space: 12 }) {
      Avatar({ name: chat.peerNickname || '同学', userId: chat.peerUserId ?? '', url: chat.peerAvatarUrl, diameter: 48 })
        .onClick(() => this.app.open(Page.Profile, { id: chat.peerUserId }))
      Column({ space: 8 }) {
        Row({ space: 9 }) {
          Text(chat.peerNickname || '同学').fontColor(Ink.text).fontSize(16).fontWeight(FontWeight.Bold)
            .layoutWeight(1).maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis })
          Text(relative(chat.lastMessageAt, this.app.minute)).fontSize(12).fontColor(Ink.muted)
        }.width('100%')
        Row({ space: 10 }) {
          Text() {
            if (this.app.drafts.get(chat.id ?? '')?.trim()) {
              Span('[草稿] ').fontColor(Ink.red)
              Span(this.app.drafts.get(chat.id ?? '')?.trim() || '')
            } else {
              Span(chat.lastMessagePreview || '')
            }
          }.fontColor(Ink.muted).fontSize(14).maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis }).layoutWeight(1)
          Count({ value: chat.unreadCount ?? 0 })
        }.width('100%')
      }.layoutWeight(1).alignItems(HorizontalAlign.Start)
    }.width('100%').padding({ top: 13, bottom: 13, left: 17, right: 17 })
      .backgroundColor(this.app.split && this.app.selection?.id === chat.peerUserId ? Ink.soft : Ink.paper)
      .onClick(() => this.app.selectDetail(Page.Conversation, { id: chat.peerUserId, text: chat.peerNickname ?? '', conversationId: chat.id }))
  }

  build() {
    Column() {
      this.bar()
      if (this.query.trim()) {
        this.results()
      } else if (this.entries.items.length) {
        Refresh({ refreshing: $$this.entries.refreshing }) {
          List() {
            ForEach(this.entries.items, (chat: ConversationView) => {
              ListItem() { this.preview(chat) }
            }, (chat: ConversationView) => this.entries.revision + ':' + chat.id)
            ListItem() {
              Tail({ busy: this.entries.busy, more: this.entries.items.length < this.entries.total,
                error: this.entries.error, next: () => this.load(false) })
            }
          }.width('100%').height('100%').scrollBar(BarState.Off)
            .divider({ color: Ink.line, strokeWidth: 0.5, startMargin: 77, endMargin: 17 }).onReachEnd(() => this.load(false))
        }.layoutWeight(1).onRefreshing(() => this.load(true, true))
      } else {
        Notice({ skeleton: 'people', title: this.entries.error || '还没有私信', busy: this.entries.busy,
          illustration: this.entries.error ? undefined : $r('app.media.letter'),
          label: this.entries.error ? '重试' : '刷新', action: () => this.load(true) }).layoutWeight(1)
      }
    }.height('100%').width('100%')
  }
}
