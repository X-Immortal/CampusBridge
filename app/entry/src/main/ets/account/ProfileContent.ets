import { MyReplyPostView, PublicReviewView, ReplyView, ReviewSummary } from '../business/api'
import { Campus, Page } from '../business/Campus'
import { apiOrigin } from '../business/Platform'
import { relative } from '../business/format'
import { highlight, Match } from '../discovery/query'
import { Avatar, Ink } from '../ui/Common'
import { Reputation, reputation } from './publications'

@ComponentV2
export struct ReplyHistory {
  @Require @Param app: Campus
  @Require @Param group: MyReplyPostView
  @Param keyword: string = ''
  @Local expanded: boolean = false

  aboutToAppear(): void {
    const key = this.keyword.toLocaleLowerCase()
    this.expanded = !!key && !!this.group.replies?.slice(1)
      .some((r: ReplyView) => !!r.content?.toLocaleLowerCase().includes(key))
  }

  private open(replyId?: number): void {
    this.app.open(Page.Post, { id: this.group.post?.id, text: '我的评论', replyId })
  }

  @Builder
  excerpt(value: string, size: number, lines: number, color: string) {
    Text() {
      ForEach(highlight(value.replace(/\s+/g, ' '), this.keyword, true), (part: Match) => {
        Span(part.text).fontColor(part.hit ? Ink.brand : color)
      })
    }.fontColor(color).fontSize(size).lineHeight(size + 7).maxLines(lines).textOverflow({ overflow: TextOverflow.Ellipsis })
  }

  build() {
    Column({ space: 9 }) {
      ForEach((this.group.replies ?? []).slice(0, this.expanded ? undefined : 1), (reply: ReplyView) => {
        Column({ space: 5 }) {
          Row({ space: 10 }) {
            Column() {
              this.excerpt(reply.content ?? '', 15, 3, Ink.text)
            }.layoutWeight(1).alignItems(HorizontalAlign.Start)
            Text(relative(reply.createdAt)).fontColor(Ink.muted).fontSize(12)
          }.width('100%').alignItems(VerticalAlign.Top)
          if (reply.parentReplyId) {
            Text(reply.parentContentPreview ? '↳  ' + (reply.parentAuthorName || '同学') + '  ' + reply.parentContentPreview :
              '↳  原评论已不可见').fontSize(13).fontColor(Ink.muted).lineHeight(20)
              .maxLines(2).textOverflow({ overflow: TextOverflow.Ellipsis })
          }
        }.width('100%').alignItems(HorizontalAlign.Start).onClick(() => this.open(reply.id))
      }, (reply: ReplyView) => String(reply.id))
      Row({ space: 10 }) {
        Column({ space: 2 }) {
          this.excerpt((this.group.post?.authorName ? this.group.post.authorName + ' · ' : '') +
            (this.group.post?.title || '原帖'), 14, 2, Ink.secondary)
          if (this.keyword || !this.group.replies?.[0]?.parentContentPreview) {
            this.excerpt(this.group.post?.content ?? '', 13, 2, Ink.muted)
          }
        }.alignItems(HorizontalAlign.Start).layoutWeight(1)
        if (this.group.post?.coverUrl) {
          Image(apiOrigin + this.group.post.coverUrl).objectFit(ImageFit.Cover).width(55).height(55).borderRadius(6)
        }
      }.padding(11).backgroundColor(Ink.faint).borderRadius(8).width('100%').onClick(() => this.open())
      if ((this.group.replies?.length ?? 0) > 1) {
        Text(this.expanded ? '收起  ⌃' : '展开另外 ' + ((this.group.replies?.length ?? 0) - 1) + ' 条评论  ﹀')
          .fontSize(13).fontColor(Ink.brand).height(32).onClick(() => { this.expanded = !this.expanded })
      }
    }.width('100%').alignItems(HorizontalAlign.Start).padding(16)
  }
}

@ComponentV2
export struct Cooperation {
  @Require @Param summary: ReviewSummary
  @Local explain: boolean = false

