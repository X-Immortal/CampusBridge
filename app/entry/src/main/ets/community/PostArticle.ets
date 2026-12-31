import { attachment } from '../agent/context'
import { FileView, PostDetailView, PostView, UserHomepageView } from '../business/api'
import { Campus, Page } from '../business/Campus'
import { relative } from '../business/format'
import { Follow } from '../account/Follow'
import { Feed, Query } from '../discovery/query'
import { Avatar, IconButton, Ink, Photos } from '../ui/Common'
import { PrivatePhoto } from '../ui/Attachments'
import { canInteract, editable, statusMessage } from './posts'

@ComponentV2
export struct PostHeader {
  @Require @Param app: Campus
  @Require @Param data: PostDetailView
  @Require @Param post: PostView
  @Param busy: boolean = false
  @Event back: () => void = () => {}
  @Event edit: () => void = () => {}
  @Event close: () => void = () => {}
  @Event remove: () => void = () => {}
  @Local author: UserHomepageView | undefined = undefined
  @Local marked: boolean = false

  aboutToAppear(): void {
    this.load()
  }

  @Monitor('data')
  load(): void {
    this.marked = !!this.data.markedByCurrentUser
    this.loadAuthor()
  }

  @Monitor('app.reaction')
  reaction(): void {
    const change = this.app.reaction
    if (change && !change.like && change.postId === this.post.id) this.marked = change.active
  }

  @Monitor('app.relationsVersion', 'app.userId')
  async loadAuthor(): Promise<void> {
    const id = this.post.authorId
    if (!id) return
    try {
      this.author = (await this.app.api.profile.getUserHomepage(id)).data.data
    } catch (error) {
      this.author = undefined
    }
  }

  private owner(): boolean {
    return !!this.app.userId && this.app.userId === this.post.authorId
  }

  private options(): MenuElement[] {
    const menu: MenuElement[] = []
    menu.push({ value: '咨询助手', action: () => this.app.signedIn(() => this.app.open(Page.Assistant, {
      source: { attachments: [attachment({ type: 'post', postId: this.post.id }, this.post.title)] }
    })) })
    if (this.marked) menu.push({ value: '我的收藏', action: () => this.app.open(Page.Posts, { index: 2 }) })
    if (this.owner()) {
      if (editable(this.post, this.app.userId)) menu.push({ value: '编辑帖子', action: () => this.edit() })
      if (this.post.status === 'PUBLISHED') menu.push({ value: '关闭评论', action: () => this.close() })
      if (this.post.status === 'CLOSED') menu.push({ value: '恢复评论', action: () => this.close() })
      menu.push({ value: '删除帖子', action: () => this.remove() })
    } else if (canInteract(this.post.status)) {
      menu.push({ value: '举报帖子', action: () => this.app.report('POST', this.post.id, this.post.title) })
    }
    return menu
  }

  build() {
    Row() {
      IconButton({ icon: $r('sys.symbol.chevron_left'), label: '返回', action: this.back })
      Row({ space: 8 }) {
        Avatar({ name: this.post.authorName || '同学', userId: this.post.authorId ?? 0, url: this.post.authorAvatarUrl, diameter: 36 })
        Column({ space: 2 }) {
          Row({ space: 4 }) {
            Text(this.post.authorName || '同学').fontSize(15).fontColor(Ink.text).fontWeight(FontWeight.Bold)
              .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).flexShrink(1)
            if (this.author?.verified) {
              SymbolGlyph($r('sys.symbol.checkmark_circle_fill')).fontSize('13vp').fontColor([Ink.brand]).accessibilityText('已实名')
            }
          }.width('100%')
          Text(relative(this.post.createdAt, this.app.minute)).fontSize(12).fontColor(Ink.muted).maxLines(1)
        }.layoutWeight(1).alignItems(HorizontalAlign.Start)
      }.height(52).layoutWeight(1).onClick(() => this.app.open(Page.Profile, { id: this.post.authorId }))
      if (!this.owner() && this.post.authorId && !this.app.blocked.get(this.post.authorId)) {
        Follow({ app: this.app, userId: this.post.authorId, followed: this.author?.followedByCurrentUser ?? false,
          mutual: this.author?.mutualFollow ?? false })
        IconButton({ icon: $r('sys.symbol.paperplane'), label: '私信作者', diameter: 21, action: () => {
          this.app.signedIn(() => {
            if (!this.owner()) this.app.open(Page.Conversation, {
              id: this.post.authorId, text: this.post.authorName ?? '', postId: this.post.id
            })
          })
        } })
      }
      if (this.owner() || canInteract(this.post.status)) {
        SymbolGlyph($r('sys.symbol.ellipsis_circle')).fontColor([Ink.text]).fontSize(21)
          .padding(10).accessibilityText('帖子操作').enabled(!this.busy).bindMenu(this.options())
      }
    }.width('100%').constraintSize({ minHeight: 58 }).padding({ left: 2, right: 6 })
  }
}

