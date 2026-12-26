import { TaskDraftView } from '../business/api'
import { Campus, issue, Page, Route } from '../business/Campus'
import { category, clock, reward } from '../business/format'
import { ServiceError } from '../business/session'
import { draft, draftGaps, fromTask } from '../tasks/form'
import { TaskEdit } from '../tasks/TaskEdit'
import { Action, InfoRow, Ink, SectionTitle } from '../ui/Common'

@ComponentV2
export struct DraftCard {
  @Require @Param app: Campus
  @Require @Param draftId: number
  @Param version: number | undefined = undefined
  @Local saved?: TaskDraftView
  @Local gaps: string[] = []
  @Local error: string = ''
  @Local absent: boolean = false
  @Local editing: boolean = false
  private route: Route = { text: 'draft' }
  private request: number = 0

  aboutToAppear(): void {
    this.refresh()
  }

  @Monitor('app.taskVersion', 'draftId', 'version')
  async refresh(): Promise<void> {
    const request = ++this.request
    this.error = ''
    this.absent = false
    if (this.saved?.id !== this.draftId) this.saved = undefined
    try {
      const saved = (await this.app.api.tasks.getTaskDraft(this.draftId)).data.data
      if (request !== this.request) return
      this.saved = saved
      this.gaps = saved ? draftGaps(draft(fromTask(saved))) : []
      this.absent = !saved
    } catch (error) {
      if (request !== this.request) return
      this.saved = undefined
      this.absent = error instanceof ServiceError && error.status === 404
      this.error = issue(error as Error)
    }
  }

  @Builder
  supplement() {
    TaskEdit({ app: this.app, route: this.route, supplement: true, close: () => { this.editing = false } })
  }

  build() {
    Column({ space: 8 }) {
      if (this.saved) {
        SectionTitle({ title: this.saved.title || '未命名草稿', more: '完整编辑',
          action: () => this.app.open(Page.TaskEdit, { id: this.draftId, text: 'draft' }) })
        Text((this.version && this.version !== this.saved.draftVersion ? '草稿已更新' : '草稿') +
          ' · ' + clock(this.saved.updatedAt)).fontSize(13).fontColor(Ink.muted)
        if (this.saved.description) {
          Text(this.saved.description).fontSize(15).fontColor(Ink.text).lineHeight(22).maxLines(4)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
        }
        if (this.saved.category || this.saved.campus || this.saved.location) {
          Text([category(this.saved.category), this.saved.campus, this.saved.location].filter(Boolean).join(' · '))
            .fontSize(14).lineHeight(21).fontColor(Ink.secondary)
        }
        if (this.saved.completionStandard) {
          InfoRow({ label: '验收要求', value: this.saved.completionStandard })
        }
        if (this.saved.deadline) {
          InfoRow({ label: '招募截止', value: clock(this.saved.deadline) })
        }
        if (this.saved.deliveryDeadline) {
          InfoRow({ label: '交付截止', value: clock(this.saved.deliveryDeadline) })
        }
        if (this.saved.rewardType) {
          InfoRow({ label: '任务报酬', value: reward(this.saved.rewardType, this.saved.rewardAmount), tint: Ink.gold })
        }
        if (this.gaps.length) {
          Text('待补充或调整 · ' + this.gaps.join('、')).fontSize(14).lineHeight(22).fontColor(Ink.gold)
          Action({ label: '补充草稿', secondary: true, action: () => {
            this.route = { id: this.draftId, text: 'draft' }
            this.editing = true
          } })
        }
      } else if (this.absent) {
        Text('草稿已发布或删除').fontSize(15).fontColor(Ink.muted)
        Text('查看草稿箱').fontColor(Ink.brand).height(36).fontSize(14).onClick(() => this.app.open(Page.Drafts))
      } else if (this.error) {
        Text(this.error + '，点击重试').fontSize(14).fontColor(Ink.red).onClick(() => this.refresh())
      } else {
        LoadingProgress().color(Ink.brand).width(24).height(24)
      }
    }.width('100%').padding(14).alignItems(HorizontalAlign.Start)
      .bindSheet($$this.editing, this.supplement(), {
        height: SheetSize.LARGE, backgroundColor: Ink.paper, showClose: false,
        onWillDismiss: (event: DismissSheetAction) => {
          if (!this.app.leaveChecks.get(this.route)?.()) event.dismiss()
        }
      })
  }
}