  build() {
    Column({ space: 12 }) {
      Row({ space: 7 }) {
        if (this.summary.averageRating) {
          SymbolGlyph($r('sys.symbol.star_fill')).fontSize(18).fontColor([Ink.gold])
          Text(this.summary.averageRating.toFixed(1)).fontSize(19).fontColor(Ink.gold).fontWeight(FontWeight.Bold)
          Text(((this.summary.requesterReviewCount ?? 0) + (this.summary.providerReviewCount ?? 0)) + ' 条评价')
            .fontSize(14).fontColor(Ink.secondary)
        }
        Blank()
        Text(this.explain ? '收起说明' : '统计说明').fontSize(13).fontColor(Ink.brand).height(32)
          .onClick(() => { this.explain = !this.explain })
      }.width('100%')
      Row({ space: 10 }) {
        ForEach(reputation(this.summary), (role: Reputation) => {
          Column({ space: 7 }) {
            Row({ space: 6 }) {
              Text(role.role).fontWeight(FontWeight.Bold).fontSize(15).fontColor(Ink.text)
              Text('完成 ' + role.completed + ' 次').fontColor(Ink.muted).fontSize(12)
            }
            Text(role.reviews ? role.reviews + ' 条评价' + (role.rate ? ' · 好评率 ' + role.rate : '') : '暂无评价')
              .fontColor(Ink.secondary).fontSize(13).lineHeight(19)
            Text('平台认定违约 ' + role.breaches + ' 次').fontSize(13).fontColor(Ink.muted)
          }.alignItems(HorizontalAlign.Start).layoutWeight(1).padding(11).backgroundColor(Ink.faint).borderRadius(10)
        })
      }.width('100%')
      if (this.explain) {
        Text('4 星和 5 星算好评，按发布人和接单人分别统计。违约次数只统计平台最终认定该同学违约的任务。')
          .fontColor(Ink.muted).fontSize(13).lineHeight(21)
      }
    }.width('100%').padding({ left: 16, top: 9, right: 16, bottom: 14 })
  }
}

@ComponentV2
export struct ReviewRow {
  @Require @Param app: Campus
  @Require @Param review: PublicReviewView
  @Param nickname: string = ''

  build() {
    Column({ space: 10 }) {
      Row({ space: 10 }) {
        Avatar({ name: this.review.reviewerNickname || '同学', url: this.review.reviewerAvatarUrl })
        Column({ space: 4 }) {
          Row({ space: 6 }) {
            Text(this.review.reviewerNickname || '同学').fontSize(14).fontWeight(FontWeight.Bold).fontColor(Ink.text)
              .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).flexShrink(1)
            if (this.review.reviewerVerified) {
              SymbolGlyph($r('sys.symbol.checkmark_circle')).fontColor([Ink.green]).fontSize(15).accessibilityText('已实名')
            }
          }
          Text(relative(this.review.createdAt)).fontSize(12).fontColor(Ink.muted)
        }.layoutWeight(1).alignItems(HorizontalAlign.Start)
        Row({ space: 2 }) {
          ForEach([1, 2, 3, 4, 5], (n: number) => {
            SymbolGlyph($r('sys.symbol.star_fill')).fontSize(16)
              .fontColor([n <= (this.review.rating ?? 0) ? Ink.gold : Ink.line])
          })
        }.accessibilityText(this.review.rating + ' 星')
      }.width('100%').onClick(() => {
        if (this.review.reviewerId) this.app.open(Page.Profile, { id: this.review.reviewerId })
      })
      if (this.review.comment) {
        Text(this.review.comment).fontSize(15).fontColor(Ink.text).lineHeight(23)
      }
      Text() {
        Span(this.nickname + '作为' + (this.review.revieweeRole === 'REQUESTER' ? '发布人' : '接单人'))
          .fontColor(Ink.muted)
        if (this.review.taskTitle) {
          Span(' · ' + this.review.taskTitle).fontColor(Ink.brand)
        }
      }.fontSize(13).lineHeight(21).onClick(() => {
        if (this.review.taskId) this.app.open(Page.Task, { id: this.review.taskId, text: '合作评价' })
      })
    }.width('100%').padding(16).alignItems(HorizontalAlign.Start)
  }
}
