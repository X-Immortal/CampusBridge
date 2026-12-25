import { TaskDetailView } from '../business/api'
import { clock, moment, place } from '../business/format'
import { Ink } from '../ui/Common'

@ComponentV2
export struct Standard {
  @Require @Param task: TaskDetailView
  @Param showDeadline: boolean = false

  build() {
    Column({ space: 8 }) {
      Row({ space: 6 }) {
        SymbolGlyph($r('sys.symbol.checkmark_circle')).fontSize(15).fontColor([Ink.brand])
        Text('验收要求').fontSize(15).fontColor(Ink.text).fontWeight(FontWeight.Bold)
      }
      Text(this.task.completionStandard).fontSize(15).fontColor(Ink.secondary).lineHeight(24)
        .copyOption(CopyOptions.LocalDevice)
      if (this.task.requiresProof) {
        Text('建议交付时附图').fontColor(Ink.muted).fontSize(14)
      }
      if (this.showDeadline && this.task.deliveryDeadline) {
        Text('约定 ' + moment(this.task.deliveryDeadline) + ' 前交付').fontSize(14).fontColor(Ink.muted)
      }
    }.width('100%').alignItems(HorizontalAlign.Start).padding(14).backgroundColor(Ink.faint).borderRadius(11)
  }
}

@ComponentV2
export struct Agreement {
  @Require @Param task: TaskDetailView
  @Param deadline: boolean = true
  @Param history: boolean = false

  @Builder
  detail(icon: Resource, label: string, value: string) {
    Column({ space: 5 }) {
      Row({ space: 5 }) {
        SymbolGlyph(icon).fontSize(14).fontColor([Ink.muted])
        Text(label).fontSize(13).fontColor(Ink.muted).fontWeight(FontWeight.Medium)
      }
      Text(value).fontSize(15).fontWeight(FontWeight.Medium).lineHeight(23).fontColor(Ink.text)
        .copyOption(CopyOptions.LocalDevice)
    }.alignItems(HorizontalAlign.Start)
  }

  build() {
    Column({ space: 17 }) {
      Row({ space: 12 }) {
        Column() {
          if (place(this.task)) {
            this.detail($r('sys.symbol.mappin_and_rectangle'), this.task.deliveryLocation ? '路线' : '地点', place(this.task))
          }
        }.alignItems(HorizontalAlign.Start).layoutWeight(1)
        if (this.deadline && this.task.deliveryDeadline) {
          this.detail($r('sys.symbol.clock'), '交付截止',
            this.history ? clock(this.task.deliveryDeadline) : moment(this.task.deliveryDeadline) + ' 前')
        }
      }.width('100%').alignItems(VerticalAlign.Top)
      Text(this.task.description).fontSize(16).lineHeight(27).fontColor(Ink.text).copyOption(CopyOptions.LocalDevice)
      if (this.task.routeHint && (this.task.myRole === 'REQUESTER' ||
        (this.task.myRole === 'PROVIDER' && this.task.providerId && this.task.status !== 'CANCELLED'))) {
        Column({ space: 6 }) {
          Text('任务备注').fontSize(15).fontWeight(FontWeight.Bold).fontColor(Ink.text)
          Text(this.task.routeHint).fontSize(15).lineHeight(23).fontColor(Ink.secondary)
            .copyOption(CopyOptions.LocalDevice)
        }.width('100%').alignItems(HorizontalAlign.Start)
      }
      Standard({ task: this.task })
    }.width('100%').alignItems(HorizontalAlign.Start)
  }
}
