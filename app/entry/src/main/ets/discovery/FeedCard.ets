import { ContentItemView } from '../business/api'
import { Campus, Page } from '../business/Campus'
import { category, mode, place, relative, remaining, reward } from '../business/format'
import { Avatar, Ink, Photos } from '../ui/Common'
import { PostActions } from '../community/PostActions'

@ComponentV2
export struct FeedCard {
  @Require @Param app: Campus
  @Require @Param item: ContentItemView
  @Event selectTag: (tag: string) => void = () => {}

  private read(): void {
    this.app.open(this.item.itemType === 'TASK' ? Page.Task : Page.Post, { id: this.item.sourceId })
  }

  @Builder
  byline() {
    Row({ space: 10 }) {
      Row({ space: 10 }) {
        Avatar({ name: this.item.authorName ?? '', url: this.item.authorAvatarUrl, diameter: 33 })
        Text(this.item.authorName).fontColor(Ink.text).fontSize(14).fontWeight(FontWeight.Medium)
          .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).constraintSize({ maxWidth: 115 })
      }.onClick(() => this.app.open(Page.Profile, { id: this.item.authorId }))
      Text(relative(this.item.createdAt)).fontSize(12).fontColor(Ink.muted).maxLines(1).layoutWeight(1)
      if (this.item.itemType === 'TASK') {
        Text(reward(this.item.rewardType, this.item.rewardAmount))
          .fontColor(this.item.rewardType === 'ONLINE' ? Ink.gold : Ink.brand)
          .fontSize(this.item.rewardType === 'ONLINE' ? 19 : 14).fontWeight(FontWeight.Bold)
      }
    }.width('100%')
  }

  @Builder
  task() {
    if (place(this.item)) {
      Row({ space: 5 }) {
        SymbolGlyph($r('sys.symbol.mappin_and_rectangle')).fontColor([Ink.muted]).fontSize(15)
        Text(place(this.item)).fontColor(Ink.muted).fontSize(14).maxLines(2)
          .textOverflow({ overflow: TextOverflow.Ellipsis }).layoutWeight(1)
      }.width('100%').margin({ top: 10 })
    }
    Row({ space: 8 }) {
      Text(category(this.item.category)).fontColor(Ink.brand).fontSize(12)
        .padding({ left: 8, right: 8, top: 4, bottom: 4 }).borderRadius(6).backgroundColor(Ink.soft)
      Text(mode(this.item.matchingMode)).fontColor(Ink.muted).fontSize(13)
      Blank()
      Text(remaining(this.item.deadline)).fontColor(Ink.gold).fontSize(13)
    }.width('100%').margin({ top: 12, bottom: 6 })
  }

  @Builder
  post() {
    if (this.item.images?.length) {
      Photos({ app: this.app, images: this.item.images ?? [], limit: 3 }).margin({ top: 12 })
    }
    if (this.item.tags?.length) {
      Flex({ wrap: FlexWrap.Wrap }) {
        ForEach(this.item.tags, (tag: string) => {
          Text('#' + tag).fontColor(Ink.brand).fontSize(14).margin({ top: 9, right: 12 })
            .onClick(() => this.selectTag(tag))
        }, (tag: string) => tag)
      }.width('100%')
    }
    PostActions({ app: this.app, postId: this.item.sourceId ?? 0, likes: this.item.likeCount ?? 0,
      replies: this.item.replyCount ?? 0, marks: this.item.markCount ?? 0, liked: this.item.viewerLiked ?? false,
      marked: this.item.viewerMarked ?? false, discuss: () => {
        this.app.open(Page.Post, { id: this.item.sourceId, text: 'discussion' })
      } }).margin({ top: 4 })
  }

  build() {
    Column() {
      this.byline()
      Text(this.item.title).fontSize(18).fontColor(Ink.text).lineHeight(25).fontWeight(FontWeight.Bold)
        .maxLines(2).textOverflow({ overflow: TextOverflow.Ellipsis }).margin({ top: 9 })
      if (this.item.summary) {
        Text(this.item.summary).fontSize(15).lineHeight(22).fontColor('#424A59')
          .maxLines(3).textOverflow({ overflow: TextOverflow.Ellipsis }).margin({ top: 4 })
      }
      if (this.item.itemType === 'TASK') {
        this.task()
      } else {
        this.post()
      }
    }.alignItems(HorizontalAlign.Start).padding({ left: 17, right: 17, top: 16, bottom: 10 })
      .width('100%').onClick(() => this.read())
  }
}
