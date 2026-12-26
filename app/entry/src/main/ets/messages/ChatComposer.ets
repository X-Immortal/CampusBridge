import { image } from '@kit.ImageKit'
import { KeyCode } from '@kit.InputKit'
import { Campus, issue, Page, Route } from '../business/Campus'
import { MessageContext, MessageView } from '../business/api'
import { UploadFile } from '../business/multipart'
import { decodePhoto } from '../ui/Attachments'
import { confirmAction, IconButton, Ink, MenuRow, SectionTitle, toast } from '../ui/Common'
import { droppedPhoto, inputTypes, pastePhoto, pickPhoto, pictureTypes, textTypes } from './ChatImage'
import { deliver } from './thread'

@ComponentV2
export struct ChatComposer {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Require @Param conversationId: number
  @Param blocked: boolean = false
  @Param choosingReport: boolean = false
  @Event exitReport: () => void = () => {}
  @Param quote: MessageContext | undefined = undefined
  @Param title: string | undefined = undefined
  @Event clearQuote: () => void = () => {}
  @Event sent: (message: MessageView) => void = () => {}
  @Local input: string = ''
  @Local photo: image.PixelMap | undefined = undefined
  @Local menu: boolean = false
  @Local sending: boolean = false
  @Local selecting: boolean = false

  private get busy(): boolean {
    return this.sending || this.selecting
  }
  private file?: UploadFile
  private typing: boolean = false
  private timer: number = -1
  private previewing: boolean = false
  private checking: boolean = false
  private disposed: boolean = false

  aboutToAppear(): void {
    this.disposed = false
    this.input = this.app.drafts.get(this.conversationId) ?? ''
    this.app.leaveChecks.set(this.route, (proceed?: () => void) => this.intercept(proceed))
  }

  aboutToDisappear(): void {
    this.disposed = true
    this.finishTyping()
    this.app.leaveChecks.delete(this.route)
  }

  private intercept(proceed?: () => void): boolean {
    if (this.busy || this.checking) return true
    if (this.choosingReport && !proceed) {
      this.exitReport()
      return true
    }
    if (!this.photo) return false
    this.checking = true
    confirmAction(this.getUIContext(), '离开会话？', '图片尚未发送，离开后只保留文字草稿。', '离开', '继续编辑', true)
      .then((leave: boolean) => {
        this.checking = false
        if (leave && !this.disposed && this.app.destination === this.route) {
          if (proceed) proceed()
          else this.app.back()
        }
      })
    return true
  }

  @Monitor('app.destination', 'app.foreground', 'blocked', 'app.live.connected')
  visible(): void {
    if (this.app.destination !== this.route || !this.app.foreground || this.blocked || !this.app.live.connected) {
      this.finishTyping()
    } else {
      this.input = this.app.drafts.get(this.conversationId) ?? ''
    }
  }

  private finishTyping(): void {
    clearTimeout(this.timer)
    if (this.typing) this.app.live.signal(this.conversationId, false)
    this.typing = false
  }

  private type(value: string): void {
    this.input = value
    if (value) this.app.drafts.set(this.conversationId, value)
    else this.app.drafts.delete(this.conversationId)
    if (!value.trim()) {
      this.finishTyping()
      return
    }
    if (!this.typing && this.app.live.connected) {
      this.app.live.signal(this.conversationId, true)
      this.typing = true
    }
    clearTimeout(this.timer)
    this.timer = setTimeout(() => this.finishTyping(), 1800)
  }

  private async attach(read: () => Promise<UploadFile | undefined>): Promise<void> {
    this.menu = false
    if (this.photo || this.busy || this.blocked) return
    this.selecting = true
    try {
      const file = await read()
      if (!file || this.disposed) return
      const preview = await decodePhoto(file.bytes, 256)
      if (this.disposed || this.blocked) return
      this.file = file
      this.photo = preview
    } catch (error) {
      if (!this.disposed) toast(this.getUIContext(), error instanceof Error ? error.message : '无法读取图片，请重新选择')
    } finally {
      this.selecting = false
    }
  }

  private remove(): void {
    this.photo = undefined
    this.file = undefined
  }

  private canSend(): boolean {
    return !this.busy && !this.blocked && (!!this.photo || !!this.input.trim())
  }

  private async send(): Promise<void> {
    if (!this.canSend()) return
    const owner = this.app.userId
    const content = this.input
    this.finishTyping()
    this.sending = true
    try {
      await deliver(this.app.api.chat, this.conversationId, content, this.file, this.title === '' ? undefined : this.quote,
        (message: MessageView, image: boolean): boolean => {
          if (this.disposed || this.app.userId !== owner) return false
          if (image) this.remove()
          else if (this.input === content) this.type('')
          this.clearQuote()
          this.sent(message)
          return true
        })
    } catch (error) {
      if (!this.disposed) toast(this.getUIContext(), issue(error as Error))
    } finally {
      this.sending = false
    }
  }

  private sourceLabel(): string {
    const name = this.quote?.type === 'POST' ? '帖子' : '任务'
    return this.title === '' ? name + '暂时无法引用，只会发送你的消息。' : this.title || '引用' + name
  }

