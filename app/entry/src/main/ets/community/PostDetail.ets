import { PostDetailView, ReplyView } from '../business/api'
import { Campus, issue, Page, Route } from '../business/Campus'
import { ServiceError } from '../business/session'
import { confirmAction, Header, Ink, NextFrame, Notice, toast } from '../ui/Common'
import { PostArticle, PostHeader } from './PostArticle'
import { PostActions } from './PostActions'
import { CommentRow } from './CommentRow'
import { children, collapsed, discussion, DiscussionRow, likeComment, rows, RowKind, Thread } from './discussion'
import { canInteract } from './posts'

interface Draft {
  root?: string
  text: string
}

@ComponentV2
export struct PostDetail {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Local data: PostDetailView | undefined = undefined
  @Local error: string = ''
  @Local replyError: string = ''
  @Local loading: boolean = false
  @Local busy: boolean = false
  @Local threads: Thread[] = []
  @Local page: number = 1
  @Local pages: number = 1
  @Local revision: number = 0
  @Local missing: boolean = false
  @Local focused: string = ''
  @Local editing: boolean = false
  @Local input: string = ''
  @Local parent: ReplyView | undefined = undefined
  @Local drafts: Map<string, Draft> = new Map()
  private scroller: Scroller = new Scroller()
  private request: number = 0
  private retryId: string = ''
  private pendingScroll?: string
  private pendingImage: boolean = false
  private disposed: boolean = false

  aboutToAppear(): void {
    this.disposed = false
    this.app.leaveChecks.set(this.route, () => this.intercept())
    this.load(1, this.route.replyId, this.route.text === 'discussion' || !!this.route.replyId)
  }

  aboutToDisappear(): void {
    this.disposed = true
    this.request++
    this.app.leaveChecks.delete(this.route)
  }

  @Monitor('app.userId')
  identity(): void {
    this.load(this.page, this.focused)
  }

  private intercept(): boolean {
    if (this.busy) return true
    if (this.editing) {
      this.collapseInput()
      return true
    }
    if (!this.drafts.size) return false
    confirmAction(this.getUIContext(), '放弃未发送的评论？', '离开帖子后，本页的评论和回复草稿将丢失。',
      '放弃草稿', '继续编辑', true).then((ok: boolean) => { if (ok) this.app.back() })
    return true
  }

  private async load(page: number = 1, focus: string = '', locate: boolean = false): Promise<void> {
    if (!this.route.id || this.disposed) return
    const request = ++this.request
    this.error = ''
    this.replyError = ''
    try {
      const data = (await this.app.api.posts.getPostDetail(this.route.id)).data.data
      if (request !== this.request) return
      if (!data?.post) {
        this.data = undefined
        this.error = '这篇帖子已不可见'
        return
      }
      this.pendingImage = !this.data && data.images?.length === 1 && canInteract(data.post.status)
      this.data = data
      if (data.post.status !== 'PUBLISHED') this.collapseInput()
      if (canInteract(data.post.status) || data.post.replyCount || focus) await this.read(page, focus, locate)
      else this.threads = []
    } catch (error) {
      if (request !== this.request) return
      if (error instanceof ServiceError && (error.status === 404 || error.status === 403)) {
        this.data = undefined
        this.error = '这篇帖子已不可见'
      } else this.error = issue(error as Error)
    }
  }

  private async read(page: number, focus: string = '', locate: boolean = true): Promise<void> {
    const request = ++this.request
    this.loading = true
    this.replyError = ''
    this.retryId = focus
    try {
      const threadPage = await discussion(this.app.api.posts, this.route.id!, this.data?.pinnedReply, page, focus)
      if (request !== this.request) return
      this.threads = threadPage.threads
      this.page = threadPage.page
      this.pages = threadPage.pages
      this.missing = threadPage.missing
      this.focused = threadPage.target?.id ?? ''
      this.revision++
      if (locate) this.scroll(this.focused)
      if (threadPage.target && this.route.compose && this.route.replyId === focus) {
        this.route.compose = false
        this.compose(threadPage.target)
      }
    } catch (error) {
      if (request !== this.request) return
      this.replyError = issue(error as Error)
      this.missing = false
      if (locate) this.scroll()
    } finally {
      if (request === this.request) this.loading = false
    }
  }

  private imageReady(): void {
    if (!this.pendingImage) return
    this.pendingImage = false
    if (this.pendingScroll !== undefined) this.scroll(this.pendingScroll)
  }

