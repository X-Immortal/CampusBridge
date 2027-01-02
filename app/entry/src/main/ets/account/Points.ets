import { FrozenTaskView, PointAccountView } from '../business/api'
import { Campus, issue, Page, Route } from '../business/Campus'
import { clock } from '../business/format'
import { Header, Ink, Notice, Sections } from '../ui/Common'
import { Result, Rows, Tail } from '../ui/Rows'
import { Balance } from './Balance'
import { calendar, CheckInDay, LedgerEntry, transaction } from './ledger'

@ComponentV2
export struct Points {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Local account: PointAccountView | undefined = undefined
  @Local error: string = ''
  @Local frozen: boolean = false
  @Local rows: Rows<LedgerEntry> = new Rows<LedgerEntry>(20, (row: LedgerEntry) => row.id)
  private request: number = 0
  private scroller: Scroller = new Scroller()

  aboutToAppear(): void {
    this.frozen = this.route.index === 1
    this.reload()
  }

  @Monitor('app.foreground', 'app.destination', 'app.alertVersion')
  resume(): void {
    if (this.app.foreground && this.app.destination === this.route && !this.rows.busy) this.reload()
  }

  @Monitor('app.taskVersion', 'app.pointsVersion')
  reload(): void {
    this.summary()
    this.load(true, true)
  }

  private async summary(): Promise<void> {
    const request = ++this.request
    this.error = ''
    try {
      const account = (await this.app.api.points.account()).data.data
      if (this.request === request) this.account = account
    } catch (error) {
      if (this.request === request) this.error = issue(error as Error)
    }
  }

  private async entries(page: number, size: number, rows: LedgerEntry[]): Promise<Result<LedgerEntry>> {
    if (this.frozen) {
      const data = (await this.app.api.profile.frozenTasks(page, size)).data.data
      return {
        total: data?.total, items: data?.items?.map((v: FrozenTaskView): LedgerEntry => ({
          id: v.taskId ?? '', taskId: v.taskId, title: v.title ?? '', amount: v.amount + ' 积分',
          income: false, createdAt: v.createdAt, after: ''
        }))
      }
    }
    const loaded = rows.length
    const before = loaded ? rows[loaded - 1].id : undefined
    const data = (await this.app.api.points.transactions(before, undefined, size)).data.data
    return { total: loaded + (data?.total ?? 0), items: data?.items?.map(transaction) }
  }

  private load(reset: boolean, keep: boolean = false): void {
    this.rows.load((page: number, size: number, rows: LedgerEntry[]): Promise<Result<LedgerEntry>> =>
      this.entries(page, size, rows), reset, keep)
  }

  private change(i: number): void {
    if (this.frozen === (i === 1)) return
    this.frozen = i === 1
    this.scroller.scrollEdge(Edge.Top)
    this.load(true)
  }

  @Builder
  recent() {
    Column({ space: 14 }) {
      if (this.account) {
        Balance({ app: this.app, points: this.account, openFrozen: () => this.change(1) })
        Text('近七天已签到 ' + (this.account.recentCheckInDates?.length ?? 0) + ' 天')
          .fontWeight(FontWeight.Bold).fontSize(15).fontColor(Ink.text)
        Row() {
          ForEach(calendar(this.account.recentCheckInDates), (day: CheckInDay) => {
            Column({ space: 7 }) {
              Text(day.date.slice(5).replace('-', '/')).fontSize(12).fontColor(Ink.muted)
                .maxLines(1).minFontSize('10vp').maxFontSize(12).width('84%').textAlign(TextAlign.Center)
              if (day.checked) {
                SymbolGlyph($r('sys.symbol.checkmark_circle_fill')).fontSize('19vp').fontColor([Ink.brand])
                  .accessibilityText('已签到')
              } else {
                Text('—').fontSize(15).fontColor(Ink.muted).height(19).accessibilityText('未签到')
              }
            }.layoutWeight(1)
          }, (day: CheckInDay) => day.date + ':' + day.checked)
        }.width('100%')
      }
      if (this.error) {
        Text(this.error + '，点击重试').fontColor(Ink.red).fontSize(14).onClick(() => this.summary())
      }
    }.width('100%').padding({ left: 16, right: 16, top: 10, bottom: 12 }).alignItems(HorizontalAlign.Start)
  }

  @Builder
  record(entry: LedgerEntry) {
    Row({ space: 12 }) {
      Column({ space: 7 }) {
        Text(entry.title).fontSize(15).fontColor(Ink.text).fontWeight(FontWeight.Bold).lineHeight(22)
        Flex({ wrap: FlexWrap.Wrap }) {
          Text(clock(entry.createdAt).slice(5).replace('-', '/')).fontSize(13).fontColor(Ink.muted).margin({ right: 10 })
          if (entry.taskId && !this.frozen) {
            Text('查看任务').fontSize(13).fontColor(Ink.brand)
          }
        }.width('100%')
      }.alignItems(HorizontalAlign.Start).layoutWeight(1)
      Column({ space: 7 }) {
        Text(entry.amount).fontSize(15).fontColor(entry.income ? Ink.green : Ink.text)
          .fontWeight(FontWeight.Medium).lineHeight(22).textAlign(TextAlign.End)
          .maxLines(2).minFontSize('13vp').maxFontSize(15)
        if (entry.after) {
          Text(entry.after).fontSize(13).fontColor(Ink.muted).textAlign(TextAlign.End)
        }
      }.alignItems(HorizontalAlign.End).constraintSize({ maxWidth: '56%' })
    }.width('100%').padding(16).onClick(() => {
      if (entry.taskId) this.app.open(Page.Task, { id: entry.taskId })
    })
  }

  build() {
    Column() {
      Header({ title: '积分账户', app: this.app })
      Refresh({ refreshing: $$this.rows.refreshing }) {
        List({ scroller: this.scroller }) {
          ListItem() { this.recent() }
          ListItem() { Sections({ labels: ['积分流水', '冻结明细'], selected: this.frozen ? 1 : 0,
            change: (i: number) => this.change(i) }) }
          if (this.frozen) {
            ListItem() {
              Text('发布任务时冻结报酬，完成后转给接单人。审核未通过或任务取消后，积分退回你的账户。')
                .fontSize(14).fontColor(Ink.secondary).lineHeight(21).width('100%')
                .padding({ top: 12, bottom: 12, left: 16, right: 16 }).backgroundColor(Ink.faint)
            }
          }
          ForEach(this.rows.items, (entry: LedgerEntry) => {
            ListItem() { this.record(entry) }
          }, (entry: LedgerEntry) => this.rows.revision + ':' + entry.id)
          ListItem() {
            if (!this.rows.items.length && !this.rows.busy && !this.rows.error) {
              Notice({ title: this.frozen ? '暂无冻结积分' : '暂无积分流水', illustration: $r('app.media.notebook') })
            } else {
              Tail({ busy: this.rows.busy, more: this.rows.items.length < this.rows.total, error: this.rows.error,
                next: () => this.load(!this.rows.items.length) })
            }
          }
        }.width('100%').height('100%').onReachEnd(() => this.load(false))
          .divider({ color: Ink.line, strokeWidth: 0.6, startMargin: 16, endMargin: 16 })
      }.layoutWeight(1).onRefreshing(() => this.reload())
    }.width('100%').height('100%')
  }
}
