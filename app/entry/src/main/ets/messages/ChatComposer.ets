import { KeyCode } from '@kit.InputKit'
import { Campus, issue, Page, Route } from '../business/Campus'
import { MessageContext, MessageView } from '../business/api'
import { UploadFile } from '../business/multipart'
import { choosePictures, readUploads } from '../ui/Attachments'
import { confirmAction, IconButton, Ink, toast } from '../ui/Common'
import { deliver } from './thread'

@ComponentV2
export struct ChatComposer {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Require @Param conversationId: number
  @Param blocked: boolean = false
  @Param quote: MessageContext | undefined = undefined
  @Param title: string | undefined = undefined
  @Event clearQuote: () => void = () => {}
  @Event sent: (message: MessageView) => void = () => {}
  @Local input: string = ''
  @Local uri: string = ''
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
    if (!this.uri) return false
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

  private async attach(documents: boolean): Promise<void> {
    if (this.uri || this.busy) return
    this.selecting = true
    try {
      const uris = await choosePictures(documents, 1)
      if (!uris?.length || this.disposed) return
      this.file = (await readUploads(uris))[0]
      this.uri = uris[0]
    } catch (error) {
      if (!this.disposed) toast(this.getUIContext(), (error as Error).message || '选择图片失败')
    } finally {
      this.selecting = false
    }
  }

  private remove(): void {
    this.uri = ''
    this.file = undefined
  }

  private canSend(): boolean {
    return !this.busy && !this.blocked && (!!this.uri || !!this.input.trim())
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

  build() {
    Column() {
      if (this.blocked) {
        Text('你已将对方拉黑，解除拉黑后可继续沟通').fontColor(Ink.muted).fontSize(14).padding(14)
      } else {
        if (this.quote) {
          Row() {
            Text(this.sourceLabel()).fontColor(this.title === '' ? Ink.gold : Ink.brand).fontSize(13).maxLines(2)
              .textOverflow({ overflow: TextOverflow.Ellipsis }).flexShrink(1)
            IconButton({ icon: $r('sys.symbol.xmark'), diameter: 13, label: '取消引用', tint: Ink.muted, action: this.clearQuote })
              .enabled(!this.busy)
          }.padding({ left: 10 }).width('100%')
        }
        if (this.uri) {
          Row() {
            Image(this.uri).width(74).height(74).borderRadius(9).objectFit(ImageFit.Cover)
              .onClick(() => this.app.open(Page.Images, { images: [this.uri] }))
            IconButton({ icon: $r('sys.symbol.xmark'), diameter: 15, label: '移除图片', tint: Ink.muted, action: () => this.remove() })
          }.enabled(!this.busy).alignItems(VerticalAlign.Top).width('100%').padding({ left: 10, top: 6, bottom: 6 })
        }
        Row({ space: 4 }) {
          Stack() {
            SymbolGlyph($r('sys.symbol.picture')).fontSize(22).fontColor([Ink.secondary])
          }.width(42).height(44).accessibilityText('选择图片').enabled(!this.busy && !this.uri)
            .bindMenu([{ value: '相册', action: () => this.attach(false) }, { value: '文件', action: () => this.attach(true) }])
          TextArea({ text: this.input, placeholder: '发消息…' }).layoutWeight(1).maxLength(2000).maxLines(5)
            .fontSize(16).fontColor(Ink.text).backgroundColor(Ink.paper).borderRadius(8)
            .padding({ top: 10, bottom: 10, left: 4, right: 4 })
            .onChange((v: string, preview: PreviewText) => {
              this.previewing = !!preview?.value
              this.type(v)
            }).onBlur(() => this.finishTyping())
            .onKeyPreIme((event: KeyEvent): boolean => {
              if (event.type !== KeyType.Down || event.keyCode !== KeyCode.KEYCODE_ENTER ||
                this.previewing || event.getModifierKeyState?.(['Shift'])) return false
              this.send()
              return true
            })
          Button(this.sending ? '发送中' : '发送', { type: ButtonType.Normal }).fontSize(15).height(37).borderRadius(9)
            .fontColor(Ink.paper).backgroundColor(Ink.brand).enabled(this.canSend()).onClick(() => this.send())
        }.width('100%')
      }
    }.width('100%').alignItems(HorizontalAlign.Start).backgroundColor(Ink.paper)
      .padding({ top: 5, bottom: 7, left: 6, right: 14 })
  }
}
