import { ContentItemView } from '../business/api'
import { Follow } from '../account/Follow'
import { canInteract, postStatus } from '../community/posts'
import { Campus, Page } from '../business/Campus'
import { category, mode, place, relative, remaining, reward, taskState } from '../business/format'
import { Avatar, Ink, Photos } from '../ui/Common'
import { highlight, Match } from './query'
import { PrivatePhoto } from '../ui/Attachments'
import { PostActions } from '../community/PostActions'

@ComponentV2
export struct FeedCard {
  @Require @Param app: Campus
  @Require @Param item: ContentItemView
  @Param keyword: string = ''
  @Param status: string = ''
  @Param hideAuthor: boolean = false
  @Event selectTag: (tag: string) => void = () => {}

  private read(): void {
    this.app.open(this.item.itemType === 'TASK' ? Page.Task : Page.Post, { id: this.item.sourceId })
  }

  @Builder
  byline() {
    Row({ space: 10 }) {
      if (!this.hideAuthor) {
        Avatar({ userId: this.item.authorId ?? 0, name: this.item.authorName ?? '', url: this.item.authorAvatarUrl, diameter: 38 })
          .onClick(() => this.app.open(Page.Profile, { id: this.item.authorId }))
      }
      Column({ space: 3 }) {
        Row({ space: 7 }) {
          if (!this.hideAuthor) {
            Text(this.item.authorName || '同学').fontColor(Ink.text).fontSize(15).fontWeight(FontWeight.Bold)
              .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).flexShrink(1)
              .onClick(() => this.app.open(Page.Profile, { id: this.item.authorId }))
          }
          if (this.item.itemType === 'TASK') {
            if (this.status) {
              Text(taskState(this.status)).fontSize(13).fontWeight(FontWeight.Medium)
                .fontColor(this.status === 'OPEN' ? Ink.green : Ink.secondary)
            }
            if (this.item.category) {
              Text(category(this.item.category)).fontColor(Ink.brand).fontSize(11).fontWeight(FontWeight.Medium)
                .padding({ left: 7, right: 7, top: 3, bottom: 3 }).borderRadius(12).backgroundColor(Ink.soft)
            }
          }
        }.width('100%')
        if (this.item.createdAt) {
          Text(relative(this.item.createdAt, this.app.minute)).fontSize(12).fontColor(Ink.muted)
        }
      }.layoutWeight(1).alignItems(HorizontalAlign.Start)
      if (!this.hideAuthor && this.item.authorId && this.item.viewerFollowsAuthor !== undefined) {
        Follow({ app: this.app, userId: this.item.authorId, followed: this.item.viewerFollowsAuthor, compact: true })
      }
    }.width('100%')
  }

  @Builder
  task() {
    Column({ space: 6 }) {
      if (place(this.item)) {
        Row({ space: 6 }) {
          SymbolGlyph($r('sys.symbol.mappin_and_rectangle')).fontColor([Ink.muted]).fontSize(14)
          Text() {
            ForEach(highlight(place(this.item), this.keyword), (part: Match) => {
              Span(part.text).fontColor(part.hit ? Ink.brand : Ink.secondary)
            })
          }.fontColor(Ink.secondary).fontSize(13).maxLines(2)
            .textOverflow({ overflow: TextOverflow.Ellipsis }).layoutWeight(1)
        }.width('100%')
      }
      if (this.item.rewardDescription) {
        Text(this.item.rewardDescription).fontColor(Ink.secondary).fontSize(13).lineHeight(20)
      }
      Flex({ wrap: FlexWrap.Wrap, alignItems: ItemAlign.Center, justifyContent: FlexAlign.SpaceBetween }) {
        if (this.item.deadline) {
          Row({ space: 5 }) {
            SymbolGlyph($r('sys.symbol.clock')).fontColor([Ink.gold]).fontSize(13)
            Text(remaining(this.item.deadline, this.app.minute)).fontSize(13).fontColor(Ink.gold)
          }.padding({ left: 8, right: 8, top: 5, bottom: 5 }).borderRadius(6).backgroundColor(Ink.goldSoft)
        }
        if (this.item.matchingMode) {
          Row({ space: 3 }) {
            Text(mode(this.item.matchingMode)).fontColor(Ink.secondary).fontSize(13)
            SymbolGlyph($r('sys.symbol.chevron_right')).fontColor([Ink.muted]).fontSize(12)
          }.constraintSize({ minHeight: 26 })
        }
      }.width('100%')
    }.width('100%').alignItems(HorizontalAlign.Start).margin({ top: 10 })
  }

  @Builder
  post() {
    if (this.item.images?.length) {
      if (this.status && !canInteract(this.status)) {
        PrivatePhoto({ app: this.app, read: async () => (await this.app.api.posts.readImage1(
          this.item.sourceId!, Number(this.item.images![0].split('/').pop()))).data }).margin({ top: 12 })
      } else {
        Photos({ app: this.app, images: this.item.images ?? [] }).margin({ top: 12 })
      }
    }
    Row({ space: 4 }) {
      Flex({ wrap: FlexWrap.Wrap, alignItems: ItemAlign.Center }) {
        if (this.status && this.status !== 'PUBLISHED') {
          Text(postStatus(this.status)).fontSize(12).fontColor(Ink.secondary).backgroundColor(Ink.faint)
            .padding({ top: 4, bottom: 4, left: 7, right: 7 }).borderRadius(5).margin({ right: 10, top: 4, bottom: 6 })
        }
        ForEach(this.item.tags ?? [], (tag: string) => {
          Text('#' + tag).fontColor(Ink.brand).fontSize(13).constraintSize({ minHeight: 34 }).margin({ right: 9 })
            .onClick(() => this.selectTag(tag))
        }, (tag: string) => tag)
      }.layoutWeight(1)
      if (!this.status || canInteract(this.status)) {
        PostActions({ app: this.app, postId: this.item.sourceId ?? 0, likes: this.item.likeCount ?? 0,
          replies: this.item.replyCount ?? 0, marks: this.item.markCount ?? 0, liked: this.item.viewerLiked,
          marked: this.item.viewerMarked, discuss: () => {
            this.app.open(Page.Post, { id: this.item.sourceId, text: 'discussion' })
          } })
      }
    }.width('100%').margin({ top: 5 })
  }

  build() {
    Column() {
      if (!this.hideAuthor || (this.item.itemType === 'TASK' && (this.status || this.item.category ||
        this.item.rewardType || this.item.createdAt))) {
        this.byline()
      }
      Row({ space: 8 }) {
        Text() {
          ForEach(highlight(this.item.title, this.keyword), (part: Match) => {
            Span(part.text).fontColor(part.hit ? Ink.brand : Ink.text)
          })
        }.fontSize(17).fontColor(Ink.text).lineHeight(25).fontWeight(FontWeight.Bold)
          .maxLines(2).textOverflow({ overflow: TextOverflow.Ellipsis }).layoutWeight(1)
        if (this.item.itemType === 'TASK') {
          Text(reward(this.item.rewardType, this.item.rewardAmount)).fontWeight(FontWeight.Bold)
            .fontSize(this.item.rewardType === 'ONLINE' ? 19 : 15).maxFontScale(1.3)
            .fontColor(this.item.rewardType === 'ONLINE' ? Ink.brand : this.item.rewardType === 'FREE' ? Ink.green : Ink.gold)
        }
        if (this.hideAuthor && this.item.itemType === 'POST') {
          Text(relative(this.item.createdAt)).fontColor(Ink.muted).fontSize(12)
        }
      }.width('100%').margin({ top: this.hideAuthor && this.item.itemType === 'POST' ? 0 : 8 })
      if (this.item.summary) {
        Text() {
          ForEach(highlight(this.item.summary?.replace(/\s+/g, ' '), this.keyword, true), (part: Match) => {
            Span(part.text).fontColor(part.hit ? Ink.brand : Ink.secondary)
          })
        }.fontSize(15).lineHeight(23).fontColor(Ink.secondary)
          .maxLines(this.hideAuthor && this.item.itemType === 'TASK' ? 2 : 3).textOverflow({ overflow: TextOverflow.Ellipsis }).margin({ top: 5 })
      }
      if (this.item.itemType === 'TASK') {
        this.task()
      } else {
        this.post()
      }
    }.alignItems(HorizontalAlign.Start).padding({ left: 16, right: 16, top: 15,
      bottom: this.item.itemType === 'TASK' ? 15 : 5 }).width('100%').onClick(() => this.read())
  }
}
