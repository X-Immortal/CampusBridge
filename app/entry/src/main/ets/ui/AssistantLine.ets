import { Page } from '../business/Campus'
import { Board } from '../tasks/records'
import { Attachment, DisplayBlock } from '../agent/context'
import { QuestionPanel } from '../agent/QuestionPanel'
import { AGenUIContainer } from '@agenui/agenui'
import { Ink, NextFrame } from './Common'
import { ChatModel, Line } from './ChatModel'
import { Reply } from './Reply'

@ComponentV2
export struct AssistantLine {
  @Require @Param item: Line
  @Param chat: ChatModel | undefined = undefined
  @Param typing: boolean = false
  @Event locate: (questionId: string) => void = () => {}

  private preview(position: number): void {
    const images: string[] = []
    let index = 0
    this.item.blocks.forEach((block: DisplayBlock, i: number) => {
      if (i === position) index = images.length
      if (block.image) images.push(block.image)
    })
    if (images.length) this.chat?.app?.open(Page.Images, { images, index })
  }

  private openRecords(): void {
    const records = this.item.result?.records
    const app = this.chat?.app
    if (records === 'posts') app?.open(Page.Posts)
    else if (records === 'drafts') app?.open(Page.Drafts)
    else if (records) app?.open(Page.Records, { index: records === 'published' ? Board.Published :
      records === 'applications' ? Board.Applications : Board.Accepted })
  }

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
      } else if (this.item.question && this.chat) {
        QuestionPanel({ item: this.item, card: this.item.question, chat: this.chat })
      } else if (this.item.role === 'record') {
        Row({ space: 6 }) {
          Text(this.item.content).fontSize(14).lineHeight(21).layoutWeight(1)
            .fontColor(this.item.result?.failed ? Ink.gold : Ink.secondary)
          if (this.item.result?.read) {
            Button('查看原图').backgroundColor(Ink.soft).fontColor(Ink.brand).fontSize(14)
              .onClick(() => this.chat?.app?.open(Page.Images, { read: this.item.result?.read }))
          } else if (this.item.result?.records) {
            Button('查看记录').backgroundColor(Ink.soft).fontColor(Ink.brand).fontSize(14)
              .onClick(() => this.openRecords())
          } else if (this.item.result?.taskId || this.item.result?.postId || this.item.result?.draftId) {
            Button(this.item.result?.taskId ? '查看任务' : this.item.result?.draftId ? '查看草稿' : '查看帖子')
              .backgroundColor(Ink.soft).fontColor(Ink.brand).fontSize(14).onClick(() => {
                const result = this.item.result
                if (result?.taskId) this.chat?.app?.open(Page.Task, { id: result.taskId })
                else if (result?.postId) this.chat?.app?.open(Page.Post, { id: result.postId })
                else if (result?.draftId) this.chat?.app?.open(Page.TaskEdit, { id: result.draftId, text: 'draft' })
              })
          }
        }.width('100%')
      } else {
        Column({ space: 7 }) {
          if (this.item.questionId) {
            Text('查看原问题').fontSize(14).fontColor(Ink.brand).onClick(() => this.locate(this.item.questionId))
          }
          ForEach(this.item.references, (ref: Attachment) => {
            Text(ref.label).fontSize(14).fontColor(Ink.brand).onClick(() => this.chat?.view(ref.reference))
          })
          ForEach(this.item.blocks, (block: DisplayBlock, index: number) => {
            if (block.image) {
              Image(block.image).width(180).height(152).borderRadius(10).objectFit(ImageFit.Contain)
                .onClick(() => this.preview(index))
            } else {
              Text(block.text).fontSize(16).lineHeight(24).fontColor(Ink.text).copyOption(CopyOptions.InApp)
            }
          }, (_block: DisplayBlock, index: number) => String(index))
        }.alignItems(HorizontalAlign.Start)
          .padding({ left: 14, right: 14, top: 10, bottom: 10 }).constraintSize({ maxWidth: '88%' })
          .backgroundColor(Ink.soft).borderRadius({ topLeft: 16, topRight: 5, bottomLeft: 16, bottomRight: 16 })
      }
    }.width('100%').alignItems(this.item.role === 'user' ? HorizontalAlign.End : HorizontalAlign.Start)
  }
}
