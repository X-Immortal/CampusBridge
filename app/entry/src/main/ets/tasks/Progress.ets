import { attachment } from '../agent/context'
import { CompletionSubmissionView, FileView, NegotiationView, ReviewView, TaskDetailView } from '../business/api'
import { Campus, Page, Route } from '../business/Campus'
import { category, clock, mode, moment, timestamp } from '../business/format'
import { PrivatePhoto } from '../ui/Attachments'
import { Action, Avatar, HelpTip, InfoRow, Ink, Paragraph, SectionTitle } from '../ui/Common'
import { Agreement, Standard } from './Agreement'
import { TaskHeading } from './TaskHeading'
import { TaskModel } from './TaskModel'
import { HistoryRow, TaskHistory, taskHistory } from './history'
import { DisputeMaterial, disputePause, negotiationActions, Operation, operations, outcome, pending,
  settlement, stage, timing } from './workflow'

enum TaskSection { None, Dispute, Agreement, Proofs, History }

@ComponentV2
export struct TaskProgress {
  @Require @Param app: Campus
  @Require @Param task: TaskDetailView
  @Require @Param model: TaskModel
  @Require @Param now: number
  @Require @Param route: Route
  @Event photoReady: (id: number) => void = () => {}
  @Local panel: TaskSection = TaskSection.None
  @Local showEarlier: boolean = false

  aboutToAppear(): void {
    if (this.route.proofId && this.task.submissions?.some(v => v.proof?.id === this.route.proofId) &&
      (this.task.status !== 'PENDING_CONFIRMATION' || this.task.submissions[0]?.proof?.id !== this.route.proofId)) {
      this.panel = TaskSection.Proofs
    } else if (this.route.negotiationId && this.task.negotiations?.some((n: NegotiationView) =>
      n.id === this.route.negotiationId && n.status !== 'PENDING')) {
      this.panel = TaskSection.History
    } else if (this.route.focus === 'dispute' && this.task.dispute?.ruling) {
      this.panel = TaskSection.Dispute
    }
  }

  @Computed
  get status(): string {
    return this.task.status ?? ''
  }

  @Monitor('status')
  closeDetails(): void {
    this.panel = TaskSection.None
  }

  private peerId(): number {
    const id = this.task.myRole === 'REQUESTER' ? this.task.providerId : this.task.requesterId
    return id ?? 0
  }

  private peer(): string {
    return (this.task.myRole === 'REQUESTER' ? this.task.providerName : this.task.requesterName) ?? ''
  }

  private active(): boolean {
    return this.task.status === 'IN_PROGRESS' && !pending(this.task, this.now) && !this.task.submissions?.[0]?.proof?.rejectedAt
  }

