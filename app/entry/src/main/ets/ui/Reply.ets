import { EMarkdownMode, ETypingMode, Markdown, MarkdownController } from 'fluid-markdown'

@ComponentV2
export struct Reply {
  @Require @Param content: string
  @Param typing: boolean = false
  private controller: MarkdownController = new MarkdownController({ typingSpeed: 16, typingStep: 6 })
  @Local private live: boolean = false
  private ready: boolean = false
  private written: string = ''

  aboutToAppear(): void {
    this.live = this.typing
  }

  @Monitor('content', 'typing')
  updateText(): void {
    if (!this.ready) return
    if (!this.typing) {
      this.controller.typing.update(this.content, ETypingMode.End, false)
      this.ready = false
      return
    }
    if (this.content === this.written) return
    const append = this.written.length > 0 && this.content.startsWith(this.written)
    this.controller.typing.update(this.content,
      append ? ETypingMode.Append : ETypingMode.Begin, true)
    this.written = this.content
  }

  build() {
    if (this.live) {
      Markdown({ mode: EMarkdownMode.Typing, controller: this.controller, onMarkdownTypingReady: () => {
        this.ready = true
        this.written = ''
        this.updateText()
      } }).width('100%')
    } else {
      Markdown({ content: this.content, mode: EMarkdownMode.Normal }).width('100%')
    }
  }
}
