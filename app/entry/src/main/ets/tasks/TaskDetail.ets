import { taskSource } from '../agent/context'
import { Campus, Page, Route } from '../business/Campus'
import { category, mode, moment, relative, taskState, timestamp } from '../business/format'
import { Avatar, Header, InfoRow, Ink, MenuRow, NextFrame, Notice, Paragraph, SectionTitle } from '../ui/Common'
import { Agreement } from './Agreement'
import { Fulfillment } from './Fulfillment'
import { TaskProgress } from './Progress'
import { Candidates, CooperationStats, Recruitment } from './Recruitment'
import { TaskHeading } from './TaskHeading'
import { TaskModel } from './TaskModel'
import { outcome, settlement } from './workflow'

@ComponentV2
export struct TaskDetail {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Local model: TaskModel = new TaskModel()
  @Local refreshing: boolean = false
  @Local showMore: boolean = false
  @Local now: number = Date.now()
  private timer: number = -1
  private deferred: boolean = false
  private seen: boolean = false
  private located: boolean = false
  private displayed: Set<number> = new Set()
  private reported: boolean = false
  private scroller: Scroller = new Scroller()

  aboutToAppear(): void {
    this.refresh()
    this.timer = setInterval(() => { this.now = Date.now() }, 15000)
  }

  aboutToDisappear(): void {
    clearInterval(this.timer)
  }

  @Monitor('app.destination', 'app.foreground', 'app.alertVersion', 'app.minute', 'app.taskVersion')
  recheck(): void {
    if (this.app.destination !== this.route || !this.app.foreground) return
    if (!this.seen) {
      this.seen = true
      return
    }
    this.deferred = true
    this.resume()
  }

  @Monitor('model.editing', 'model.saving', 'model.busy')
  resume(): void {
    if (this.deferred && this.app.foreground && this.app.destination === this.route &&
      !this.model.editing && !this.model.busy && !this.model.saving) this.refresh()
  }

  @Monitor('app.userId')
  async refresh(): Promise<void> {
    this.deferred = false
    const previous = this.model.task?.status
    this.now = Date.now()
    await this.model.load(this.app, this.route.id ?? 0)
    if (previous && this.model.task && this.model.task.status !== previous) this.scroller.scrollEdge(Edge.Top)
    this.refreshing = false
  }

  @Monitor('app.destination', 'model.busy', 'app.foreground')
  focusRecord(): void {
    const r = this.route
    if (this.app.destination !== r || !this.app.foreground || this.model.busy || !this.model.task) return
    if (this.located) {
      this.reportProof()
      return
    }
    const key = r.proofId ? 'proof-' + r.proofId :
      r.applicationId && this.model.task.myRole === 'REQUESTER' ? 'application-' + r.applicationId :
      r.negotiationId ? 'negotiation-' + r.negotiationId : r.focus ? r.focus + '-' + r.id : ''
    if (!key) return
    const ui = this.getUIContext()
    // 首帧根据通知展开对应区块，下一帧才能读取区块内记录的位置。
    ui.postFrameCallback(new NextFrame((): void => {
      ui.postFrameCallback(new NextFrame(() => this.locate(ui, key)))
    }))
  }

  private locate(ui: UIContext, key: string): void {
    const r = this.route
    if (this.located || this.app.destination !== r || !this.app.foreground || this.model.busy) return
    try {
      const util = ui.getComponentUtils()
      const viewport = util.getRectangleById('task-body-' + r.id)
      const target = util.getRectangleById(key)
      if (!viewport.size.height || !target.size.height) return
      const offset = target.windowOffset.y - viewport.windowOffset.y
      if (offset < 0 || offset + target.size.height > viewport.size.height) {
        this.scroller.scrollBy(0, ui.px2vp(offset) - 14)
      }
      this.located = true
    } catch (error) {
      // 关联记录已不可见时停留在任务详情。
      return
    }
    this.reportProof()
  }

