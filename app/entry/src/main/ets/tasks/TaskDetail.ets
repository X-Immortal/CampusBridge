import { Campus, Page, Route } from '../business/Campus'
import { category, clock, mode, place, relative, reward, taskState, timestamp } from '../business/format'
import { Avatar, Header, InfoRow, Ink, Notice, Paragraph, SectionTitle } from '../ui/Common'
import { Fulfillment } from './Fulfillment'
import { TaskProgress } from './Progress'
import { Candidates, Recruitment } from './Recruitment'
import { TaskModel } from './TaskModel'

@ComponentV2
export struct TaskDetail {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Local model: TaskModel = new TaskModel()
  @Local refreshing: boolean = false

  aboutToAppear(): void {
    this.refresh()
  }

  @Monitor('app.userId', 'app.taskVersion')
  async refresh(): Promise<void> {
    await this.model.load(this.app, this.route.id ?? 0)
    this.refreshing = false
  }

  @Builder
  summary() {
    Column() {
      Row({ space: 8 }) {
        Text(this.model.task?.status === 'OPEN' && timestamp(this.model.task?.deadline) <= Date.now() ? '招募已截止' : taskState(this.model.task?.status))
          .fontSize(13).fontColor(Ink.brand).backgroundColor(Ink.soft).borderRadius(6)
          .padding({ left: 9, right: 9, top: 5, bottom: 5 })
        Text(category(this.model.task?.category) + ' · ' + mode(this.model.task?.matchingMode)).fontSize(14).fontColor(Ink.muted)
      }
      Text(this.model.task?.title).fontSize(23).lineHeight(32).fontWeight(FontWeight.Bold).fontColor(Ink.text)
        .margin({ top: 13 }).copyOption(CopyOptions.LocalDevice)
      Row({ space: 9 }) {
        Text(reward(this.model.task?.rewardType, this.model.task?.rewardAmount)).fontColor(Ink.gold)
          .fontSize(this.model.task?.rewardType === 'ONLINE' ? 25 : 18).fontWeight(FontWeight.Bold)
        Text(this.model.task?.rewardType === 'ONLINE' ? '积分支付' : this.model.task?.rewardDescription || '')
          .fontColor(Ink.muted).fontSize(14).layoutWeight(1)
      }.width('100%').margin({ top: 11, bottom: 3 })
      if (this.model.task?.rejectionReason) {
        InfoRow({ label: '驳回原因', value: this.model.task?.rejectionReason, tint: Ink.red })
      }
    }.width('100%').alignItems(HorizontalAlign.Start)
  }

  @Builder
  terms() {
    Column() {
      if (this.model.task?.providerId) {
        SectionTitle({ title: '任务约定' })
      }
      InfoRow({ label: '招募截止', value: clock(this.model.task?.deadline) })
      InfoRow({ label: '交付截止', value: clock(this.model.task?.deliveryDeadline) })
      InfoRow({ label: '任务地点', value: place(this.model.task!) })
      if (this.model.task?.routeHint) {
        InfoRow({ label: '路线提示', value: this.model.task?.routeHint })
      }
      Divider().color(Ink.line).margin({ top: 14 })
      Paragraph({ title: '任务需求', body: this.model.task?.description })
      Paragraph({ title: '验收要求', body: this.model.task?.completionStandard })
      if (this.model.task?.requiresProof) {
        Text('建议交付时附图').fontSize(14).fontColor(Ink.muted).margin({ top: 4 })
      }
      Divider().color(Ink.line).margin({ top: 15, bottom: 14 })
      SectionTitle({ title: '发布人' })
      Row({ space: 11 }) {
        Avatar({ name: this.model.task?.requesterName ?? '', url: '/api/v1/users/' + this.model.task?.requesterId + '/avatar', diameter: 43 })
        Column({ space: 5 }) {
          Row({ space: 7 }) {
            Text(this.model.task?.requesterName).fontSize(16).fontWeight(FontWeight.Medium).fontColor(Ink.text)
            if (this.model.task?.requesterReputation?.verified) {
              Text('已实名').fontSize(12).fontColor(Ink.green)
            }
          }
          Text('已完成 ' + (this.model.task?.requesterReputation?.completedCount ?? 0) + ' 单 · ' +
            (this.model.task?.requesterReputation?.reviewCount ?
              Math.round((this.model.task?.requesterReputation?.positiveRate ?? 0) * 100) + '% 好评' : '暂无评价'))
            .fontColor(Ink.muted).fontSize(13)
        }.layoutWeight(1).alignItems(HorizontalAlign.Start)
        SymbolGlyph($r('sys.symbol.chevron_right')).fontSize(15).fontColor([Ink.muted])
      }.width('100%').padding({ top: 8, bottom: 8 }).onClick(() => this.app.open(Page.Profile, { id: this.model.task?.requesterId }))
      Text(relative(this.model.task?.createdAt) + '发布').fontSize(13).fontColor(Ink.muted).margin({ top: 9 })
    }.width('100%').alignItems(HorizontalAlign.Start)
  }

  @Builder
  details() {
    Refresh({ refreshing: $$this.refreshing }) {
      Scroll() {
        Column({ space: 12 }) {
          this.summary()
          if (this.model.actionError) {
            Text(this.model.actionError).fontSize(14).fontColor(Ink.red).width('100%')
          }
          if (this.model.task?.status === 'OPEN' && this.model.task?.matchingMode === 'APPLICATION' && this.app.userId === this.model.task?.requesterId) {
            Candidates({ app: this.app, model: this.model, task: this.model.task! })
          } else if (this.model.application?.status === 'PENDING') {
            Paragraph({ title: '等待发布人选定', body: this.model.application?.message })
          }
          if (this.model.task?.myRole && (this.model.task?.providerId || this.model.task?.cancellationReason ||
            this.model.task?.status === 'REJECTED')) {
            TaskProgress({ app: this.app, task: this.model.task!, model: this.model })
          }
          this.terms()
        }.width('100%').padding({ left: 18, right: 18, top: 14, bottom: 26 })
      }.height('100%').align(Alignment.Top)
    }.layoutWeight(1).onRefreshing(() => this.refresh())
    if (this.model.task?.status === 'OPEN' || (this.model.task?.requesterId === this.app.userId &&
      (this.model.task?.status === 'REJECTED' || this.model.task?.status === 'PENDING_REVIEW' || this.model.task?.status === 'CANCELLED'))) {
      Divider().color(Ink.line)
      Recruitment({ app: this.app, model: this.model, task: this.model.task! })
    } else if (this.model.task?.myRole && this.model.task?.providerId) {
      Divider().color(Ink.line)
      Fulfillment({ app: this.app, model: this.model, task: this.model.task! })
    }
  }

  build() {
    Column() {
      Header({ title: '任务详情', app: this.app, label: '刷新', icon: $r('sys.symbol.arrow_clockwise'),
        action: () => this.refresh(), busy: this.model.busy || this.model.saving })
      if (this.model.task) {
        this.details()
      } else {
        Notice({ busy: this.model.busy, title: this.model.error || '任务已不可见', label: '重新加载',
          action: () => this.refresh() })
      }
    }.height('100%').width('100%')
  }
}
