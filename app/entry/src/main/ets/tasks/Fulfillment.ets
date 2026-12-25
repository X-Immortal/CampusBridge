import { Campus, Page } from '../business/Campus'
import { TaskDetailView } from '../business/api'
import { Action, Ink, MenuRow, SectionTitle } from '../ui/Common'
import { Attachments, readUploads } from '../ui/Attachments'
import { DateField, Field } from '../ui/Fields'
import { TaskModel } from './TaskModel'
import { checkResponse, execute, Operation, operations, reasonLimit, ResponseFields, warning, withFiles } from './workflow'

@ComponentV2
export struct Fulfillment {
  @Require @Param app: Campus
  @Require @Param model: TaskModel
  @Require @Param task: TaskDetailView
  @Local show: boolean = false
  @Local more: boolean = false
  @Local op: Operation = Operation.Deliver
  @Local text: string = ''
  @Local deadline: string = ''
  @Local rating: number = 0
  @Local uris: string[] = []
  @Local error: string = ''
  @Local now: number = Date.now()
  private timer: number = -1
  private snapshot: TaskDetailView | undefined = undefined

  aboutToAppear(): void {
    this.timer = setInterval(() => { this.now = Date.now() }, 15000)
  }

  aboutToDisappear(): void {
    clearInterval(this.timer)
  }

  private options(): Operation[] {
    const reviewed = !!this.model.relatedError || this.model.reviews.some(v => v.reviewerId === this.app.userId)
    return operations(this.task, this.app.userId, reviewed, this.now)
  }

  private begin(op: Operation): void {
    this.more = false
    if (this.op !== op) this.reset()
    this.snapshot = this.task
    this.op = op
    this.error = ''
    this.show = true
  }

  private reset(): void {
    this.text = ''
    this.uris = []
    this.deadline = ''
    this.rating = 0
    this.error = ''
  }

  private async submit(): Promise<void> {
    const task = this.snapshot
    const op = this.op
    if (!task || this.model.saving) return
    if (this.task !== task || !operations(task, this.app.userId, false).includes(op)) {
      this.error = '任务已更新，请返回详情核对'
      return
    }
    const fields: ResponseFields = {
      text: this.text.trim(), rating: this.rating, deadline: this.deadline, pictures: this.uris.length
    }
    this.error = checkResponse(task, op, fields)
    if (this.error) return
    const ok = await this.model.perform(this.app, this.getUIContext(), async () => {
      const files = await readUploads(this.uris)
      await execute(this.app.api, task, op, fields, files)
    }, op === Operation.Deliver ? '已提交，等待对方验收' : op === Operation.Confirm ? '已验收，任务完成' : '操作成功')
    if (ok) {
      this.show = false
      this.reset()
    } else {
      this.error = this.model.actionError || '请刷新任务后重试'
    }
  }

  private label(op: Operation): string {
    if (op === Operation.Deliver && this.task.submissions?.length) return '补交完成说明'
    return op
  }

  private messageLabel(): string {
    if (this.op === Operation.Review) return '评语'
    if (this.op === Operation.Deliver) return '完成说明'
    if (this.op === Operation.Evidence) return '材料说明'
    if (this.op === Operation.Decline) return '拒绝理由（选填）'
    return '原因'
  }

  @Builder
  editor() {
    Column({ space: 13 }) {
      SectionTitle({ title: this.label(this.op) })
      Text(warning(this.task, this.op)).width('100%').fontColor(Ink.muted).fontSize(15).lineHeight(23)
      if (this.op === Operation.Extend) {
        DateField({ label: '新交付截止', value: this.deadline, earliest: this.task.deliveryDeadline,
          update: (value: string) => { this.deadline = value } })
      }
      if (this.op === Operation.Review) {
        Row() {
          ForEach([1, 2, 3, 4, 5], (star: number) => {
            SymbolGlyph(star <= this.rating ? $r('sys.symbol.star_fill') : $r('sys.symbol.star'))
              .fontSize(29).fontColor([Ink.gold]).padding(7).accessibilityText(star + ' 星')
              .onClick(() => { this.rating = star })
          })
        }
      }
      if (reasonLimit(this.op) > 0) {
        Field({ label: this.messageLabel(), multiline: true, value: this.text, limit: reasonLimit(this.op),
          update: (v: string) => { this.text = v; this.error = '' } })
      }
      if (withFiles(this.op)) {
        Attachments({ app: this.app, uris: this.uris, label: this.op === Operation.Deliver && this.task.requiresProof ?
          '建议附图' : '图片', update: (values: string[]) => { this.uris = values } })
      }
      if (this.error) {
        Text(this.error).fontSize(14).fontColor(Ink.red).width('100%')
      }
      Row({ space: 10 }) {
        Action({ label: '返回', secondary: true, disabled: this.model.saving,
          action: () => { this.show = false } }).layoutWeight(1)
        Action({ label: this.op === Operation.Review ? '提交评价' : this.label(this.op), busy: this.model.saving,
          danger: this.op === Operation.Agree, action: () => this.submit() }).layoutWeight(1.8)
      }
    }.padding({ left: 19, right: 19, top: 10, bottom: 22 }).width('100%')
  }

  @Builder
  menu() {
    Column() {
      SectionTitle({ title: '任务操作' })
      ForEach(this.options(), (item: Operation) => {
        MenuRow({ title: this.label(item), action: () => this.begin(item) })
      }, (item: Operation) => item)
      if (this.task.status === 'COMPLETED' && this.task.myRole === 'REQUESTER') {
        MenuRow({ title: '重新发布', action: () => {
          this.more = false
          this.show = false
          this.app.open(Page.TaskEdit, { id: this.task.id, text: 'repost' })
        } })
      }
    }.padding({ left: 20, right: 20, top: 12, bottom: 22 }).width('100%')
  }

  @Builder
  sheet() {
    if (this.more) {
      this.menu()
    } else {
      this.editor()
    }
  }

  private contact(): void {
    const owner = this.task.myRole === 'REQUESTER'
    this.app.open(Page.Conversation, { id: owner ? this.task.providerId : this.task.requesterId,
      text: owner ? this.task.providerName : this.task.requesterName, index: this.task.id })
  }

  build() {
    Row({ space: 10 }) {
      Action({ label: '私信', secondary: true, action: () => this.contact() }).layoutWeight(1)
      if (this.options().length > 1 || (this.task.status === 'COMPLETED' && this.task.myRole === 'REQUESTER')) {
        Action({ label: '更多', secondary: true, action: () => {
          this.more = true
          this.show = true
        } }).layoutWeight(1)
      }
      if (this.options().length > 0) {
        Action({ label: this.label(this.options()[0]), secondary: this.options()[0] === Operation.Dispute,
          action: () => this.begin(this.options()[0]) })
          .layoutWeight(2.1)
      }
    }.padding({ left: 16, right: 16, top: 10, bottom: 12 }).width('100%')
      .enabled(!this.model.saving && !this.model.busy)
      .bindSheet($$this.show, this.sheet(), { height: SheetSize.FIT_CONTENT, backgroundColor: Ink.paper, showClose: false })
  }
}