  private reportProof(): void {
    const r = this.route
    if (!r.proofId || !r.done || this.reported || !this.located || !this.model.task || this.model.busy ||
      this.app.destination !== r || !this.app.foreground) return
    if (taskSource(this.model.task, this.displayed).proofId === r.proofId) {
      this.reported = true
      r.done()
    }
  }

  private working(): boolean {
    return !!this.model.task?.myRole && !!this.model.task.providerId
  }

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

  @Builder
  summary() {
    Column({ space: 12 }) {
      TaskHeading({ task: this.model.task! })
      Flex({ wrap: FlexWrap.Wrap, alignItems: ItemAlign.Center }) {
        Text(this.model.task?.status === 'OPEN' && timestamp(this.model.task?.deadline) <= this.now ?
          '招募已截止' : taskState(this.model.task?.status))
          .fontSize(13).fontColor(Ink.brand).backgroundColor(Ink.soft).borderRadius(6)
          .padding({ left: 8, right: 8, top: 4, bottom: 4 }).margin({ right: 10 })
        Text(category(this.model.task?.category) + ' · ' + mode(this.model.task?.matchingMode))
          .fontSize(13).fontColor(Ink.secondary).margin({ right: 10 }).lineHeight(24)
        Text(relative(this.model.task?.createdAt, this.now) + '发布').fontSize(13).fontColor(Ink.muted).lineHeight(24)
      }.width('100%')
      Flex({ wrap: FlexWrap.Wrap }) {
        if (this.model.task?.deadline) {
          this.deadline($r('sys.symbol.clock'), '招募截止', moment(this.model.task.deadline, this.now))
        }
        if (this.model.task?.deliveryDeadline) {
          this.deadline($r('sys.symbol.flag'), '交付截止', moment(this.model.task.deliveryDeadline, this.now))
        }
      }.backgroundColor(Ink.faint).borderRadius(13).width('100%')
      if (this.model.task?.rewardDescription) {
        Text(this.model.task?.rewardDescription).fontColor(Ink.secondary).fontSize(15).lineHeight(22)
      }
      if (this.model.task?.rejectionReason) {
        InfoRow({ label: '驳回原因', value: this.model.task?.rejectionReason, tint: Ink.red })
      }
      if (this.model.task?.cancellationReason) {
        InfoRow({ label: '取消原因', value: outcome(this.model.task?.cancellationReason) })
      }
      if (this.model.task && settlement(this.model.task)) {
        Text(settlement(this.model.task)).fontColor(Ink.text).fontSize(15)
      }
    }.width('100%').alignItems(HorizontalAlign.Start)
  }

