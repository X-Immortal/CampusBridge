import { LengthMetrics } from '@kit.ArkUI'
import { BaseEngine, EMarkdownMode, ETypingMode, Markdown, MarkdownController } from 'fluid-markdown'
import { Ink } from './Common'

@ComponentV2
export struct Reply {
  @Require @Param content: string
  @Param typing: boolean = false
  private engine: BaseEngine = new BaseEngine()
  private controller: MarkdownController = new MarkdownController({ typingSpeed: 16, typingStep: 6 })
  @Local private live: boolean = false
  private ready: boolean = false
  private written: string = ''

  aboutToAppear(): void {
    this.live = this.typing
    const body = this.engine.theme.theme.document
    if (body) {
      body.font = { fontColor: Ink.text, fontSize: LengthMetrics.fp(16) }
      body.lineHeight = { height: LengthMetrics.fp(25) }
    }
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
      Markdown({ engine: this.engine, mode: EMarkdownMode.Typing, controller: this.controller, onMarkdownTypingReady: () => {
        this.ready = true
        this.written = ''
        this.updateText()
      } }).width('100%')
    } else {
      Markdown({ engine: this.engine, content: this.content, mode: EMarkdownMode.Normal }).width('100%')
    }
  }
}
