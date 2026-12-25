import { CompletionSubmissionView, Evidence, FileView, NegotiationView, ReviewView, TaskDetailView, TaskHistoryView } from '../business/api'
import { Campus, Page } from '../business/Campus'
import { clock } from '../business/format'
import { PrivatePhoto } from '../ui/Attachments'
import { InfoRow, Ink, MenuRow, Paragraph, SectionTitle } from '../ui/Common'
import { TaskModel } from './TaskModel'
import { eventName, outcome } from './workflow'

@ComponentV2
export struct TaskProgress {
  @Require @Param app: Campus
  @Require @Param task: TaskDetailView
  @Require @Param model: TaskModel
  @Local expanded: boolean = false

  @Builder
  proof(entry: CompletionSubmissionView, i: number) {
    Column({ space: 8 }) {
      SectionTitle({ title: i === 0 ? '本轮完成说明' : '历史完成说明' })
      Text(entry.proof?.description).fontColor(Ink.text).lineHeight(23).fontSize(15)
      Text(clock(entry.proof?.submittedAt) + ' 提交').fontSize(13).fontColor(Ink.muted)
      if (entry.attachments?.length) {
        Flex({ wrap: FlexWrap.Wrap }) {
          ForEach(entry.attachments, (file: FileView) => {
            PrivatePhoto({ app: this.app, read: async (): Promise<ArrayBuffer> =>
              (await this.app.api.tasks.readCompletionImage(this.task.id!, entry.proof!.id!, file.id!)).data })
              .margin({ right: 7, bottom: 7 })
          }, (file: FileView) => String(file.id))
        }.width('100%')
      }
      if (entry.proof?.rejectReason) {
        Text('退回原因 · ' + entry.proof?.rejectReason).fontSize(15).lineHeight(23).fontColor(Ink.red)
        Text(clock(entry.proof?.rejectedAt) + ' 退回').fontSize(13).fontColor(Ink.muted)
      }
    }.alignItems(HorizontalAlign.Start).width('100%').backgroundColor(Ink.faint).borderRadius(14).padding(14)
  }

  @Builder
  negotiation(item: NegotiationView) {
    Column({ space: 6 }) {
      SectionTitle({ title: (item.initiatorId === this.app.userId ? '我' : '对方') + '申请取消 · ' + outcome(item.status) })
      Text(item.reason).fontColor(Ink.text).lineHeight(23).fontSize(15)
      if (item.status === 'PENDING') {
        Text(clock(item.expiresAt) + ' 前答复，等待期间仍须按时交付。').fontColor(Ink.gold).fontSize(14).lineHeight(21)
      } else if (item.rejectionReason) {
        Text('拒绝理由 · ' + item.rejectionReason).fontSize(14).fontColor(Ink.muted)
      }
    }.width('100%').alignItems(HorizontalAlign.Start).padding(14).backgroundColor(Ink.soft).borderRadius(14)
  }

  @Builder
  dispute() {
    Paragraph({ title: this.task.dispute?.status === 'OPEN' ? '平台处理中' : '平台处理结果',
      body: this.task.dispute?.reason })
    if (this.task.dispute?.ruling) {
      InfoRow({ label: '处理结果', value: outcome(this.task.dispute?.ruling) })
      Paragraph({ title: '处理说明', body: this.task.dispute?.rulingNote })
    } else {
      Text('处理期间暂停自动取消、自动验收和结算。').fontSize(14).fontColor(Ink.muted)
    }
    ForEach(this.model.evidence, (item: Evidence) => {
      Column({ space: 8 }) {
        Text((item.uploaderId === this.app.userId ? '我' : '对方') + ' · ' + clock(item.createdAt))
          .fontSize(13).fontColor(Ink.muted)
        if (item.note) {
          Text(item.note).fontSize(15).fontColor(Ink.text)
        }
        if (item.file?.id) {
          PrivatePhoto({ app: this.app, read: async (): Promise<ArrayBuffer> =>
            (await this.app.api.disputes.image(this.task.dispute!.id!, item.file!.id!)).data })
        }
      }.alignItems(HorizontalAlign.Start).width('100%')
    }, (item: Evidence, i: number) => item.createdAt + ':' + i)
  }