  @Builder
  publisher() {
    Divider().color(Ink.line)
    Row({ space: 11 }) {
      Avatar({ name: this.model.task?.requesterName ?? '', userId: this.model.task?.requesterId ?? 0,
        url: '/api/v1/users/' + this.model.task?.requesterId +
        '/avatar', diameter: 42 })
      Column({ space: 6 }) {
        Row({ space: 7 }) {
          Text(this.model.task?.requesterName).fontSize(16).fontWeight(FontWeight.Bold).fontColor(Ink.text)
            .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).flexShrink(1)
          if (this.model.task?.requesterReputation?.verified) {
            SymbolGlyph($r('sys.symbol.checkmark_circle')).fontSize(14).fontColor([Ink.brand]).accessibilityText('已实名')
          }
          Text('发布人').fontSize(13).fontColor(Ink.muted)
        }
        if (this.model.task?.requesterReputation) {
          CooperationStats({ publisher: true, completed: this.model.task.requesterReputation.completedCount ?? 0,
            count: this.model.task.requesterReputation.reviewCount ?? 0,
            rate: this.model.task.requesterReputation.positiveRate ?? 0 })
        }
      }.layoutWeight(1).alignItems(HorizontalAlign.Start)
      SymbolGlyph($r('sys.symbol.chevron_right')).fontSize(15).fontColor([Ink.muted])
    }.width('100%').onClick(() => this.app.open(Page.Profile, { id: this.model.task?.requesterId }))
  }

  @Builder
  recruitment() {
    this.summary()
    if (this.model.task?.status === 'OPEN' && this.model.task?.matchingMode === 'APPLICATION' &&
      this.app.userId === this.model.task?.requesterId) {
      Candidates({ app: this.app, model: this.model, task: this.model.task!, selected: this.route.applicationId })
    } else if (this.model.application?.status === 'PENDING') {
      Paragraph({ title: '等待发布人选定', body: this.model.application?.message })
    }
    Agreement({ task: this.model.task! })
    if (this.model.task?.requesterId !== this.app.userId) {
      this.publisher()
    }
  }

  private consult(): void {
    this.showMore = false
    if (!this.model.task?.id) return
    const source = taskSource(this.model.task, this.displayed)
    const focus = this.working() ? 'fulfillment' : 'task'
    this.app.signedIn(() => this.app.open(Page.Assistant, { source, focus }))
  }

  private openOptions(): void {
    if (this.working()) this.model.openOperation()
    else this.showMore = true
  }

  @Builder
  options() {
    Column() {
      SectionTitle({ title: '任务操作' })
      if (this.model.task?.id) {
        MenuRow({ title: '咨询助手', icon: $r('sys.symbol.wand_and_stars'), action: () => this.consult() })
      }
      MenuRow({ title: '刷新任务', action: () => {
        this.showMore = false
        this.refresh()
      } })
      if (this.model.task && this.model.task.requesterId !== this.app.userId) {
        MenuRow({ title: '举报发布人', action: () => {
          this.showMore = false
          this.app.report('USER', this.model.task?.requesterId, this.model.task?.requesterName)
        } })
        MenuRow({ title: '举报任务', action: () => {
          this.showMore = false
          this.app.report('TASK', this.model.task?.id, this.model.task?.title)
        } })
      }
    }.padding({ left: 20, right: 20, top: 12, bottom: 22 })
  }

  @Builder
  details() {
    Refresh({ refreshing: $$this.refreshing }) {
      Scroll(this.scroller) {
        Column({ space: 18 }) {
          if (this.model.error) {
            Text('刷新失败，点击重试').fontSize(14).fontColor(Ink.red).width('100%').height(38)
              .onClick(() => this.refresh())
          }
          if (this.model.actionError) {
            Text(this.model.actionError).fontSize(14).fontColor(Ink.red).width('100%')
          }
          if (this.working()) {
            TaskProgress({ app: this.app, task: this.model.task!, model: this.model, now: this.now, route: this.route,
              photoReady: (id: number) => {
                this.displayed.add(id)
                this.reportProof()
              } })
          } else {
            this.recruitment()
          }
        }.width('100%').padding({ left: 17, right: 17, top: 12, bottom: 26 })
      }.height('100%').align(Alignment.Top).id('task-body-' + this.route.id)
    }.layoutWeight(1).onRefreshing(() => this.refresh())
    if (this.working()) {
      Fulfillment({ app: this.app, model: this.model, task: this.model.task!, now: this.now,
        consult: () => this.consult(), refresh: () => this.refresh() })
    } else if (this.model.task?.status === 'OPEN' || (this.model.task?.requesterId === this.app.userId &&
      (this.model.task?.status === 'REJECTED' || this.model.task?.status === 'PENDING_REVIEW' ||
        this.model.task?.status === 'CANCELLED'))) {
      Divider().color(Ink.line)
      Recruitment({ app: this.app, model: this.model, task: this.model.task!, now: this.now })
    }
  }

  build() {
    Column() {
      Header({ title: this.working() ? '履约详情' : '任务详情', app: this.app, label: '更多操作',
        icon: $r('sys.symbol.ellipsis_circle'), action: () => this.openOptions(),
        busy: this.model.busy || this.model.saving })
      if (this.model.task) {
        this.details()
      } else {
        Notice({ busy: this.model.busy, title: this.model.error || '任务已不可见', label: '重新加载',
          action: () => this.refresh() })
      }
    }.height('100%').width('100%').bindSheet($$this.showMore, this.options(),
      { height: SheetSize.FIT_CONTENT, backgroundColor: Ink.paper, showClose: false })
  }
}
