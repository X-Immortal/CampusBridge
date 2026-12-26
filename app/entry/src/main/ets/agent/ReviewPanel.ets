import { Action, InfoRow, Ink, SectionTitle } from '../ui/Common'
import { confirmLabel, Proposal, reviewRows, ReviewRow, reviewTitle } from './approval'
import { ReviewSession, ReviewState } from './ReviewSession'

@ComponentV2
export struct ReviewPanel {
  @Require @Param session: ReviewSession
  @Require @Param value: Proposal

  private link(): string {
    const data = this.value.approval.summary
    if (this.session.state === ReviewState.Uncertain) return '查看记录'
    if (data.draftId) return '查看草稿'
    if (data.proofId) return '履约详情'
    if (data.postId) return '查看帖子'
    if (data.applicationId && !data.taskId && !this.session.checked?.target.taskId) return '申请记录'
    if (data.taskId || this.session.checked?.target.taskId) return '任务详情'
    return ''
  }

  @Builder
  buttons() {
    Row({ space: 10 }) {
      Action({ label: this.session.state === ReviewState.Stale ? '结束本次操作' : '不执行', secondary: true,
        action: () => this.session.decide(this.value, false) }).layoutWeight(1)
      if (this.session.state === ReviewState.Ready) {
        if (this.session.needsProof(this.value)) {
          Action({ label: '核对凭证图片', action: () => this.session.view(this.value) }).layoutWeight(1.4)
        } else {
          Action({ label: confirmLabel(this.value.approval), danger: this.value.approval.actionName === 'delete_task_draft',
            action: () => this.session.decide(this.value, true) }).layoutWeight(1.4)
        }
      } else {
        Action({ label: '重新核对', action: this.session.refresh }).layoutWeight(1)
      }
    }.width('100%').margin({ top: 8 })
  }

  build() {
    Column({ space: 5 }) {
      SectionTitle({ title: reviewTitle(this.value.approval) || '核对操作', more: this.link(),
        action: () => this.session.view(this.value) })
      if (this.session.state === ReviewState.Uncertain) {
        Text('结果待核对，请先查看业务记录。').fontSize(15).lineHeight(22).fontColor(Ink.gold)
        Action({ label: '重新查询', secondary: true, action: this.session.refresh })
      } else if (this.session.state === ReviewState.Stale) {
        Text(this.session.checked?.stale).fontSize(15).lineHeight(22).fontColor(Ink.gold)
        this.buttons()
      } else {
        ForEach(this.session.checked?.context ?? [], (row: ReviewRow) => {
          InfoRow({ label: row.label, value: row.value })
        }, (row: ReviewRow) => row.label + row.value)
        ForEach(reviewRows(this.value.approval), (row: ReviewRow) => {
          InfoRow({ label: row.label, value: row.value })
        }, (row: ReviewRow) => row.label + row.value)
        Text(this.value.approval.riskSummary).fontSize(14).lineHeight(22).fontColor(Ink.gold).margin({ top: 4 })
        if (this.session.state === ReviewState.Checking || this.session.state === ReviewState.Sending) {
          Row({ space: 7 }) {
            LoadingProgress().color(Ink.brand).width(20).height(20)
            Text(this.session.state === ReviewState.Sending ? '正在提交' : '正在核对最新状态')
              .fontColor(Ink.muted).fontSize(14)
          }.height(42)
        } else {
          if (this.session.state === ReviewState.Failed) {
            Text('暂时无法核实当前状态，请重新查询。').fontSize(14).fontColor(Ink.red)
          }
          this.buttons()
        }
      }
    }.width('100%').padding(14).alignItems(HorizontalAlign.Start)
  }
}
