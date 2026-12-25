import { AGenUIContainer } from '@agenui/agenui'
import { Ink, NextFrame } from './Common'
import { Line } from './ChatModel'
import { Reply } from './Reply'

@ComponentV2
export struct AssistantLine {
  @Require @Param item: Line
  @Param typing: boolean = false

  build() {
    Column() {
      if (this.item.role === 'surface') {
        if (this.item.ready) {
          AGenUIContainer({ surfaceId: this.item.id, instanceId: this.item.instance }).width('100%')
            .height(this.item.height || undefined).constraintSize({ minHeight: 1 })
            .onSizeChange((_old, next) => {
              const line = this.item
              if (next.width && line.attach) this.getUIContext().postFrameCallback(new NextFrame(() => line.attach?.()))
            })
        } else {
          LoadingProgress().width(24).height(24).color(Ink.brand)
        }
      } else if (this.item.role === 'assistant') {
        Reply({ content: this.item.content, typing: this.typing })
      } else {
        Text(this.item.content).fontSize(16).lineHeight(24).fontColor(Ink.text).copyOption(CopyOptions.InApp)
          .padding({ left: 14, right: 14, top: 10, bottom: 10 }).constraintSize({ maxWidth: '88%' })
          .backgroundColor(Ink.soft).borderRadius({ topLeft: 16, topRight: 5, bottomLeft: 16, bottomRight: 16 })
      }
    }.width('100%').alignItems(this.item.role === 'user' ? HorizontalAlign.End : HorizontalAlign.Start)
  }
}
