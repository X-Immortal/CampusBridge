import { Campus, Page } from '../business/Campus'
import { TaskDetailView } from '../business/api'
import { Action, HelpTip, Ink, MenuRow, SectionTitle } from '../ui/Common'
import { Attachments, readUploads } from '../ui/Attachments'
import { DateField, Field, FieldLabel } from '../ui/Fields'
import { TaskModel } from './TaskModel'
import { canExtend, checkResponse, completion, execute, negotiationActions, Operation, operations, primary, reasonLimit,
  ResponseFields, warning, withFiles } from './workflow'

const ratings = ['很不满意', '不满意', '一般', '满意', '很满意']

@ComponentV2
export struct Fulfillment {
  @Require @Param app: Campus
  @Require @Param model: TaskModel
  @Require @Param task: TaskDetailView
  @Event consult: () => void = () => {}
  @Event refresh: () => void = () => {}
  @Local op: Operation = Operation.Deliver
  @Local text: string = ''
  @Local deadline: string = ''
  @Local rating: number = 0
  @Local uris: string[] = []
  @Local error: string = ''
  @Require @Param now: number
  private snapshot: TaskDetailView | undefined = undefined

  private secondary(): Operation[] {
    const options = this.options()
    const main = primary(options).concat(negotiationActions(options))
    return options.filter(item => !main.includes(item))
  }

  private options(): Operation[] {
    const reviewed = !!this.model.relatedError || this.model.reviews.some(v => v.reviewerId === this.app.userId)
    return operations(this.task, this.app.userId, reviewed, this.now)
  }

