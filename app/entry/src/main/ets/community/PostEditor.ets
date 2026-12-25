import { FileView, PostView } from '../business/api'
import { Campus, Page, Route, issue } from '../business/Campus'
import { Attachments, readUploads } from '../ui/Attachments'
import { Chip, Header, Ink, NextFrame, Notice, confirmAction, toast } from '../ui/Common'
import { editable, postError, submission, topicError, topicText } from './posts'

@ComponentV2
export struct PostEditor {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Local loading: boolean = false
  @Local loadError: string = ''
  @Local saving: boolean = false
  @Local error: string = ''
  @Local title: string = ''
  @Local body: string = ''
  @Local tags: string[] = []
  @Local topic: string = ''
  @Local suggestions: string[] = []
  @Local paths: string[] = []
  @Local pictures: boolean = false
  @Local topics: boolean = false
  private saved: FileView[] = []
  private initial: string = ''
  private scroller: Scroller = new Scroller()

  aboutToAppear(): void {
    this.app.leaveChecks.set(this.route, () => this.intercept())
    this.load()
    this.loadTopics()
  }

  private async loadTopics(): Promise<void> {
    try {
      this.suggestions = (await this.app.api.posts.recommendedTags()).data.data ?? []
    } catch (error) {
      this.suggestions = []
    }
  }

  aboutToDisappear(): void {
    this.app.leaveChecks.delete(this.route)
  }

  private snapshot(): string {
    return JSON.stringify([this.title, this.body, this.tags, this.paths])
  }

  private intercept(): boolean {
    if (this.saving) return true
    if (!this.initial || (!this.topic.trim() && this.snapshot() === this.initial)) return false
    confirmAction(this.getUIContext(), '放弃编辑？', '离开后，本次编辑的内容将丢失。', '放弃编辑', '继续编辑', true)
      .then((ok: boolean) => { if (ok) this.app.back() })
    return true
  }

  private async load(): Promise<void> {
    this.loadError = ''
    if (this.route.id) {
      this.loading = true
      try {
        const detail = (await this.app.api.posts.getPostDetail(this.route.id)).data.data
        if (!detail?.post || !editable(detail.post, this.app.userId)) {
          this.loadError = '这篇帖子当前不可编辑'
          return
        }
        this.title = detail.post.title ?? ''
        this.body = detail.post.content ?? ''
        this.tags = detail.post.tags ?? []
        this.saved = detail.images ?? []
        this.paths = this.saved.map((file: FileView) => file.fileUrl ?? '').filter(Boolean)
        this.pictures = !!this.paths.length
      } catch (error) {
        this.loadError = issue(error as Error)
        return
      } finally {
        this.loading = false
      }
    }
    this.initial = this.snapshot()
  }

  private add(value: string, typed: boolean = false): boolean {
    const tag = topicText(value)
    this.error = topicError(this.tags, tag)
    if (this.error) {
      this.topics = true
      return false
    }
    if (tag && !this.tags.includes(tag)) this.tags = this.tags.concat([tag])
    if (typed) this.topic = ''
    return true
  }

  private async save(): Promise<void> {
    if (this.saving || !this.add(this.topic, true)) return
    this.error = postError(this.title, this.body)
    if (this.error) return
    this.saving = true
    const owner = this.app.userId
    const ui = this.getUIContext()
    ui.getFocusController().clearFocus()
    try {
      const form = submission(this.title, this.body, this.tags, this.saved, this.paths)
      const files = await readUploads(form.uploads)
      if (owner !== this.app.userId) return
      const api = this.app.api.posts
      const result: PostView | undefined = this.route.id ?
        (await api.updatePost(this.route.id, form.data, files)).data.data :
        (await api.createPostWithImages(form.data, files)).data.data
      if (owner !== this.app.userId) return
      if (!result?.id) {
        this.error = '请在“我的帖子”中核对发布结果'
        return
      }
      this.initial = this.snapshot()
      this.app.feedVersion++
      toast(ui, result.status === 'PENDING_REVIEW' ? '已提交审核' : this.route.id ? '已保存修改' : '帖子已发布')
      if (this.route.id) {
        this.app.back()
        this.route.done?.()
      } else {
        const next: Route = { id: result.id }
        this.app.paths.replacePath({ name: Page.Post, param: next })
      }
    } catch (error) {
      this.error = (error as Error).message || '保存失败，请稍后重试'
    } finally {
      this.saving = false
    }
  }

  private toggle(pictures: boolean): void {
    if (pictures) this.pictures = !this.pictures
    else this.topics = !this.topics
    this.getUIContext().getFocusController().clearFocus()
    this.getUIContext().postFrameCallback(new NextFrame((): void => this.scroller.scrollEdge(Edge.Bottom)))
  }

