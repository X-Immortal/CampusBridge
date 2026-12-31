import { attachment } from '../agent/context'
import { PostView, ReplyView } from '../business/api'
import { Campus, Page } from '../business/Campus'
import { relative } from '../business/format'
import { Avatar, Ink } from '../ui/Common'
import { canInteract } from './posts'

@ComponentV2
export struct CommentRow {
  @Require @Param app: Campus
  @Require @Param post: PostView
  @Require @Param reply: ReplyView
  @Param pinned: boolean = false
  @Param focused: boolean = false
  @Param busy: boolean = false
  @Event compose: () => void = () => {}
  @Event like: () => void = () => {}
  @Event pin: () => void = () => {}
  @Event remove: () => void = () => {}

  private options(): MenuElement[] {
    const menu: MenuElement[] = []
    menu.push({ value: '咨询助手', action: () => this.app.signedIn(() => this.app.open(Page.Assistant, {
      source: { attachments: [attachment({ type: 'reply', postId: this.post.id, replyId: this.reply.id }, this.reply.content.slice(0, 48))] }
    })) })
    if (!this.reply.rootReplyId && this.app.userId && this.app.userId === this.post.authorId) {
      menu.push({ value: this.pinned ? '取消置顶' : '置顶', action: () => this.pin() })
    }
    if (this.app.userId === this.reply.authorId) {
      menu.push({ value: '删除', action: () => this.remove() })
    } else {
      menu.push({ value: '举报', action: () => this.app.report('REPLY', this.reply.id,
        (this.reply.authorName || '同学') + ' · ' + (this.reply.content ?? '')) })
    }
    return menu
  }

  private profile(): void {
    this.app.open(Page.Profile, { id: this.reply.authorId })
  }

  build() {
    Row({ space: 10 }) {
      Avatar({ url: this.reply.authorAvatarUrl, name: this.reply.authorName || '同学',
        userId: this.reply.authorId ?? 0, diameter: this.reply.rootReplyId ? 25 : 34 })
        .onClick(() => this.profile())
      Column() {
        Row({ space: 7 }) {
          Row({ space: 6 }) {
            Text(this.reply.authorName || '同学').fontSize(14).fontWeight(FontWeight.Medium).fontColor(Ink.secondary)
              .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).flexShrink(1)
            if (this.post.authorId === this.reply.authorId) {
              Text('楼主').fontSize(11).fontColor(Ink.brand).backgroundColor(Ink.soft)
                .padding({ top: 2, bottom: 2, left: 5, right: 5 }).borderRadius(4)
            }
            if (this.pinned) {
              Text('作者置顶').fontSize(11).fontColor(Ink.gold)
            }
          }.layoutWeight(1).height(30).onClick(() => this.profile())
          if (canInteract(this.post.status)) {
            Row({ space: 5 }) {
              SymbolGlyph(this.reply.likedByCurrentUser ? $r('sys.symbol.hand_thumbsup_fill') : $r('sys.symbol.hand_thumbsup'))
                .fontSize(15).fontColor([this.reply.likedByCurrentUser ? Ink.brand : Ink.muted])
              Text(this.reply.likeCount ? String(this.reply.likeCount) : '赞').fontSize(13)
                .fontColor(this.reply.likedByCurrentUser ? Ink.brand : Ink.muted)
            }.height(32).constraintSize({ minWidth: 44 }).justifyContent(FlexAlign.End).enabled(!this.busy)
              .accessibilityText(this.reply.likedByCurrentUser ? '取消点赞' : '点赞').onClick(this.like)
          }
        }.width('100%')
        Text() {
          if (this.reply.parentAuthorName && this.reply.parentReplyId !== this.reply.rootReplyId) {
            Span('回复 @' + this.reply.parentAuthorName + ' ').fontColor(Ink.brand)
          }
          Span(this.reply.content || '')
        }.fontColor(Ink.text).fontSize(15).lineHeight(23).copyOption(CopyOptions.LocalDevice)
        Row({ space: 12 }) {
          Text(relative(this.reply.createdAt, this.app.minute)).fontSize(12).fontColor(Ink.muted)
          if (canInteract(this.post.status)) {
            if (this.post.status === 'PUBLISHED') {
              Text('回复').height(35).fontSize(13).fontWeight(FontWeight.Medium).fontColor(Ink.secondary)
                .width(44).textAlign(TextAlign.Center).onClick(this.compose)
            }
            Blank()
            Text('···').height(35).width(44).textAlign(TextAlign.End).fontSize(18).fontWeight(FontWeight.Bold)
              .fontColor(Ink.muted).bindMenu(this.options()).accessibilityText(this.reply.rootReplyId ? '回复操作' : '评论操作')
          }
        }.width('100%').enabled(!this.busy)
      }.layoutWeight(1).alignItems(HorizontalAlign.Start)
    }.alignItems(VerticalAlign.Top).padding({ left: this.reply.rootReplyId ? 60 : 16, right: 18,
      top: this.reply.rootReplyId ? 2 : 12, bottom: 4 })
      .backgroundColor(this.focused ? Ink.soft : Ink.paper).width('100%')
  }
}
