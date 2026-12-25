import { Header, Ink } from '../ui/Common'
import { Campus } from '../business/Campus'
import { common } from '@kit.AbilityKit'
import { AGenUIContainer } from '@agenui/agenui'
import { Reply } from '../ui/Reply'
import { ChatModel, Line } from '../ui/ChatModel'

@ComponentV2
struct MessageRow {
  @Require @Param line: Line
  @Param typing: boolean = false

  build() {
    Column() {
      if (this.line.role === 'surface') {
        AGenUIContainer({ surfaceId: this.line.id, instanceId: this.line.instance }).width('100%')
          .constraintSize({ minHeight: 1 })
      } else if (this.line.role === 'assistant') {
        Reply({ content: this.line.content, typing: this.typing })
      } else {
        Text(this.line.content).padding(12).backgroundColor(Ink.soft).borderRadius(14)
      }
    }.width('100%').alignItems(HorizontalAlign.End)
  }
}

@ComponentV2
export struct Sample {
  @Require @Param app: Campus
  @Local chat: ChatModel = new ChatModel()
  @Local draft: string = ''

  aboutToAppear(): void {
    this.chat.open(this.getUIContext().getHostContext() as common.UIAbilityContext)
  }

  aboutToDisappear(): void {
    this.chat.close()
  }

  build() {
    Column() {
      Header({ app: this.app, title: '校园互助 · 本地示例' })
      Column({ space: 12 }) {
        List({ space: 16 }) {
          ForEach(this.chat.lines, (line: Line) => {
            ListItem() {
              MessageRow({ line: line, typing: line.id === this.chat.streaming })
            }
          }, (line: Line) => line.id)
        }.layoutWeight(1).width('100%')
        if (this.chat.notice) {
          Text(this.chat.notice).fontColor('#9D352B')
        }
        Row({ space: 8 }) {
          TextInput({ text: this.draft, placeholder: '输入示例消息' })
            .onChange((value: string) => { this.draft = value })
            .layoutWeight(1)
          Button(this.chat.busy ? '停止' : '发送')
            .backgroundColor(Ink.brand)
            .onClick(() => {
              if (this.chat.busy) {
                this.chat.cancel()
              } else {
                this.chat.send(this.draft)
                this.draft = ''
              }
            })
        }
      }.padding(16).layoutWeight(1)
    }.height('100%')
  }
}