  @Builder
  topicSelector() {
    if (this.tags.length) {
      Flex({ wrap: FlexWrap.Wrap }) {
        ForEach(this.tags, (tag: string) => {
          Chip({ label: '#' + tag, active: true, close: true,
            action: () => { this.tags = this.tags.filter(s => s !== tag) } }).margin({ right: 8, bottom: 7 })
        }, (tag: string) => tag)
      }.width('100%')
    }
    if (this.topics) {
      Row({ space: 9 }) {
        TextInput({ text: this.topic, placeholder: '输入话题，回车添加' }).fontSize(15).fontColor(Ink.text)
          .height(43).maxLength(100).layoutWeight(1).backgroundColor(Ink.faint).borderRadius(10)
          .onChange((value: string) => { this.topic = value }).onSubmit(() => this.add(this.topic, true))
        Button('添加').height(40).fontSize(15).backgroundColor(Ink.soft).fontColor(Ink.brand)
          .enabled(!!this.topic.trim()).onClick(() => this.add(this.topic, true))
      }.width('100%')
      if (this.tags.length < 5) {
        Flex({ wrap: FlexWrap.Wrap }) {
          ForEach(this.suggestions.filter(tag => !this.tags.includes(tag)), (tag: string) => {
            Chip({ label: '#' + tag, action: () => this.add(tag) }).margin({ right: 8, bottom: 8 })
          }, (tag: string) => tag)
        }.width('100%')
      }
    }
  }

  @Builder
  postBar() {
    Row({ space: 17 }) {
      Row({ space: 5 }) {
        SymbolGlyph($r('sys.symbol.picture')).fontSize(18).fontColor([this.pictures ? Ink.brand : Ink.muted])
        Text('图片' + (this.paths.length ? ' ' + this.paths.length + '/9' : ''))
          .fontSize(14).fontColor(this.pictures ? Ink.brand : Ink.secondary)
      }.height(44).onClick(() => this.toggle(true))
      Text('# 话题' + (this.tags.length ? ' ' + this.tags.length + '/5' : ''))
        .fontSize(14).fontColor(this.topics ? Ink.brand : Ink.secondary).height(44).onClick(() => this.toggle(false))
      Blank()
      Button(this.saving ? '保存中' : this.route.id ? '保存修改' : '发布', { type: ButtonType.Normal })
        .height(40).fontSize(15).backgroundColor(Ink.brand).fontColor(Ink.paper).borderRadius(10)
        .onClick(() => this.save())
    }.width('100%').padding({ left: 17, right: 17, top: 8, bottom: 8 })
  }

  build() {
    Column() {
      Header({ title: this.route.id ? '编辑帖子' : '发布帖子', app: this.app, back: () => {
        if (!this.intercept()) this.app.back()
      } })
      Divider().color(Ink.line)
      if (this.loading || this.loadError) {
        Notice({ title: this.loadError, busy: this.loading, label: '重试', action: () => this.load() }).layoutWeight(1)
      } else {
        Scroll(this.scroller) {
          Column({ space: 12 }) {
            TextArea({ text: this.title, placeholder: '帖子标题' }).fontSize(20).fontWeight(FontWeight.Bold)
              .backgroundColor(Ink.paper).padding({ top: 12, bottom: 9 }).fontColor(Ink.text).placeholderColor(Ink.muted)
              .maxLength(100).maxLines(4).onChange((v: string) => { this.title = v.replace(/[\r\n]/g, '') })
            Divider().color(Ink.line)
            TextArea({ text: this.body, placeholder: '帖子正文' }).fontSize(16).lineHeight(26).fontColor(Ink.text)
              .placeholderColor(Ink.muted).backgroundColor(Ink.paper).padding({ top: 4, bottom: 12 })
              .maxLength(5000).maxLines(16).constraintSize({ minHeight: 200 })
              .onChange((v: string) => { this.body = v })
            if (this.pictures) {
              Attachments({ app: this.app, uris: this.paths, update: (values: string[]) => { this.paths = values },
                readSaved: async (uri: string) => (await this.app.api.posts.readImage1(this.route.id ?? 0,
                  this.saved.find((file: FileView) => file.fileUrl === uri)?.id ?? 0)).data })
            }
            this.topicSelector()
          }.padding({ left: 17, right: 17, top: 11, bottom: 13 }).width('100%').alignItems(HorizontalAlign.Start)
        }.layoutWeight(1).align(Alignment.Top).enabled(!this.saving)
        if (this.error) {
          Text(this.error).fontSize(14).fontColor(Ink.red).width('100%').padding(13)
        }
        Divider().color(Ink.line)
        this.postBar()
      }
    }.height('100%').width('100%').enabled(!this.saving)
  }
}
