import { PointAccountView } from '../business/api'
import { Campus, issue, Page } from '../business/Campus'
import { Ink, toast } from '../ui/Common'

@ComponentV2
export struct Balance {
  @Require @Param app: Campus
  @Require @Param points: PointAccountView
  @Param compact: boolean = false
  @Event openFrozen: () => void = () => this.app.open(Page.Points, { index: 1 })
  @Local busy: boolean = false

  private async checkIn(): Promise<void> {
    if (this.busy || this.points.checkedInToday) return
    this.busy = true
    const owner = this.app.userId
    try {
      await this.app.api.points.checkIn()
      if (owner === this.app.userId) toast(this.getUIContext(), '签到成功，已领取 5 积分')
    } catch (error) {
      toast(this.getUIContext(), issue(error as Error))
    } finally {
      if (owner === this.app.userId) this.app.pointsVersion++
      this.busy = false
    }
  }

  build() {
    Row({ space: 8 }) {
      Column({ space: 5 }) {
        Text('可用积分').fontSize(13).fontColor(Ink.muted)
        Text(String(this.points.balance ?? 0)).fontSize(25).fontColor(Ink.brand).fontWeight(FontWeight.Bold)
          .maxLines(1).minFontSize('12vp').maxFontSize(25)
      }.alignItems(HorizontalAlign.Start).layoutWeight(1)
        .onClick(() => { if (this.compact) this.app.open(Page.Points) })
      Column({ space: 5 }) {
        Text('冻结积分').fontSize(13).fontColor(Ink.muted)
        Row({ space: 4 }) {
          Text(String(this.points.frozenBalance ?? 0)).fontSize(25).fontColor(Ink.text).fontWeight(FontWeight.Bold)
            .maxLines(1).minFontSize('12vp').maxFontSize(25).flexShrink(1)
          SymbolGlyph($r('sys.symbol.chevron_right')).fontSize('14vp').fontColor([Ink.muted])
        }
      }.alignItems(HorizontalAlign.Start).layoutWeight(1).accessibilityGroup(true)
        .accessibilityText('冻结 ' + (this.points.frozenBalance ?? 0) + ' 积分，查看冻结明细')
        .onClick(this.openFrozen)
      Button(this.points.checkedInToday ? '已签到' : this.compact ? '签到 +5' : '每日签到 +5', { type: ButtonType.Normal })
        .fontSize(14).maxFontScale(1.25).borderRadius(9).height(40).padding({ left: 10, right: 10 })
        .backgroundColor(this.points.checkedInToday ? Ink.paper : Ink.brand)
        .fontColor(this.points.checkedInToday ? Ink.brand : Ink.paper).opacity(1)
        .enabled(!this.busy && !this.points.checkedInToday).onClick(() => this.checkIn())
    }.width('100%').backgroundColor(Ink.soft).padding(16).borderRadius(14)
  }
}