  private scroll(target: string = ''): void {
    this.pendingScroll = this.pendingImage ? target : undefined
    this.getUIContext().postFrameCallback(new NextFrame((): void => {
      if (this.disposed || !this.data?.post) return
      const i = target ? rows(this.threads).findIndex((row: DiscussionRow) => row.reply?.id === target) : -1
      this.scroller.scrollToIndex(i < 0 ? 1 : i + 2, false, i < 0 ? ScrollAlign.START : ScrollAlign.CENTER)
    }))
  }

  private async act(work: () => Promise<void>): Promise<void> {
    if (this.busy) return
    this.busy = true
    try {
      await work()
    } catch (error) {
      if (!this.disposed) toast(this.getUIContext(), issue(error as Error))
    } finally {
      this.busy = false
    }
  }

  private async remove(): Promise<void> {
    if (!await confirmAction(this.getUIContext(), '删除帖子？', '删除后，其他同学将看不到这篇帖子。',
      '确认删除', '取消', true)) return
    this.act(async () => {
      await this.app.api.posts.deletePost(this.route.id!)
      this.app.feedVersion++
      if (!this.disposed) {
        toast(this.getUIContext(), '帖子已删除')
        this.app.back()
      }
    })
  }

  private edit(): void {
    this.app.open(Page.PostEdit, { id: this.route.id, done: () => this.load(this.page) })
  }

  private close(): void {
    this.act(async () => {
      const api = this.app.api.posts
      if (this.data?.post?.status === 'PUBLISHED') await api.closePost(this.route.id!)
      else if (this.data?.post?.status === 'CLOSED') await api.reopenPost(this.route.id!)
      else return
      this.app.feedVersion++
      await this.load(this.page)
    })
  }

  private compose(reply?: ReplyView): void {
    if (this.data?.post?.status !== 'PUBLISHED') return
    if (!this.app.userId) {
      this.app.open(Page.Auth, { done: () => this.compose(reply) })
      return
    }
    if (this.editing && this.parent?.id === reply?.id) {
      this.collapseInput()
      return
    }
    const open = this.editing
    this.parent = reply
    this.input = this.drafts.get(reply?.id ?? '')?.text ?? ''
    this.editing = true
    this.focused = reply?.id ?? ''
    if (open) this.focusComposer()
  }

  private focusComposer(): void {
    this.getUIContext().postFrameCallback(new NextFrame((): void => {
      if (!this.disposed && this.editing) {
        try {
          this.getUIContext().getFocusController().requestFocus('commentInput')
        } catch (error) {
          // 页面已切走或输入框被收起。
          return
        }
        this.scroll(this.focused)
      }
    }))
  }

  private type(value: string): void {
    this.input = value
    const id = this.parent?.id ?? ''
    if (value.trim()) this.drafts.set(id, { text: value, root: this.parent?.rootReplyId ?? undefined })
    else this.drafts.delete(id)
  }

  private collapseInput(): void {
    if (!this.editing) return
    this.getUIContext().getFocusController().clearFocus()
    this.editing = false
    this.parent = undefined
    this.input = ''
  }

  private send(): void {
    const text = this.input.trim()
    const target = this.parent?.id
    if (!text || !this.editing || this.busy) return
    this.act(async () => {
      const saved = (await this.app.api.posts.createReply(this.route.id!, { content: text, parentReplyId: target })).data.data
      if (this.disposed) return
      this.drafts.delete(target ?? '')
      this.collapseInput()
      await this.changed(saved?.id)
    })
  }

  private async changed(focus: string = ''): Promise<void> {
    await this.load(this.page, focus, !!focus)
    if (!this.disposed && this.data?.post) {
      this.app.commentChange = { postId: this.route.id!, total: this.data.post.replyCount ?? 0 }
    }
  }

  private like(reply: ReplyView): void {
    this.app.signedIn(() => this.act(async () => {
      const api = this.app.api.posts
      if (reply.likedByCurrentUser) await api.unlikeReply(this.route.id!, reply.id!)
      else await api.likeReply(this.route.id!, reply.id!)
      this.threads = likeComment(this.threads, reply)
    }))
  }

  private pin(reply: ReplyView): void {
    this.act(async () => {
      const unpin = reply.id === this.data?.pinnedReply?.id
      if (unpin) await this.app.api.posts.unpinReply(this.route.id!)
      else await this.app.api.posts.pinReply(this.route.id!, reply.id!)
      await this.load(this.page, reply.id, true)
    })
  }