  @Builder
  collaboration() {
    Flex({ wrap: FlexWrap.Wrap, alignItems: ItemAlign.Center, justifyContent: FlexAlign.SpaceBetween }) {
      Row({ space: 7 }) {
        SymbolGlyph(this.task.status === 'COMPLETED' ? $r('sys.symbol.checkmark_circle_fill') :
          this.task.status === 'CANCELLED' ? $r('sys.symbol.xmark_circle') : $r('sys.symbol.clock'))
          .fontSize(18).fontColor([this.task.status === 'COMPLETED' ? Ink.green : Ink.brand])
        Text(stage(this.task, this.app.userId, this.now)).fontSize(17).lineHeight(27)
          .fontWeight(FontWeight.Bold).fontColor(this.task.status === 'COMPLETED' ? Ink.green : Ink.brand)
      }.margin({ right: 10 })
      Text(timing(this.task, this.app.userId, this.now)).fontSize(14).lineHeight(24).fontColor(Ink.secondary)
    }.width('100%').borderRadius(13).padding({ left: 14, right: 14, top: 13, bottom: 13 })
      .backgroundColor(this.task.status === 'COMPLETED' ? Ink.greenSoft : Ink.soft)
    TaskHeading({ task: this.task })
    Row({ space: 12 }) {
      Row({ space: 9 }) {
        Avatar({ name: this.peer(), userId: this.peerId(), url: '/api/v1/users/' + this.peerId() + '/avatar', diameter: 36 })
        Text(this.peer()).fontColor(Ink.text).fontSize(15).fontWeight(FontWeight.Medium)
          .flexShrink(1).maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis })
        Text(this.task.myRole === 'REQUESTER' ? '接单人' : '发布人').fontSize(13).fontColor(Ink.muted)
      }.layoutWeight(1).onClick(() => this.app.open(Page.Profile, { id: this.peerId() }))
      Row({ space: 5 }) {
        SymbolGlyph($r('sys.symbol.paperplane')).fontColor([Ink.brand]).fontSize(17)
        Text('私信').fontSize(14).fontColor(Ink.brand).fontWeight(FontWeight.Medium)
      }.height(39).padding({ left: 9, right: 4 }).onClick(() => this.app.open(Page.Conversation,
        { id: this.peerId(), text: this.peer(), taskId: this.task.id }))
    }.width('100%')
  }

  @Builder
  proof(entry: CompletionSubmissionView, current: boolean) {
    Column({ space: 9 }) {
      SectionTitle({ title: current ? '完成说明' : clock(entry.proof?.submittedAt) + ' 提交', more: '咨询助手',
        action: () => this.app.open(Page.Assistant, { focus: 'fulfillment', source: { attachments: [
          attachment({ type: 'proof', taskId: this.task.id, proofId: entry.proof.id }, entry.proof.description)
        ] } }) })
      Text(entry.proof?.description).fontColor(Ink.text).lineHeight(24).fontSize(15)
        .copyOption(CopyOptions.LocalDevice)
      if (entry.attachments?.length) {
        Flex({ wrap: FlexWrap.Wrap }) {
          ForEach(entry.attachments, (file: FileView) => {
            PrivatePhoto({ app: this.app, read: async (): Promise<ArrayBuffer> =>
              (await this.app.api.tasks.readCompletionImage(this.task.id!, entry.proof!.id!, file.id!)).data,
              ready: () => { if (current && file.id) this.photoReady(file.id) } })
              .margin({ right: 7, bottom: 7 })
          }, (file: FileView) => String(file.id))
        }.width('100%')
      }
      if (entry.proof?.rejectReason) {
        Text('退回原因 · ' + entry.proof?.rejectReason).fontSize(15).lineHeight(23).fontColor(Ink.red)
        Text(clock(entry.proof?.rejectedAt) + ' 退回').fontSize(13).fontColor(Ink.muted)
      }
    }.alignItems(HorizontalAlign.Start).width('100%').backgroundColor(current ? Ink.paper : Ink.faint)
      .borderRadius(10).padding(current && this.route.proofId !== entry.proof?.id ? 0 : 14).id('proof-' + entry.proof?.id)
      .border({ color: Ink.brandLine, width: this.route.proofId === entry.proof?.id && !!this.route.proofId ? 1 : 0 })
  }

  @Builder
  negotiation(item: NegotiationView) {
    Column({ space: 6 }) {
      SectionTitle({ title: (item.initiatorId === this.app.userId ? '我' : '对方') + '申请取消 · ' + outcome(item.status),
        more: '咨询助手', action: () => this.app.open(Page.Assistant, { focus: 'fulfillment', source: { attachments: [
          attachment({ type: 'negotiation', taskId: this.task.id, negotiationId: item.id }, item.reason)
        ] } }) })
      Text(item.reason).fontColor(Ink.text).lineHeight(23).fontSize(15)
      Text('等待答复期间，交付期限不变。').fontColor(Ink.gold).fontSize(14).lineHeight(21)
      Row({ space: 10 }) {
        ForEach(negotiationActions(operations(this.task, this.app.userId, false, this.now)), (op: Operation) => {
          Action({ label: op, secondary: true, action: () => this.model.openOperation(op) }).layoutWeight(1)
        }, (op: Operation) => op)
      }.width('100%').margin({ top: 6 }).enabled(!this.model.busy && !this.model.saving && !this.model.error)
    }.width('100%').alignItems(HorizontalAlign.Start).padding(14).backgroundColor(Ink.soft).borderRadius(14)
      .id('negotiation-' + item.id)
  }

  private author(user?: number): string {
    if (user && user === this.task.requesterId) return this.task.requesterName || '发布人'
    if (user && user === this.task.providerId) return this.task.providerName || '接单人'
    return '参与者'
  }

  @Builder
  materials() {
    Row({ space: 8 }) {
      Text('问题描述').fontWeight(FontWeight.Bold).fontSize(15).fontColor(Ink.text)
      Text(this.author(this.task.dispute?.initiatorId) + ' · ' + clock(this.task.dispute?.createdAt))
        .fontSize(13).fontColor(Ink.muted).textAlign(TextAlign.End).layoutWeight(1)
    }.width('100%')
    Text(this.task.dispute?.reason).fontSize(15).lineHeight(23).fontColor(Ink.text).copyOption(CopyOptions.LocalDevice)
    Standard({ task: this.task, showDeadline: true })
    if (this.model.evidence.length) {
      SectionTitle({ title: '双方材料' })
      ForEach(this.model.evidence, (item: DisputeMaterial) => {
        Column({ space: 6 }) {
          Text(this.author(item.user) + ' · ' + clock(item.time)).fontSize(14).fontColor(Ink.secondary)
          if (item.note) {
            Text(item.note).fontSize(15).lineHeight(23).fontColor(Ink.text).copyOption(CopyOptions.LocalDevice)
          }
          if (item.files.length) {
            Flex({ wrap: FlexWrap.Wrap }) {
              ForEach(item.files, (file: number) => {
                PrivatePhoto({ app: this.app, read: async (): Promise<ArrayBuffer> =>
                  (await this.app.api.disputes.image(this.task.dispute!.id!, file)).data })
                  .margin({ right: 7, bottom: 7 })
              }, (file: number) => String(file))
            }.width('100%')
          }
        }.alignItems(HorizontalAlign.Start).width('100%')
      }, (item: DisputeMaterial, i: number) => JSON.stringify(item) + ':' + i)
    }
  }

  @Builder
  dispute() {
    if (this.task.dispute?.ruling) {
      SectionTitle({ title: outcome(this.task.dispute.ruling) })
      if (this.task.dispute.rulingNote) {
        Text(this.task.dispute.rulingNote).fontSize(15).lineHeight(23).fontColor(Ink.text)
      }
      Text(clock(this.task.dispute.handledAt) + ' 平台已处理，' +
        (this.task.status === 'COMPLETED' ? '双方可以互评。' : '双方不能互评。')).fontSize(14).fontColor(Ink.muted)
    } else {
      Text(disputePause(this.task) + '平台作出决定前，双方都可以补充材料。').fontSize(14).lineHeight(22).fontColor(Ink.muted)
      this.materials()
    }
  }

  @Builder
  toggle(label: string, panel: TaskSection) {
    Row({ space: 8 }) {
      SymbolGlyph(panel === TaskSection.Proofs ? $r('sys.symbol.doc_text') :
        panel === TaskSection.Agreement ? $r('sys.symbol.doc') : $r('sys.symbol.clock')).fontColor([Ink.muted]).fontSize(16)
      Text(label).fontColor(this.panel === panel ? Ink.brand : Ink.secondary).fontSize(15).layoutWeight(1)
      SymbolGlyph(this.panel === panel ? $r('sys.symbol.chevron_up') : $r('sys.symbol.chevron_down'))
        .fontSize(14).fontColor([Ink.muted])
    }.width('100%').height(45).onClick(() => { this.panel = this.panel === panel ? TaskSection.None : panel })
  }

  @Computed
  get progress(): TaskHistory {
    return taskHistory(this.task, this.showEarlier, this.route.negotiationId)
  }

  @Builder
  history() {
    if (this.progress.earlier) {
      Text('查看更早的 ' + this.progress.earlier + ' 条记录').fontSize(14).fontColor(Ink.brand)
        .height(44).onClick(() => { this.showEarlier = true })
    }
    ForEach(this.progress.rows, (entry: HistoryRow) => {
      Column({ space: 5 }) {
        Flex({ wrap: FlexWrap.Wrap, alignItems: ItemAlign.Center, justifyContent: FlexAlign.SpaceBetween }) {
          Text(entry.title).fontColor(Ink.text).fontSize(15).margin({ right: 8 })
          Text(entry.time).fontColor(Ink.muted).fontSize(13)
        }.width('100%')
        if (entry.detail) {
          Text(entry.detail).fontColor(Ink.secondary).fontSize(14).lineHeight(21).copyOption(CopyOptions.LocalDevice)
        }
      }.alignItems(HorizontalAlign.Start).width('100%').padding({ top: 10, bottom: 10, left: 8, right: 8 })
        .backgroundColor(entry.negotiationId && entry.negotiationId === this.route.negotiationId ? Ink.soft : Ink.paper)
        .borderRadius(9).id(entry.negotiationId ? 'negotiation-' + entry.negotiationId : 'event-' + entry.id)
    }, (entry: HistoryRow) => JSON.stringify(entry))
  }

  @Builder
  details() {
    Column({ space: 3 }) {
      Divider().color(Ink.line)
      if (this.task.dispute?.ruling) {
        this.toggle('问题描述与双方材料', TaskSection.Dispute)
        if (this.panel === TaskSection.Dispute) {
          Column({ space: 12 }) {
            this.materials()
          }.alignItems(HorizontalAlign.Start).width('100%').padding({ top: 8, bottom: 14 })
        }
      }
      if (!this.active()) {
        this.toggle('原任务约定', TaskSection.Agreement)
        if (this.panel === TaskSection.Agreement) {
          InfoRow({ label: '任务类型', value: category(this.task.category) + ' · ' + mode(this.task.matchingMode) })
          InfoRow({ label: '招募截止', value: clock(this.task.deadline) })
          InfoRow({ label: '任务报酬', value: this.task.rewardDescription ?? '' })
          InfoRow({ label: '交付截止', value: clock(this.task.deliveryDeadline) })
          Agreement({ task: this.task }).margin({ top: 10, bottom: 14 })
        }
      }
      if ((this.task.submissions?.length ?? 0) > (this.task.status === 'PENDING_CONFIRMATION' ? 1 : 0)) {
        this.toggle('提交记录', TaskSection.Proofs)
        if (this.panel === TaskSection.Proofs) {
          ForEach(this.task.submissions?.slice(this.task.status === 'PENDING_CONFIRMATION' ? 1 : 0) ?? [],
            (entry: CompletionSubmissionView) => {
              this.proof(entry, false)
            }, (entry: CompletionSubmissionView) => entry.proof?.id + ':' + entry.proof?.rejectedAt)
        }
      }
      if (this.task.history?.length || this.task.negotiations?.length) {
        this.toggle('任务进度', TaskSection.History)
        if (this.panel === TaskSection.History) {
          this.history()
        }
      }
    }.width('100%')
  }

  @Builder
  working() {
    if (timestamp(this.task.deliveryDeadline) < this.now && timestamp(this.task.cancellationAt) > this.now) {
      Text('已过交付时间，仍可在 ' + clock(this.task.cancellationAt) + ' 前提交，超时将自动取消。')
        .fontColor(Ink.gold).fontSize(14).lineHeight(22)
    }
    ForEach(this.task.negotiations?.filter((v: NegotiationView) => v.status === 'PENDING' &&
      timestamp(v.expiresAt) > this.now) ?? [], (n: NegotiationView) => {
        this.negotiation(n)
      }, (n: NegotiationView) => String(n.id))
    if (this.task.submissions?.[0]?.proof?.rejectedAt) {
      Paragraph({ title: '退回原因', body: this.task.submissions[0].proof?.rejectReason })
    }
    if (this.active()) {
      Agreement({ task: this.task })
    } else {
      Standard({ task: this.task, showDeadline: true })
    }
  }

  @Builder
  checking() {
    ForEach(this.task.submissions?.slice(0, 1) ?? [], (entry: CompletionSubmissionView) => {
      this.proof(entry, true)
    }, (entry: CompletionSubmissionView) => String(entry.proof?.id))
    Standard({ task: this.task, showDeadline: true })
    Row() {
      Text(timestamp(this.task.autoConfirmAt) <= this.now ? '已到自动验收时间，等待系统处理。' :
        clock(this.task.autoConfirmAt) + ' 自动验收').fontColor(Ink.text).fontSize(15).flexShrink(1)
      HelpTip({ message: '提交 24 小时后提醒发布人。48 小时内未处理，系统会自动验收。' })
    }.width('100%')
    if (this.task.myRole === 'REQUESTER' && (this.task.submissions?.length ?? 0) >= 3) {
      Text('已用完两次退回机会。').fontSize(14).fontColor(Ink.gold)
    }
  }

  @Builder
  reviews() {
    SectionTitle({ title: '合作评价' })
    if (!this.model.busy && !this.model.reviews.length && !this.model.relatedError) {
      Text('暂无评价').fontSize(14).fontColor(Ink.muted)
    }
    ForEach(this.model.reviews, (review: ReviewView) => {
      Column({ space: 8 }) {
        Row({ space: 9 }) {
          Text(review.reviewerId === this.app.userId ? '我给对方' : '对方给我').fontColor(Ink.text).fontSize(14)
          Text('★'.repeat(review.rating ?? 0)).fontColor(Ink.gold).fontSize(17)
            .accessibilityText(review.rating + ' 星')
          Text(moment(review.createdAt, this.now)).fontColor(Ink.muted).fontSize(13).textAlign(TextAlign.End)
            .layoutWeight(1)
        }.width('100%')
        if (review.comment) {
          Text(review.comment).fontSize(15).lineHeight(23).fontColor(Ink.secondary)
        }
      }.alignItems(HorizontalAlign.Start).width('100%')
    }, (review: ReviewView) => String(review.id))
  }

  build() {
    Column({ space: 16 }) {
      this.collaboration()
      if (this.task.cancellationReason && !this.task.dispute?.ruling) {
        InfoRow({ label: '取消原因', value: outcome(this.task.cancellationReason) })
      }
      if (settlement(this.task)) {
        Text(settlement(this.task)).fontColor(Ink.text).fontSize(15)
      }
      if (this.task.dispute) {
        Column({ space: 12 }) {
          this.dispute()
        }.width('100%').alignItems(HorizontalAlign.Start).id('dispute-' + this.task.id)
      }
      if (this.task.status === 'IN_PROGRESS') {
        this.working()
      } else if (this.task.status === 'PENDING_CONFIRMATION') {
        this.checking()
      } else if (this.task.status === 'COMPLETED') {
        Column({ space: 12 }) {
          this.reviews()
        }.width('100%').alignItems(HorizontalAlign.Start).id('reviews-' + this.task.id)
      }
      if (this.model.relatedError) {
        Text(this.model.relatedError + '，点击重试').fontColor(Ink.red).fontSize(14)
          .onClick(() => this.model.load(this.app, this.task.id ?? 0))
      }
      this.details()
    }.width('100%').alignItems(HorizontalAlign.Start)
  }
}
