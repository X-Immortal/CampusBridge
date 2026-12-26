import { SaveTaskDraftRequest, TaskDetailView } from '../business/api'
import { moment, place } from '../business/format'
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
export struct TaskPlaces {
  @Require @Param task: TaskDetailView | SaveTaskDraftRequest

  @Builder
  stopPoint(label: string, location: string, color: string) {
    Row({ space: 10 }) {
      Text(label).width(21).height(21).textAlign(TextAlign.Center).fontSize(12).fontWeight(FontWeight.Bold)
        .fontColor(Ink.paper).backgroundColor(color).borderRadius(11).maxFontScale(1.2).margin({ top: 1 })
      Text(location).fontSize(15).lineHeight(23).fontColor(Ink.text).layoutWeight(1).copyOption(CopyOptions.LocalDevice)
    }.alignItems(VerticalAlign.Top).width('100%')
  }

  build() {
    if (this.task.category === 'ERRAND' && this.task.deliveryLocation) {
      Column({ space: 9 }) {
        this.stopPoint('取', [this.task.campus, this.task.location].filter(Boolean).join(' · '), Ink.green)
        this.stopPoint('送', this.task.deliveryLocation, Ink.brand)
      }.width('100%')
    } else if (place(this.task)) {
      Row({ space: 8 }) {
        SymbolGlyph($r('sys.symbol.mappin_and_rectangle')).fontSize(17).fontColor([Ink.brand]).accessibilityText('地点')
        Text(place(this.task)).fontSize(15).lineHeight(23).fontColor(Ink.text).layoutWeight(1)
          .copyOption(CopyOptions.LocalDevice)
      }.width('100%')
    }
  }
}

@ComponentV2
export struct Agreement {
  @Require @Param task: TaskDetailView

  build() {
    Column({ space: 17 }) {
      TaskPlaces({ task: this.task })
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