  private async removeReply(reply: ReplyView): Promise<void> {
    const label = reply.rootReplyId ? '回复' : '评论'
    if (!await confirmAction(this.getUIContext(), '删除' + label + '？',
      reply.childCount ? '这条评论和下方的回复将一并隐藏。' : '删除后，这条' + label + '将不再显示。',
      '确认删除', '取消', true)) return
    this.act(async () => {
      await this.app.api.posts.deleteReply(this.route.id!, reply.id!)
      if (this.disposed) return
      if (this.parent?.id === reply.id || this.parent?.rootReplyId === reply.id) this.collapseInput()
      this.drafts.forEach((draft: Draft, id: string) => {
        if (id === reply.id || draft.root === reply.id) this.drafts.delete(id)
      })
      await this.changed(reply.rootReplyId ?? undefined)
    })
  }

  private more(snapshot: Thread, page: number): void {
    const thread = this.threads.find((row: Thread) => row.root.id === snapshot.root.id)
    if (!thread) return
    this.act(async () => {
      const changed = page ? await children(this.app.api.posts, this.route.id!, thread, page) : collapsed(thread.root)
      if (!page && this.parent?.rootReplyId === thread.root.id &&
        !changed.children.some((item: ReplyView) => item.id === this.parent?.id)) this.collapseInput()
      this.threads = this.threads.map((item: Thread) => item.root.id === thread.root.id ? changed : item)
    })
  }

  @Builder
  overview() {
    Column({ space: 10 }) {
      Row({ space: 8 }) {
        Text('评论').fontSize(18).fontWeight(FontWeight.Bold).fontColor(Ink.text)
        Text(String(this.data?.post?.replyCount ?? 0)).fontSize(14).fontColor(Ink.muted)
        Blank()
        if (this.data?.post?.status === 'CLOSED' && this.app.userId === this.data?.post?.authorId) {
          Text('恢复评论').fontSize(14).fontColor(Ink.brand).height(33).onClick(() => this.close())
        }
      }.width('100%')
      if (this.loading) {
        LoadingProgress().width(25).height(25).color(Ink.brand)
      } else if (this.replyError) {
        Text(this.replyError + '，点击重试').fontColor(Ink.red).fontSize(14).height(40)
          .onClick(() => this.read(this.page, this.retryId))
      } else if (this.missing) {
        Text('这条评论已不可见').fontSize(14).fontColor(Ink.muted)
      } else if (!this.threads.length) {
        Text('还没有评论').fontSize(14).fontColor(Ink.muted).height(50)
      }
    }.padding({ left: 18, right: 18, top: 17, bottom: 6 }).width('100%')
      .alignItems(HorizontalAlign.Start).border({ width: { top: 7 }, color: Ink.faint })
  }

  @Builder
  entry(row: DiscussionRow) {
    if (row.reply && this.data?.post) {
      CommentRow({ app: this.app, post: this.data.post, reply: row.reply, pinned: row.reply.id === this.data.pinnedReply?.id,
        focused: this.focused === row.reply.id, busy: this.busy || this.loading,
        compose: () => this.compose(row.reply), like: () => this.like(row.reply!),
        pin: () => this.pin(row.reply!), remove: () => this.removeReply(row.reply!) })
    } else {
      Row({ space: 22 }) {
        if (row.kind === RowKind.Earlier) {
          Text('查看之前的回复').height(39).fontColor(Ink.brand).fontSize(13)
            .onClick(() => this.more(row.thread, row.thread.first - 1))
        } else {
          if (row.remaining) {
            Text('展开另外 ' + row.remaining + ' 条回复').height(39).fontColor(Ink.brand).fontSize(13)
              .onClick(() => this.more(row.thread, row.thread.last + 1))
          }
          if (row.thread.last) {
            Text('收起回复').height(39).fontColor(Ink.muted).fontSize(13).onClick(() => this.more(row.thread, 0))
          }
        }
      }.width('100%').padding({ left: 60, right: 18 }).enabled(!this.busy && !this.loading)
    }
  }

  @Builder
  replyPages() {
    Row({ space: 23 }) {
      Text('上一页').height(48).fontSize(14).fontColor(this.page > 1 ? Ink.brand : Ink.muted)
        .enabled(this.page > 1).onClick(() => this.read(this.page - 1))
      Text(this.page + ' / ' + this.pages).fontSize(14).fontColor(Ink.secondary)
      Text('下一页').height(48).fontSize(14).fontColor(this.page < this.pages ? Ink.brand : Ink.muted)
        .enabled(this.page < this.pages).onClick(() => this.read(this.page + 1))
    }.width('100%').justifyContent(FlexAlign.Center).enabled(!this.busy && !this.loading)
  }