  private preview(): void {
    const file = this.file
    if (file) this.app.open(Page.Images, { read: async (): Promise<ArrayBuffer> => file.bytes })
  }

  @Builder
  sources() {
    Column() {
      SectionTitle({ title: '添加图片' })
      MenuRow({ title: '相册', icon: $r('sys.symbol.picture'), action: () => this.attach(() => pickPhoto(false)) })
      Divider().color(Ink.line)
      MenuRow({ title: '文件', icon: $r('sys.symbol.folder'), action: () => this.attach(() => pickPhoto(true)) })
      Divider().color(Ink.line).margin({ bottom: 12 })
      PasteButton({ icon: PasteIconStyle.LINES, text: PasteDescription.PASTE, buttonType: ButtonType.Normal })
        .width('100%').height(44).fontSize(16).fontColor(Ink.text).iconColor(Ink.text)
        .backgroundColor(Ink.faint).borderRadius(10)
        .onClick((_e: ClickEvent, result: PasteButtonOnClickResult) => {
          if (result === PasteButtonOnClickResult.SUCCESS) this.attach(pastePhoto)
          else toast(this.getUIContext(), '未能粘贴图片，请重试或从相册选择')
        })
    }.width('100%').padding({ left: 18, right: 18, top: 10, bottom: 22 })
  }

  build() {
    Column() {
      if (this.choosingReport) {
        Row({ space: 8 }) {
          Text('点消息左侧的旗标举报').fontColor(Ink.secondary).fontSize(15).layoutWeight(1)
          Button('取消').height(40).fontSize(15).backgroundColor(Ink.soft).fontColor(Ink.brand).onClick(this.exitReport)
        }.width('100%').padding({ left: 11 })
      } else if (this.blocked) {
        Text('你已将对方拉黑，解除拉黑后可继续沟通').fontColor(Ink.muted).fontSize(14).padding(14)
      } else {
        if (this.quote) {
          Row({ space: 6 }) {
            SymbolGlyph(this.quote.type === 'POST' ? $r('sys.symbol.doc_text') : $r('sys.symbol.doc'))
              .fontSize(16).fontColor([Ink.brand])
            Text(this.sourceLabel()).fontColor(this.title === '' ? Ink.gold : Ink.brand).fontSize(13).maxLines(2)
              .textOverflow({ overflow: TextOverflow.Ellipsis }).layoutWeight(1)
            IconButton({ icon: $r('sys.symbol.xmark'), diameter: 13, label: '取消引用', tint: Ink.muted, action: this.clearQuote })
              .enabled(!this.busy)
          }.padding({ left: 12 }).width('100%')
        }
        if (this.photo) {
          Row() {
            Image(this.photo).width(74).height(74).borderRadius(9).objectFit(ImageFit.Contain).backgroundColor(Ink.faint)
              .accessibilityText('预览待发送图片').onClick(() => this.preview())
            IconButton({ icon: $r('sys.symbol.xmark'), diameter: 15, label: '移除图片', tint: Ink.muted, action: () => this.remove() })
          }.enabled(!this.busy).alignItems(VerticalAlign.Top).width('100%').padding({ left: 10, top: 6, bottom: 6 })
        }
        Row({ space: 4 }) {
          Stack() {
            SymbolGlyph($r('sys.symbol.picture')).fontSize(22).fontColor([Ink.secondary])
          }.width(42).height(44).accessibilityText('选择图片').enabled(!this.busy && !this.photo)
            .onClick(() => { this.menu = true })
          TextArea({ text: this.input, placeholder: '发消息…' }).layoutWeight(1).maxLength(2000).maxLines(5)
            .fontSize(16).fontColor(Ink.text).backgroundColor(Ink.faint).borderRadius(19)
            .padding({ top: 10, bottom: 10, left: 14, right: 14 }).margin({ right: 5 })
            .onChange((v: string, preview: PreviewText) => {
              this.previewing = !!preview?.value
              this.type(v)
            }).onBlur(() => this.finishTyping())
            .allowDrop(this.busy || this.photo ? textTypes : inputTypes)
            .onDrop((event: DragEvent) => this.attach(() => droppedPhoto(event)))
            .onKeyPreIme((event: KeyEvent): boolean => {
              if (event.type !== KeyType.Down || event.keyCode !== KeyCode.KEYCODE_ENTER ||
                this.previewing || event.getModifierKeyState?.(['Shift'])) return false
              this.send()
              return true
            })
          Button(this.sending ? '发送中' : '发送').fontSize(15).height(39)
            .fontColor(Ink.paper).backgroundColor(Ink.brand).enabled(this.canSend()).onClick(() => this.send())
        }.width('100%')
      }
    }.width('100%').alignItems(HorizontalAlign.Start).backgroundColor(Ink.paper)
      .padding({ top: 8, bottom: 9, left: 5, right: 13 })
      .bindSheet($$this.menu, this.sources(), { height: SheetSize.FIT_CONTENT, backgroundColor: Ink.paper })
      .allowDrop(this.choosingReport || this.blocked || this.busy || this.photo ? [] : pictureTypes)
      .onDrop((event: DragEvent) => this.attach(() => droppedPhoto(event)))
  }
}
