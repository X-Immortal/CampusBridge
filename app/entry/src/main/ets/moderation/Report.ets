import { Campus, issue, Route } from '../business/Campus'
import { Action, confirmAction, Header, Ink, toast } from '../ui/Common'
import { ChoiceGroup } from '../ui/ChoiceGroup'
import { Field } from '../ui/Fields'
import { reasons, report, targetName } from './reporting'

@ComponentV2
export struct Report {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Local choice: number = -1
  @Local other: string = ''
  @Local description: string = ''
  @Local error: string = ''
  @Local busy: boolean = false

  aboutToAppear(): void {
    this.app.leaveChecks.set(this.route, () => this.intercept())
  }

  aboutToDisappear(): void {
    this.app.leaveChecks.delete(this.route)
  }

  private intercept(): boolean {
    if (this.busy) return true
    if (this.choice === -1 && !this.other && !this.description) return false
    confirmAction(this.getUIContext(), '放弃这次举报？', '已填写的内容将丢失。', '放弃举报', '继续填写', true)
      .then((ok: boolean) => { if (ok) this.app.back() })
    return true
  }

  private async submit(): Promise<void> {
    if (this.busy || !this.route.target || !this.route.id) return
    const data = report(this.route.target, this.route.id, this.choice, this.other, this.description)
    if (typeof data === 'string') {
      this.error = data
      return
    }
    const owner = this.app.userId
    this.busy = true
    this.error = ''
    try {
      await this.app.api.reports.submit(data)
      if (owner !== this.app.userId) return
      this.app.reportVersion++
      toast(this.getUIContext(), '举报已提交，可在“我的举报”中查看进度')
      this.app.back()
    } catch (error) {
      this.error = issue(error as Error)
    } finally {
      this.busy = false
    }
  }

  build() {
    Column() {
      Header({ app: this.app, title: '举报' + targetName(this.route.target),
        back: () => { if (!this.intercept()) this.app.back() } })
      Scroll() {
        Column({ space: 15 }) {
          if (this.route.text) {
            Text(this.route.text).fontSize(15).fontColor(Ink.secondary).lineHeight(23)
              .maxLines(3).textOverflow({ overflow: TextOverflow.Ellipsis })
              .backgroundColor(Ink.faint).padding(14).borderRadius(10).width('100%')
          }
          ChoiceGroup({ title: '举报原因', options: reasons, selected: this.choice,
            choose: (i: number) => { this.choice = i; this.error = '' } })
          if (this.choice === reasons.length - 1) {
            Field({ label: '其他原因', count: true, value: this.other, limit: 100, update: (v: string) => { this.other = v } })
          }
          Field({ label: '具体情况', value: this.description, limit: 1000, lines: 9, multiline: true,
            update: (v: string) => { this.description = v } })
          if (this.error) {
            Text(this.error).fontSize(14).fontColor(Ink.red)
          }
          Action({ label: '提交举报', busy: this.busy, action: () => this.submit() })
        }.padding(18).width('100%').enabled(!this.busy).alignItems(HorizontalAlign.Start)
      }.layoutWeight(1).align(Alignment.Top)
    }.width('100%').height('100%')
  }
}
