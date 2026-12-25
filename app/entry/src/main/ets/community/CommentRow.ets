import { PostView, ReplyView } from '../business/api'
import { Campus, Page } from '../business/Campus'
import { moment } from '../business/format'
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

  build() {
    Column({ space: 6 }) {
      Row({ space: 7 }) {
        Avatar({ url: this.reply.authorAvatarUrl, name: this.reply.authorName || '同学', diameter: 27 })
        Text(this.reply.authorName || '同学').fontSize(14).fontWeight(FontWeight.Bold).fontColor(Ink.text)
          .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).flexShrink(1)
        if (this.post.authorId === this.reply.authorId) {
          Text('楼主').fontSize(11).fontColor(Ink.secondary).backgroundColor(Ink.faint).padding(4).borderRadius(5)
        }
        if (this.pinned) {
          Text('作者置顶').fontSize(11).fontColor(Ink.brand).backgroundColor(Ink.soft).padding(4).borderRadius(5)
        }
        if (this.reply.parentAuthorName && this.reply.parentReplyId !== this.reply.rootReplyId) {
          Text('回复 @' + this.reply.parentAuthorName).fontSize(13).fontColor(Ink.muted)
            .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).flexShrink(1)
        }
      }.onClick(() => this.app.open(Page.Profile, { id: this.reply.authorId }))
      Text(this.reply.content || '').fontColor(Ink.text).fontSize(15).lineHeight(23).copyOption(CopyOptions.LocalDevice)
      Row({ space: 14 }) {
        Text(moment(this.reply.createdAt)).fontSize(12).fontColor(Ink.muted)
        if (canInteract(this.post.status)) {
          Row({ space: 4 }) {
            SymbolGlyph(this.reply.likedByCurrentUser ? $r('sys.symbol.hand_thumbsup_fill') : $r('sys.symbol.hand_thumbsup'))
              .fontSize(14).fontColor([this.reply.likedByCurrentUser ? Ink.brand : Ink.muted])
            Text(this.reply.likeCount ? String(this.reply.likeCount) : '赞').fontSize(13)
              .fontColor(this.reply.likedByCurrentUser ? Ink.brand : Ink.muted)
          }.height(33).accessibilityText(this.reply.likedByCurrentUser ? '取消点赞' : '点赞').onClick(this.like)
          if (this.post.status === 'PUBLISHED') {
            Text('回复').height(33).fontSize(13).fontColor(Ink.muted).onClick(this.compose)
          }
          Text('…').height(33).width(38).textAlign(TextAlign.Center).fontSize(19).fontColor(Ink.muted)
            .bindMenu(this.options()).accessibilityText(this.reply.rootReplyId ? '回复操作' : '评论操作')
        }
      }.width('100%').enabled(!this.busy)
    }.padding({ left: this.reply.rootReplyId ? 49 : 18, right: 18, top: 13, bottom: 4 })
      .backgroundColor(this.focused ? Ink.soft : Ink.paper).width('100%').alignItems(HorizontalAlign.Start)
      .border({ width: { top: this.reply.rootReplyId ? 0 : 0.5 }, color: Ink.line })
  }
}
