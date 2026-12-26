import { LengthMetrics } from '@kit.ArkUI'
import { AstServicePlugin, BaseEngine, EAstPlugin, EMarkdownMode, ENode, ETypingMode, IAstPluginParse,
  Image as Picture, ImageServicePlugin, IImageServiceResponse, Markdown, MarkdownController,
  Node as MarkdownNode } from 'fluid-markdown'
import { Ink } from './Common'

// 助手图片由原生组件按业务引用读取。Markdown 只排版替代文字，渲染引擎不下载资源。
class TextImages extends AstServicePlugin<IAstPluginParse> {
  readonly type: EAstPlugin = EAstPlugin.Parse
  readonly handler: IAstPluginParse = {
    didParse: result => this.substitute(result.program.document)
  }

  private substitute(parent: MarkdownNode): void {
    for (const child of parent.children) {
      if (child.type === ENode.Image) {
        const label = (child as Picture).alt || child.content || child.token?.content || '图片'
        parent.insert(new MarkdownNode({ type: ENode.Text, layout: child.layout, content: label }), child, true)
        parent.remove(child)
      } else this.substitute(child)
    }
  }
}

class NoImageRequests extends ImageServicePlugin {
  post = async (): Promise<IImageServiceResponse> => ({})
  load = (): undefined => undefined
}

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
    this.engine.image.add(new NoImageRequests())
    this.engine.ast.add(new TextImages())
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
