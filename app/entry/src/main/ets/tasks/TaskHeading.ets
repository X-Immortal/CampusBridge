import { SaveTaskDraftRequest, TaskDetailView } from '../business/api'
import { reward } from '../business/format'
import { Ink } from '../ui/Common'

@ComponentV2
export struct TaskReward {
  @Param kind: string | null | undefined = undefined
  @Param amount: number | null | undefined = undefined

  build() {
    Text(reward(this.kind, this.amount)).fontWeight(FontWeight.Bold).maxFontScale(1.3)
      .fontSize(this.kind === 'ONLINE' ? 19 : 14)
      .fontColor(this.kind === 'ONLINE' ? Ink.brand : this.kind === 'FREE' ? Ink.green : Ink.gold)
  }
}

@ComponentV2
export struct TaskHeading {
  @Require @Param task: TaskDetailView | SaveTaskDraftRequest

  build() {
    Row({ space: 12 }) {
      Text(this.task.title).fontSize(20).lineHeight(29).fontWeight(FontWeight.Bold).fontColor(Ink.text)
        .layoutWeight(1).lineBreakStrategy(LineBreakStrategy.BALANCED).copyOption(CopyOptions.LocalDevice)
      TaskReward({ kind: this.task.rewardType, amount: this.task.rewardAmount }).margin({ top: 3 })
    }.alignItems(VerticalAlign.Top).width('100%')
  }
}

@ComponentV2
export struct TaskDeadlines {
  @Require @Param recruitment: string
  @Require @Param delivery: string

  @Builder
  deadline(icon: Resource, label: string, value: string) {
    Column({ space: 6 }) {
      Row({ space: 5 }) {
        SymbolGlyph(icon).fontSize(14).fontColor([Ink.muted])
        Text(label).fontSize(13).fontColor(Ink.secondary)
      }
      Text(value).fontSize(16).fontColor(Ink.text).fontWeight(FontWeight.Medium)
        .copyOption(CopyOptions.LocalDevice)
    }.alignItems(HorizontalAlign.Start).constraintSize({ minWidth: 132 }).flexGrow(1)
      .padding({ left: 14, right: 8, top: 12, bottom: 12 })
  }

  build() {
    Flex({ wrap: FlexWrap.Wrap }) {
      if (this.recruitment) {
        this.deadline($r('sys.symbol.clock'), '招募截止', this.recruitment)
      }
      if (this.delivery) {
        this.deadline($r('sys.symbol.flag'), '交付截止', this.delivery)
      }
    }.backgroundColor(Ink.faint).borderRadius(13).width('100%')
  }
}