  @Builder
  interactionBar() {
    Row({ space: 10 }) {
      if (this.data?.post?.status === 'PUBLISHED') {
        Row({ space: 7 }) {
          SymbolGlyph($r('sys.symbol.pencil_line')).fontSize(17).fontColor([Ink.secondary])
          Text(this.app.userId ? this.drafts.get('')?.text || '写下你的评论…' : '登录后评论')
            .fontSize(14).fontColor(Ink.secondary).maxLines(1).layoutWeight(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
        }.height(40).layoutWeight(1).backgroundColor(Ink.faint).borderRadius(22)
          .padding({ left: 14, right: 12 }).onClick(() => this.compose())
      } else {
        Text('作者已关闭评论').fontSize(14).fontColor(Ink.muted).layoutWeight(1)
      }
      PostActions({ app: this.app, postId: this.data?.post?.id ?? '', likes: this.data?.post?.likeCount ?? 0,
        replies: this.data?.post?.replyCount ?? 0, marks: this.data?.post?.markCount ?? 0,
        liked: !!this.data?.likedByCurrentUser, marked: !!this.data?.markedByCurrentUser, discuss: () => this.scroll() })
    }.width('100%').padding({ top: 9, bottom: 9, left: 16, right: 12 })
      .border({ width: { top: 0.6 }, color: Ink.line }).enabled(!this.busy)
      .visibility(this.editing ? Visibility.None : Visibility.Visible)
  }

  @Builder
  composer() {
    Column({ space: 4 }) {
      Row() {
        Text(this.parent ? '回复 @' + (this.parent.authorName || '同学') : '发表评论').fontSize(14)
          .fontColor(Ink.text).maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).layoutWeight(1)
        if (this.parent) {
          Text('改为评论').height(34).fontSize(14).fontColor(Ink.brand).margin({ right: 18 }).onClick(() => this.compose())
        }
        Text('收起').height(34).fontSize(14).fontColor(Ink.muted).onClick(() => this.collapseInput())
      }.width('100%')
      Row({ space: 10 }) {
        TextArea({ text: this.input, placeholder: this.parent ? '写下你的回复…' : '写下你的评论…' })
          .id('commentInput').onAppear(() => this.focusComposer()).layoutWeight(1).maxLength(2000).maxLines(5).fontSize(15).fontColor(Ink.text)
          .backgroundColor(Ink.faint).borderRadius(10).onChange((v: string) => this.type(v))
        Button('发送').height(40).fontSize(15)
          .backgroundColor(Ink.brand).fontColor(Ink.paper).enabled(!!this.input.trim()).onClick(() => this.send())
      }.width('100%').alignItems(VerticalAlign.Bottom)
    }.width('100%').padding({ top: 5, bottom: 11, left: 15, right: 15 })
      .border({ width: { top: 0.8 }, color: Ink.line }).enabled(!this.busy)
  }

  private rowKey(row: DiscussionRow): string {
    return this.revision + ':' + row.kind + ':' + row.thread.root.id + ':' + (row.reply ?
      row.reply.id + ':' + !!row.reply.likedByCurrentUser : row.thread.first + ':' + row.thread.last)
  }

  build() {
    Column() {
      if (!this.data?.post) {
        Header({ app: this.app, title: '帖子' })
        Notice({ skeleton: 'article', title: this.error, busy: !this.error, label: '重试',
          action: () => this.load(1, this.route.replyId, this.route.text === 'discussion' || !!this.route.replyId) })
          .layoutWeight(1)
      } else {
        PostHeader({ app: this.app, post: this.data.post, data: this.data, busy: this.busy,
          back: () => { if (!this.intercept()) this.app.back() }, edit: () => this.edit(),
          close: () => this.close(), remove: () => this.remove() })
        if (this.error) {
          Text(this.error + '，点击重试').width('100%').padding(12).fontColor(Ink.red).fontSize(14)
            .onClick(() => this.load(this.page))
        }
        List({ scroller: this.scroller }) {
          ListItem() {
            PostArticle({ app: this.app, post: this.data.post, data: this.data,
              edit: () => this.edit(), imageReady: () => this.imageReady() })
          }
          if (canInteract(this.data.post.status) || this.data.post.replyCount || this.missing || this.replyError) {
            ListItem() { this.overview() }
            ForEach(rows(this.threads), (row: DiscussionRow) => {
              ListItem() { this.entry(row) }
            }, (row: DiscussionRow) => this.rowKey(row))
            if (this.pages > 1) {
              ListItem() { this.replyPages() }
            }
          }
        }.width('100%').layoutWeight(1).onSizeChange((old: SizeOptions, next: SizeOptions) => {
          if (this.editing && old.height !== next.height) this.scroll(this.focused)
        })
        if (canInteract(this.data.post.status)) {
          this.interactionBar()
        }
        if (this.editing) {
          this.composer()
        }
      }
    }.width('100%').height('100%')
  }
}
