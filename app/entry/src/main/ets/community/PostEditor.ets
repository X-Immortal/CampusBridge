import { FileView, PostView } from '../business/api'
import { Campus, Page, Route, issue } from '../business/Campus'
import { addPictures, PhotoStrip, readUploads } from '../ui/Attachments'
import { Chip, Header, Ink, NextFrame, Notice, confirmAction, toast } from '../ui/Common'
import { publicContentHint, WritingArea } from '../ui/Fields'
import { editable, postError, PostIssue, submission, topicError, topicText } from './posts'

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
  @Local picking: boolean = false
  @Local invalid: PostIssue | undefined = undefined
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
      if (this.topics) this.focus('topic')
      else this.topics = true
      return false
    }
    if (tag && !this.tags.includes(tag)) {
      this.tags = this.tags.concat([tag])
      this.getUIContext().postFrameCallback(new NextFrame((): void => this.scroller.scrollEdge(Edge.Bottom)))
    }
    if (typed) {
      this.topic = ''
      if (tag) {
        this.getUIContext().getFocusController().clearFocus()
        this.topics = false
      }
    }
    return true
  }

  private async save(): Promise<void> {
    if (this.saving || !this.add(this.topic, true)) return
    this.invalid = postError(this.title, this.body)
    if (this.invalid) {
      this.topics = false
      this.scroller.scrollEdge(Edge.Top)
      this.focus(this.invalid.field)
      return
    }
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

  private fieldId(field: string): string {
    return 'post-' + this.getUniqueId() + '-' + field
  }

  private focus(field: string): void {
    const ui = this.getUIContext()
    ui.postFrameCallback(new NextFrame((): void => {
      if (this.app.destination !== this.route || this.saving || this.picking || (field === 'topic' && !this.topics)) return
      ui.getFocusController().requestFocus(this.fieldId(field))
    }))
  }

  private async pictures(documents: boolean): Promise<void> {
    if (this.picking || this.paths.length >= 9) return
    this.picking = true
    const ui = this.getUIContext()
    ui.getFocusController().clearFocus()
    try {
      const paths = await addPictures(this.paths, 9, documents)
      if (paths === this.paths) return
      this.paths = paths
      ui.postFrameCallback(new NextFrame((): void => this.scroller.scrollEdge(Edge.Bottom)))
    } catch (error) {
      toast(ui, (error as Error).message || '选择图片失败')
    } finally {
      this.picking = false
    }
  }

  @Builder
  selectedTags() {
    if (this.tags.length) {
      Flex({ wrap: FlexWrap.Wrap }) {
        ForEach(this.tags, (tag: string) => {
          Chip({ label: '#' + tag, active: true, close: true,
            action: () => {
              this.tags = this.tags.filter(s => s !== tag)
              this.error = ''
            } }).margin({ right: 8, bottom: 7 })
        }, (tag: string) => tag)
      }.width('100%')
    }
  }

  @Computed
  get remaining(): string[] {
    return this.suggestions.filter(tag => !this.tags.includes(tag))
  }

  @Builder
  topicSelector() {
    if (this.topics) {
      Row({ space: 9 }) {
        TextInput({ text: this.topic, placeholder: '输入话题，最多 20 字' }).id(this.fieldId('topic'))
          .fontSize(15).fontColor(Ink.text).height(42).maxLength(100).layoutWeight(1)
          .backgroundColor(Ink.faint).borderRadius(21).enterKeyType(EnterKeyType.Done)
          .onAppear(() => this.focus('topic'))
          .onChange((value: string) => {
            this.topic = value
            this.error = ''
          })
          .onSubmit(() => this.add(this.topic, true))
        Button('添加').height(40).fontSize(15).backgroundColor(Ink.soft).fontColor(Ink.brand)
          .enabled(!!this.topic.trim()).onClick(() => this.add(this.topic, true))
      }.width('100%').padding({ left: 16, right: 16, top: 8, bottom: 8 })
    }
    if (this.tags.length < 5 && this.remaining.length) {
      Scroll() {
        Row({ space: 8 }) {
          ForEach(this.remaining, (tag: string) => {
            Chip({ label: '#' + tag, action: () => this.add(tag) })
          }, (tag: string) => tag)
        }.padding({ left: 16, right: 16, top: 4, bottom: 7 })
      }.scrollable(ScrollDirection.Horizontal).scrollBar(BarState.Off).align(Alignment.Start)
        .width('100%').accessibilityDescription('推荐话题')
    }
  }

  @Builder
  postBar() {
    Row({ space: 8 }) {
      Row({ space: 5 }) {
        SymbolGlyph($r('sys.symbol.picture')).fontSize(19).fontColor([Ink.secondary])
        Text('图片' + (this.paths.length ? ' ' + this.paths.length + '/9' : ''))
          .fontSize(14).fontColor(Ink.secondary).maxFontScale(1.2).maxLines(1).flexShrink(1)
      }.height(40).padding({ left: 9, right: 9 }).borderRadius(20).flexShrink(1).backgroundColor(Ink.faint)
        .accessibilityGroup(true).enabled(this.paths.length < 9).opacity(this.paths.length < 9 ? 1 : 0.6)
        .bindMenu([{ value: '从相册选择', action: () => this.pictures(false) },
          { value: '从文件选择', action: () => this.pictures(true) }])
      Row({ space: 5 }) {
        SymbolGlyph($r('sys.symbol.hash')).fontSize(17).fontColor([this.topics ? Ink.brand : Ink.secondary])
        Text('话题' + (this.tags.length ? ' ' + this.tags.length + '/5' : ''))
          .fontSize(14).fontColor(this.topics ? Ink.brand : Ink.secondary).maxFontScale(1.2).maxLines(1).flexShrink(1)
      }.height(40).padding({ left: 9, right: 9 }).borderRadius(20).flexShrink(1)
        .backgroundColor(this.topics ? Ink.soft : Ink.faint).accessibilityGroup(true).accessibilitySelected(this.topics)
        .onClick(() => {
          this.topics = !this.topics
          if (!this.topics) this.getUIContext().getFocusController().clearFocus()
        })
      Blank()
      Button(this.saving ? '保存中' : this.route.id ? '保存修改' : '发布')
        .height(42).constraintSize({ minWidth: 82 }).fontSize(15).fontWeight(FontWeight.Medium)
        .backgroundColor(Ink.brand).fontColor(Ink.paper).onClick(() => this.save())
    }.width('100%').padding({ left: 15, right: 15, top: 8, bottom: 9 })
  }

  build() {
    Column() {
      Header({ title: this.route.id ? '编辑帖子' : '发布帖子', help: publicContentHint, app: this.app, back: () => {
        if (!this.intercept()) this.app.back()
      } })
      Divider().color(Ink.line)
      if (this.loading || this.loadError) {
        Notice({ title: this.loadError, busy: this.loading, label: '重试', action: () => this.load() }).layoutWeight(1)
      } else {
        Scroll(this.scroller) {
          Column({ space: 12 }) {
            WritingArea({ editorId: this.fieldId('title'), nextField: this.fieldId('body'), value: this.title,
              placeholder: '给帖子起个标题', heading: true, limit: 100, update: (v: string) => {
                this.title = v
                if (this.invalid?.field === 'title') this.invalid = undefined
              } })
            if (this.invalid?.field === 'title') {
              Text(this.invalid.message).fontSize(14).fontColor(Ink.red)
            }
            if (this.invalid?.field === 'body') {
              Text(this.invalid.message).fontSize(14).fontColor(Ink.red)
            }
            WritingArea({ editorId: this.fieldId('body'), value: this.body, placeholder: '想和同学们分享什么？',
              limit: 5000, lines: 16, minimum: this.paths.length || this.tags.length ? 76 : 200, update: (v: string) => {
                this.body = v
                if (this.invalid?.field === 'body') this.invalid = undefined
              } })
            if (this.paths.length) {
              PhotoStrip({ app: this.app, uris: this.paths, update: (values: string[]) => { this.paths = values },
                readSaved: async (uri: string) => (await this.app.api.posts.readImage1(this.route.id ?? '',
                  this.saved.find((file: FileView) => file.fileUrl === uri)?.id ?? '')).data })
            }
            this.selectedTags()
          }.padding({ left: 17, right: 17, top: 11, bottom: 13 }).width('100%').alignItems(HorizontalAlign.Start)
        }.layoutWeight(1).align(Alignment.Top).scrollBar(BarState.Off)
        if (this.error) {
          Text(this.error).fontSize(14).fontColor(Ink.red).width('100%').padding(13)
        }
        this.topicSelector()
        Divider().color(Ink.line)
        this.postBar()
      }
    }.height('100%').width('100%').enabled(!this.saving && !this.picking)
  }
}