  @Builder
  timeline() {
    MenuRow({ title: '履约记录', detail: this.expanded ? '收起' : '展开', link: false,
      action: () => { this.expanded = !this.expanded } })
    if (this.expanded) {
      ForEach(this.task.history ?? [], (entry: TaskHistoryView) => {
        Column({ space: 5 }) {
          Text(eventName(entry.eventType) + ' · ' + clock(entry.createdAt)).fontColor(Ink.text).fontSize(14)
          if (entry.note) {
            Text(entry.note).fontColor(Ink.muted).fontSize(14)
          }
          if (entry.newDeadline) {
            Text(clock(entry.originalDeadline) + ' → ' + clock(entry.newDeadline)).fontColor(Ink.muted).fontSize(13)
          }
        }.alignItems(HorizontalAlign.Start).width('100%')
      }, (entry: TaskHistoryView) => String(entry.id))
      ForEach(this.task.negotiations?.filter((v: NegotiationView) => v.status !== 'PENDING') ?? [], (item: NegotiationView) => {
        this.negotiation(item)
      }, (item: NegotiationView) => item.id + ':' + item.status)
      ForEach(this.task.submissions?.slice(1) ?? [], (entry: CompletionSubmissionView, i: number) => {
        this.proof(entry, i + 1)
      }, (entry: CompletionSubmissionView) => String(entry.proof?.id))
    }
  }

  build() {
    Column({ space: 8 }) {
      if (this.task.providerId) {
        MenuRow({ title: this.task.myRole === 'REQUESTER' ? '接单人' : '发布人',
          detail: this.task.myRole === 'REQUESTER' ? this.task.providerName : this.task.requesterName,
          action: () => this.app.open(Page.Profile, {
            id: this.task.myRole === 'REQUESTER' ? this.task.providerId : this.task.requesterId
          }) })
      }
      if (this.task.cancellationReason) {
        InfoRow({ label: '取消原因', value: outcome(this.task.cancellationReason) })
      }
      if (this.task.escrowStatus) {
        InfoRow({ label: '积分状态', value: outcome(this.task.escrowStatus), tint: Ink.gold })
      }
      if (this.task.status === 'IN_PROGRESS') {
        InfoRow({ label: '交付截止', value: clock(this.task.deliveryDeadline) })
        InfoRow({ label: '自动取消', value: clock(this.task.cancellationAt), tint: Ink.gold })
      } else if (this.task.status === 'PENDING_CONFIRMATION') {
        InfoRow({ label: '自动验收', value: clock(this.task.autoConfirmAt), tint: Ink.gold })
      }
      ForEach(this.task.negotiations?.filter((v: NegotiationView) => v.status === 'PENDING') ?? [], (n: NegotiationView) => {
        this.negotiation(n)
      }, (n: NegotiationView) => String(n.id))
      if (this.task.dispute) {
        this.dispute()
      }
      ForEach(this.task.submissions?.slice(0, 1) ?? [], (entry: CompletionSubmissionView) => {
        this.proof(entry, 0)
      }, (entry: CompletionSubmissionView) => entry.proof?.id + ':' + entry.proof?.rejectedAt)
      if (this.model.relatedError) {
        Text(this.model.relatedError + '，点击重试').fontColor(Ink.red).fontSize(14)
          .onClick(() => this.model.load(this.app, this.task.id ?? 0))
      }
      ForEach(this.model.reviews, (review: ReviewView) => {
        Paragraph({ title: (review.reviewerId === this.app.userId ? '我的评价' : '对方的评价') +
          ' · ' + review.rating + ' 星', body: review.comment || clock(review.createdAt) })
      }, (review: ReviewView) => String(review.id))
      if (this.task.history?.length) {
        this.timeline()
      }
    }.width('100%').alignItems(HorizontalAlign.Start)
  }
}
