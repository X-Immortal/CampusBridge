import { MessageView } from '../business/api'
import { Campus, Page } from '../business/Campus'
import { PrivatePhoto } from '../ui/Attachments'
import { Avatar, IconButton, Ink } from '../ui/Common'

@ComponentV2
export struct ChatBubble {
  @Require @Param app: Campus
  @Require @Param message: MessageView
  @Require @Param name: string
  @Param avatar: string | undefined = undefined
  @Param title: string | undefined = undefined
  @Param read: boolean = false

  private own(): boolean {
    return this.message.senderId === this.app.userId
  }

  private post(): boolean {
    return this.message.contextType === 'POST'
  }

  private report(): void {
    this.app.report('MESSAGE', this.message.id,
      this.message.type === 'IMAGE' ? '来自' + this.name + '的图片' : this.message.content)
  }

  @Builder
  portrait() {
    Avatar({ name: this.own() ? this.app.profile?.nickname || '我' : this.name, diameter: 34,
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
          .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).flexShrink(1)
        SymbolGlyph($r('sys.symbol.chevron_right')).fontSize(12).fontColor([Ink.brand])
      }.onClick(() => this.app.open(this.post() ? Page.Post : Page.Task, { id: this.message.contextId }))
    }
  }

  build() {
    Row({ space: 8 }) {
      if (!this.own()) {
        this.portrait()
      } else if (this.read) {
        Text('已读').fontSize(11).fontColor(Ink.muted).alignSelf(ItemAlign.End).padding({ bottom: 2 })
      }
      Column({ space: 6 }) {
        if (this.message.contextId && this.message.contextType) {
          this.contextLink()
        }
        if (this.message.type === 'IMAGE') {
          PrivatePhoto({ app: this.app, wide: true, read: async (): Promise<ArrayBuffer> =>
            (await this.app.api.chat.readMessageImage(this.message.conversationId!, this.message.id!)).data })
        } else {
          Text(this.message.content).fontColor(this.own() ? '#32213F' : Ink.text).fontSize(16).lineHeight(23)
            .copyOption(CopyOptions.InApp)
        }
      }.alignItems(HorizontalAlign.Start).constraintSize({ maxWidth: '74%' }).flexShrink(1)
        .backgroundColor(this.own() ? '#E7D8F1' : Ink.paper)
        .padding(this.message.type === 'IMAGE' ? 6 : { top: 10, bottom: 10, left: 12, right: 12 })
        .borderRadius({ topLeft: this.own() ? 13 : 4, topRight: this.own() ? 4 : 13, bottomLeft: 13, bottomRight: 13 })
      if (this.own()) {
        this.portrait()
      } else {
        IconButton({ icon: $r('sys.symbol.flag'), label: '举报这条消息', diameter: 15, tint: Ink.muted,
          action: () => this.report() })
      }
    }.width('100%').alignItems(VerticalAlign.Top).justifyContent(this.own() ? FlexAlign.End : FlexAlign.Start)
  }
}