  @Monitor('model.editing', 'model.operation')
  prepare(): void {
    const op = this.model.operation
    if (!this.model.editing || !op) return
    if (this.op !== op) this.reset()
    this.snapshot = this.task
    this.op = op
    this.error = ''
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
    }, completion[op])
    if (ok) {
      this.model.editing = false
      this.reset()
    } else {
      this.error = this.model.actionError || '请刷新任务后重试'
    }
  }

  private label(op: Operation): string {
    if (op === Operation.Deliver && this.task.submissions?.length) return '补交完成说明'
    return op
  }

  private needsReason(): boolean {
    return this.rating > 0 && this.rating < 3
  }

  private messageLabel(): string {
    if (this.op === Operation.Review) return this.needsReason() ? '差评原因' : '评语'
    if (this.op === Operation.Deliver) return '完成说明'
    if (this.op === Operation.Evidence) return '材料说明'
    if (this.op === Operation.Decline) return '拒绝理由（选填）'
    return '原因'
  }

  @Builder
  editor() {
    Column({ space: 13 }) {
      SectionTitle({ title: this.label(this.op) })
      if (this.op !== Operation.Review) {
        Text(warning(this.task, this.op)).width('100%').fontColor(Ink.muted).fontSize(15).lineHeight(23)
      }
      if (this.op === Operation.Extend) {
        DateField({ label: '新交付截止', value: this.deadline, earliest: this.task.deliveryDeadline,
          update: (value: string) => { this.deadline = value } })
      }
      if (this.op === Operation.Review) {
        Row() {
          FieldLabel({ label: '这次合作怎么样？', mandatory: true })
          HelpTip({ message: '评价会显示在对方的主页上。请通过私信交换联系方式。' })
        }.width('100%')
        Row() {
          ForEach([1, 2, 3, 4, 5], (star: number) => {
            SymbolGlyph(star <= this.rating ? $r('sys.symbol.star_fill') : $r('sys.symbol.star'))
              .fontSize(29).fontColor([Ink.gold]).padding(7).accessibilityText(star + ' 星')
              .onClick(() => { this.rating = star; this.error = '' })
          })
          Text(ratings[this.rating - 1] ?? '').fontSize(14).fontColor(Ink.gold).layoutWeight(1)
            .margin({ left: 8 })
        }.width('100%')
      }
      if (reasonLimit(this.op) > 0) {
        Field({ label: this.messageLabel(), multiline: true, value: this.text, limit: reasonLimit(this.op),
          mandatory: this.op === Operation.Review ? this.needsReason() :
            this.op !== Operation.Evidence && this.op !== Operation.Decline,
          update: (v: string) => { this.text = v; this.error = '' } })
      }
      if (withFiles(this.op)) {
        Attachments({ app: this.app, uris: this.uris, label: this.op === Operation.Deliver && this.task.requiresProof ?
          '建议附图' : '图片', update: (values: string[]) => { this.uris = values } })
      }
      if (this.op === Operation.Review) {
        Text(warning(this.task, this.op)).fontColor(Ink.gold).fontSize(14).width('100%')
      }
      if (this.error) {
        Text(this.error).fontSize(14).fontColor(Ink.red).width('100%')
      }
      Row({ space: 10 }) {
        Action({ label: '返回', secondary: true, disabled: this.model.saving,
          action: () => { this.model.editing = false } }).layoutWeight(1)
        Action({ label: this.op === Operation.Review ? '提交评价' : this.label(this.op), busy: this.model.saving,
          danger: this.op === Operation.Agree, action: () => this.submit() }).layoutWeight(1.8)
      }
    }.padding({ left: 19, right: 19, top: 10, bottom: 22 }).width('100%')
  }

  @Builder
  menu() {
    Column() {
      SectionTitle({ title: '任务操作' })
      ForEach(this.secondary(), (item: Operation) => {
        if (item === Operation.Extend && !canExtend(this.task, this.now)) {
          Text('已达延期上限').fontSize(16).fontColor(Ink.muted).width('100%').height(54)
        } else {
          MenuRow({ title: this.label(item), action: () => this.model.openOperation(item) }).enabled(!this.model.error)
        }
      }, (item: Operation) => item)
      MenuRow({ title: '咨询助手', icon: $r('sys.symbol.wand_and_stars'), action: () => {
        this.model.editing = false
        this.consult()
      } })
      MenuRow({ title: '刷新任务', action: () => {
        this.model.editing = false
        this.refresh()
      } })
      MenuRow({ title: '举报对方', action: () => {
        this.model.editing = false
        const owner = this.task.myRole === 'REQUESTER'
        this.app.report('USER', owner ? this.task.providerId : this.task.requesterId,
          owner ? this.task.providerName : this.task.requesterName)
      } })
      if (this.task.myRole === 'PROVIDER') {
        MenuRow({ title: '举报任务', action: () => {
          this.model.editing = false
          this.app.report('TASK', this.task.id, this.task.title)
        } })
      }
      if ((this.task.status === 'COMPLETED' || this.task.status === 'CANCELLED') && this.task.myRole === 'REQUESTER') {
        MenuRow({ title: '再发类似任务', action: () => {
          this.model.editing = false
          this.app.verified(() => this.app.open(Page.TaskEdit, { id: this.task.id, text: 'repost' }))
        } })
      }
    }.padding({ left: 20, right: 20, top: 12, bottom: 22 }).width('100%')
  }

  @Builder
  sheet() {
    if (!this.model.operation) {
      this.menu()
    } else {
      this.editor()
    }
  }

  build() {
    Column() {
      if (primary(this.options()).length) {
        Divider().color(Ink.line)
        Row({ space: 10 }) {
          ForEach(primary(this.options()), (item: Operation) => {
            Action({ label: this.label(item),
              secondary: item === Operation.Reject,
              action: () => this.model.openOperation(item) }).layoutWeight(1)
          }, (item: Operation) => item)
        }.padding({ left: 16, right: 16, top: 10, bottom: 12 }).width('100%')
          .enabled(!this.model.saving && !this.model.busy && !this.model.error)
      }
    }.width('100%')
      .bindSheet($$this.model.editing, this.sheet(), { height: SheetSize.FIT_CONTENT, backgroundColor: Ink.paper, showClose: false })
  }
}
