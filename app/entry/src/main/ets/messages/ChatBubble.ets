import { MessageView } from '../business/api'
import { Campus, Page } from '../business/Campus'
import { PrivatePhoto } from '../ui/Attachments'
import { Avatar, Ink } from '../ui/Common'

@ComponentV2
export struct ChatBubble {
  @Require @Param app: Campus
  @Require @Param message: MessageView
  @Require @Param name: string
  @Param avatar: string | null | undefined = undefined
  @Param title: string | undefined = undefined
  @Param read: boolean = false
  @Param choosingReport: boolean = false
  @Event exitReport: () => void = () => {}
  @Local showActions: boolean = false

  private own(): boolean {
    return this.message.senderId === this.app.userId
  }

  private post(): boolean {
    return this.message.contextType === 'POST'
  }

  private report(): void {
    this.exitReport()
    this.app.report('MESSAGE', this.message.id,
      this.message.type === 'IMAGE' ? '来自' + this.name + '的图片' : this.message.content)
  }

  private textMenu(): EditMenuOptions {
    const reportId = TextMenuItemId.of('reportMessage')
    return {
      onCreateMenu: (items: TextMenuItem[]): TextMenuItem[] => {
        if (!this.own()) items.splice(2, 0, { content: '举报', id: reportId })
        return items
      },
      onMenuItemClick: (item: TextMenuItem): boolean => {
        if (!item.id.equals(reportId)) return false
        this.report()
        return true
      }
    }
  }

  @Builder
  imageMenu() {
    Menu() {
      MenuItem({ content: '举报这条消息' }).onClick(() => this.report())
    }
  }

  @Builder
  portrait() {
    Avatar({ name: this.own() ? this.app.profile?.nickname || '我' : this.name, diameter: 36, userId: this.message.senderId ?? '',
      url: this.own() ? this.app.profile?.avatarUrl : this.avatar })
      .onClick(() => this.app.open(Page.Profile, { id: this.message.senderId }))
  }

  @Builder
  contextLink() {
    if (this.title === '') {
      Text(this.post() ? '该帖子暂不可见' : '该任务暂不可见').fontColor(Ink.muted).fontSize(13)
    } else {
      Row({ space: 5 }) {
        SymbolGlyph(this.post() ? $r('sys.symbol.doc_text') : $r('sys.symbol.doc')).fontSize(14).fontColor([Ink.brand])
        Text(this.title || (this.post() ? '查看帖子' : '查看任务')).fontSize(13).fontColor(Ink.brand)
          .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).layoutWeight(1)
        SymbolGlyph($r('sys.symbol.chevron_right')).fontSize(12).fontColor([Ink.brand])
      }.width(this.message.type === 'IMAGE' ? 172 : '100%').padding({ left: 7, top: 3, bottom: 3 })
        .border({ width: { left: 2 }, color: Ink.brandLine })
        .onClick(() => this.app.open(this.post() ? Page.Post : Page.Task, { id: this.message.contextId ?? undefined }))
    }
  }

  @Builder
  picture() {
    PrivatePhoto({ app: this.app, wide: true, read: async (): Promise<ArrayBuffer> =>
      (await this.app.api.chat.readMessageImage(this.message.conversationId!, this.message.id!)).data })
  }

  build() {
    Row({ space: 8 }) {
      if (this.choosingReport && !this.own()) {
        Button({ type: ButtonType.Circle }) {
          SymbolGlyph($r('sys.symbol.flag')).fontSize(18).fontColor([Ink.brand])
        }.width(36).height(36).backgroundColor(Ink.paper).accessibilityText('举报这条消息')
          .onClick(() => this.report())
      } else if (!this.own()) {
        this.portrait()
      } else if (this.read) {
        Text('已读').fontSize(11).fontColor(Ink.muted).alignSelf(ItemAlign.End).padding({ bottom: 2 })
      }
      Column({ space: 8 }) {
        if (this.message.contextId && this.message.contextType) {
          this.contextLink()
        }
        if (this.message.type === 'IMAGE') {
          if (this.own()) {
            this.picture()
          } else {
            Stack() {
              this.picture()
            }.priorityGesture(LongPressGesture({ duration: 450 }).onAction(() => { this.showActions = true }))
              .bindContextMenu(this.showActions, this.imageMenu, { onDisappear: () => { this.showActions = false } })
              .accessibilityDescription('长按可举报这条消息')
          }
        } else {
          Text(this.message.content).fontColor(this.own() ? '#32213F' : Ink.text).fontSize(16).lineHeight(23)
            .copyOption(CopyOptions.InApp).editMenuOptions(this.textMenu())
            .accessibilityDescription(this.own() ? '' : '长按可复制或举报这条消息')
        }
      }.alignItems(HorizontalAlign.Start)
        .width(this.message.contextId && this.message.type !== 'IMAGE' ? '74%' : undefined)
        .constraintSize({ maxWidth: '74%' }).flexShrink(1)
        .backgroundColor(this.own() ? '#E9D8F0' : Ink.paper)
        .padding(this.message.type === 'IMAGE' ? 6 : { top: 10, bottom: 10, left: 13, right: 13 })
        .borderRadius({ topLeft: this.own() ? 16 : 5, topRight: this.own() ? 5 : 16, bottomLeft: 16, bottomRight: 16 })
      if (this.own()) {
        this.portrait()
      }
    }.width('100%').alignItems(VerticalAlign.Top).justifyContent(this.own() ? FlexAlign.End : FlexAlign.Start)
  }
}