@ComponentV2
export struct PostArticle {
  @Require @Param app: Campus
  @Require @Param data: PostDetailView
  @Require @Param post: PostView
  @Event edit: () => void = () => {}
  @Event imageReady: () => void = () => {}
  @Local reason: string = ''
  @Local reasonError: boolean = false

  aboutToAppear(): void {
    this.loadReason()
  }

  private owner(): boolean {
    return !!this.app.userId && this.app.userId === this.post.authorId
  }

  @Monitor('data')
  private async loadReason(): Promise<void> {
    this.reason = ''
    this.reasonError = false
    if (this.post.status !== 'REJECTED' || !this.owner() || !this.post.id) return
    try {
      const review = (await this.app.api.moderation.getMyContentReview('POST', this.post.id)).data.data
      if (review?.status === 'REJECTED') this.reason = review.decisionNote ?? ''
    } catch (error) {
      this.reasonError = true
    }
  }

  private topic(tag: string): void {
    const query = new Query().select(Feed.Posts)
    query.tag = tag
    this.app.open(Page.Search, { query })
  }

  @Builder
  status() {
    Column({ space: 7 }) {
      Text(statusMessage(this.post.status)).fontColor(Ink.text).fontSize(14).lineHeight(22)
      if (this.reason) {
        Text('驳回原因 · ' + this.reason).fontColor(Ink.red).fontSize(14).lineHeight(21)
      } else if (this.reasonError) {
        Text('重新加载审核原因').fontSize(14).fontColor(Ink.brand).onClick(() => this.loadReason())
      }
      if (this.owner()) {
        Text(this.post.status === 'REJECTED' ? '修改帖子' : '查看我的帖子').height(30).fontColor(Ink.brand)
          .fontSize(14).onClick(() => {
            if (this.post.status === 'REJECTED') this.edit()
            else this.app.open(Page.Posts)
          })
      }
    }.width('100%').alignItems(HorizontalAlign.Start).padding(12).backgroundColor(Ink.faint).borderRadius(10)
  }

  @Builder
  gallery() {
    if (canInteract(this.post.status)) {
      Photos({ app: this.app, images: (this.data.images ?? []).map((file: FileView) => file.fileUrl ?? ''),
        ready: () => this.imageReady() })
    } else {
      Flex({ wrap: FlexWrap.Wrap }) {
        ForEach(this.data.images ?? [], (file: FileView) => {
          PrivatePhoto({ app: this.app, read: async () =>
            (await this.app.api.posts.readImage1(this.post.id!, file.id!)).data }).margin({ right: 8, bottom: 8 })
        }, (file: FileView) => String(file.id))
      }.width('100%')
    }
  }

  build() {
    Column({ space: 16 }) {
      if (statusMessage(this.post.status)) {
        this.status()
      }
      Text(this.post.title ?? '').fontSize(21).lineHeight(30).fontColor(Ink.text).fontWeight(FontWeight.Bold)
        .copyOption(CopyOptions.LocalDevice)
      Text(this.post.content ?? '').fontSize(16).fontColor(Ink.text).lineHeight(27).copyOption(CopyOptions.LocalDevice)
      if (this.data.images?.length) {
        this.gallery()
      }
      if (this.post.tags?.length) {
        Flex({ wrap: FlexWrap.Wrap }) {
          ForEach(this.post.tags, (tag: string) => {
            Text('#' + tag).fontSize(14).fontColor(Ink.brand).margin({ right: 13 }).height(29)
              .onClick(() => this.topic(tag))
          }, (tag: string) => tag)
        }.width('100%')
      }
    }.alignItems(HorizontalAlign.Start).width('100%').padding({ top: 13, left: 18, right: 18, bottom: 19 })
  }
}
