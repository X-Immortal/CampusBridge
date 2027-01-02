import { MyReport, ReportDecisionView } from '../business/api'
import { Campus, issue, Page, Route } from '../business/Campus'
import { clock } from '../business/format'
import { Header, Ink, Notice, Sections } from '../ui/Common'
import { Rows, Tail } from '../ui/Rows'
import { source, statuses, statusLabel, targetName, verdict } from './reporting'

@ComponentV2
export struct Decision {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Param inline: boolean = false
  @Local result: ReportDecisionView | undefined = undefined
  @Local error: string = ''
  @Local busy: boolean = false

  aboutToAppear(): void {
    this.load()
  }

  private async load(): Promise<void> {
    if (this.busy) return
    this.error = ''
    this.busy = true
    try {
      this.result = (await this.app.api.reports.result(this.route.id!)).data.data
    } catch (error) {
      this.error = issue(error as Error)
    } finally {
      this.busy = false
    }
  }

  @Builder
  details() {
    Column({ space: 9 }) {
      if (this.result) {
        if (!this.inline && this.result.targetSummary) {
          Text(this.result.targetSummary).fontSize(18).fontWeight(FontWeight.Bold).fontColor(Ink.text)
        }
        Row() {
          Text(this.inline ? '平台回复' : targetName(this.result.targetType) + ' · ' +
            (this.result.targetUserId === this.app.userId ?
              (this.result.action === 'PUNISHED' ? '已处分' : '举报驳回') : statusLabel(this.result.action)))
            .fontColor(Ink.brand).fontSize(14).fontWeight(FontWeight.Medium)
          Blank()
          Text(clock(this.result.handledAt)).fontSize(13).fontColor(Ink.muted)
        }.width('100%')
        if (verdict(this.result, this.app.userId)) {
          Text(verdict(this.result, this.app.userId)).fontColor(Ink.secondary).fontSize(15).lineHeight(23)
        }
        if (!this.inline && this.result.targetUserId !== this.app.userId) {
          Text('查看我的举报').fontColor(Ink.brand).fontSize(15).height(44).onClick(() => this.app.open(Page.Reports))
        }
      } else if (this.error) {
        Text(this.error + '，点击重试').fontColor(Ink.red).fontSize(14).onClick(() => this.load())
      } else {
        LoadingProgress().color(Ink.brand).width(28).height(28)
      }
    }.padding(this.inline ? 0 : 18).width('100%').alignItems(HorizontalAlign.Start)
  }

  build() {
    if (this.inline) {
      this.details()
    } else {
      Column() {
        Header({ app: this.app, title: this.result?.targetUserId === this.app.userId ? '平台处理结果' : '举报处理结果' })
        Scroll() { this.details() }.layoutWeight(1).align(Alignment.Top)
      }.width('100%').height('100%')
    }
  }
}

@ComponentV2
export struct Reports {
  @Require @Param app: Campus
  @Local rows: Rows<MyReport> = new Rows<MyReport>(15, (report: MyReport) => report.id ?? '')
  @Local filter: number = 0
  @Local expanded: string = ''

  aboutToAppear(): void {
    this.load(true)
  }

  @Monitor('app.reportVersion')
  refresh(): void {
    this.load(true, true)
  }

  private load(reset: boolean, keep: boolean = false): void {
    this.rows.load(async (page: number, size: number) =>
      (await this.app.api.reports.mine(statuses[this.filter - 1], page, size)).data.data, reset, keep)
  }

  private original(item: MyReport): void {
    if (!source(item)) return
    this.app.open(item.targetType === 'POST' ? Page.Post : item.targetType === 'TASK' ? Page.Task : Page.Profile,
      { id: item.targetId })
  }

  @Builder
  record(item: MyReport) {
    Column({ space: 11 }) {
      Column({ space: 9 }) {
        Row({ space: 8 }) {
          Text(targetName(item.targetType)).fontSize(13).fontColor(Ink.muted)
          Text(statusLabel(item.status)).fontSize(13).fontColor(item.status === 'PENDING' ? Ink.gold : Ink.brand)
          Blank()
          Text(clock(item.createdAt)).fontSize(13).fontColor(Ink.muted)
          SymbolGlyph(this.expanded === item.id ? $r('sys.symbol.chevron_up') : $r('sys.symbol.chevron_down'))
            .fontSize(14).fontColor([Ink.muted])
        }.width('100%')
        Text(item.targetSummary || targetName(item.targetType) + '举报').fontSize(16).fontColor(Ink.text)
          .fontWeight(FontWeight.Bold).lineHeight(23).maxLines(this.expanded === item.id ? 10 : 2)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
        Text('举报原因  ' + item.reason).fontSize(14).fontColor(Ink.secondary)
      }.width('100%').alignItems(HorizontalAlign.Start)
        .onClick(() => { this.expanded = this.expanded === item.id ? '' : item.id ?? '' })
      if (this.expanded === item.id) {
        Column({ space: 9 }) {
          if (item.status !== 'PENDING') {
            Decision({ app: this.app, route: { id: item.id }, inline: true })
          }
          Row() {
            Text('具体情况').fontColor(Ink.text).fontSize(14).fontWeight(FontWeight.Medium)
            Blank()
            if (source(item)) {
              Text(source(item)).fontColor(Ink.brand).fontSize(14).height(34).onClick(() => this.original(item))
            }
          }.width('100%')
          Text(item.description).fontSize(15).fontColor(Ink.secondary).lineHeight(23)
        }.padding(13).backgroundColor(Ink.faint).borderRadius(10).width('100%').alignItems(HorizontalAlign.Start)
      }
    }.padding(17).width('100%').alignItems(HorizontalAlign.Start)
  }

  build() {
    Column() {
      Header({ title: '我的举报', app: this.app })
      Sections({ labels: ['全部', '待处理', '举报成立', '举报未成立'], selected: this.filter, change: (i: number) => {
        this.filter = i
        this.expanded = ''
        this.load(true)
      } })
      Divider().color(Ink.line)
      if (this.rows.items.length === 0) {
        Notice({ busy: this.rows.busy, title: this.rows.error || (this.filter ? '暂无符合条件的举报' : '暂无举报记录'),
          label: this.rows.error ? '重新加载' : '刷新', action: () => this.load(true) }).layoutWeight(1)
      } else {
        Refresh({ refreshing: $$this.rows.refreshing }) {
          List() {
            ForEach(this.rows.items, (item: MyReport) => {
              ListItem() { this.record(item) }
            }, (item: MyReport) => this.rows.revision + ':' + item.id)
            ListItem() {
              Tail({ busy: this.rows.busy, error: this.rows.error, more: this.rows.items.length < this.rows.total,
                next: () => this.load(false) })
            }
          }.onReachEnd(() => this.load(false)).width('100%').height('100%')
            .divider({ color: Ink.line, strokeWidth: 0.6, startMargin: 17, endMargin: 17 })
        }.layoutWeight(1).onRefreshing(() => this.refresh())
      }
    }.width('100%').height('100%')
  }
}
