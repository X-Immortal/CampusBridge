import { TaskDetailView } from '../business/api'
import { reward } from '../business/format'
import { Ink } from '../ui/Common'

@ComponentV2
export struct TaskReward {
  @Param kind: string | undefined = undefined
  @Param amount: number | undefined = undefined

  build() {
    Text(reward(this.kind, this.amount)).fontWeight(FontWeight.Bold).maxFontScale(1.3)
      .fontSize(this.kind === 'ONLINE' ? 19 : 14)
      .fontColor(this.kind === 'ONLINE' ? Ink.brand : this.kind === 'FREE' ? Ink.green : Ink.gold)
  }
}

@ComponentV2
export struct TaskHeading {
  @Require @Param task: TaskDetailView

  build() {
    Row({ space: 12 }) {
      Text(this.task.title).fontSize(20).lineHeight(29).fontWeight(FontWeight.Bold).fontColor(Ink.text)
        .layoutWeight(1).lineBreakStrategy(LineBreakStrategy.BALANCED).copyOption(CopyOptions.LocalDevice)
      TaskReward({ kind: this.task.rewardType, amount: this.task.rewardAmount }).margin({ top: 3 })
    }.alignItems(VerticalAlign.Top).width('100%')
  }
}
