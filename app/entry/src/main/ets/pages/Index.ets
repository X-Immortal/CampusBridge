import { common } from '@kit.AbilityKit'
import { AGenUIContainer } from '@agenui/agenui'
import { EMarkdownMode, Markdown } from 'fluid-markdown'
import { ChatModel, Line } from '../ui/ChatModel'

@ComponentV2
struct MessageRow {
  @Require @Param line: Line

  build() {
    Column() {
      if (this.line.role === 'surface') {
        AGenUIContainer({ surfaceId: this.line.id, instanceId: this.line.instance }).width('100%')
      } else if (this.line.role === 'assistant') {
        Markdown({ content: this.line.content, mode: EMarkdownMode.Typing }).width('100%')
      } else {
        Text(this.line.content).padding(12).backgroundColor('#E5F5EF').borderRadius(14)
      }
    }.width('100%').alignItems(HorizontalAlign.End)
  }
}

@Entry
@ComponentV2
struct Index {
  private paths: NavPathStack = new NavPathStack()
  @Local chat: ChatModel = new ChatModel()
  @Local draft: string = ''

  aboutToAppear(): void {
    this.chat.open(this.getUIContext().getHostContext() as common.UIAbilityContext)
  }

  aboutToDisappear(): void {
    this.chat.close()
  }

  build() {
    Navigation(this.paths) {
      Column({ space: 12 }) {
        List({ space: 16 }) {
          ForEach(this.chat.lines, (line: Line) => {
            ListItem() {
              MessageRow({ line: line })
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
            .backgroundColor('#12594F')
            .onClick(() => {
              if (this.chat.busy) {
                this.chat.cancel()
              } else {
                this.chat.send(this.draft)
                this.draft = ''
              }
            })
        }
      }.padding(16).height('100%')
    }.title('校园互助 · 本地示例').titleMode(NavigationTitleMode.Mini)
  }
}
