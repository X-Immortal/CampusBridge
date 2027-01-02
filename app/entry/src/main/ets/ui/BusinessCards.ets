import { A2UIComponent, A2UIComponentProps, AGenUI, CustomView } from '@agenui/agenui'
import { Cooperation } from '../account/ProfileContent'
import { matches } from '../agent/approval'
import { ReviewPanel } from '../agent/ReviewPanel'
import { ReviewSession } from '../agent/ReviewSession'
import { DraftCard } from '../agent/DraftCard'
import { AssistantField } from './AssistantField'
import { AssistantContent } from './AssistantContent'
import { CardData, cardData, cardEvent, ContentState, contentState, Control, controlState, customCards,
  FieldValue, TaskBrief, taskBrief } from '../agent/cards'
import { TaskCandidateView, TaskDetailView, UserHomepageView } from '../business/api'
import { Campus, issue, Page } from '../business/Campus'
import { clock } from '../business/format'
import { FeedCard } from '../discovery/FeedCard'
import { CandidateIdentity } from '../tasks/Recruitment'
import { stage, timing } from '../tasks/workflow'
import { Avatar, Ink, SectionTitle } from './Common'

type UpdateField = (id: string, path: string, value: FieldValue) => void

interface Host {
  update: UpdateField
  app?: Campus
  review?: ReviewSession
  action: (event: string) => void
}

const hosts: Map<number, Host> = new Map()

@ObservedV2
class Binding {
  @Trace field?: Control
  @Trace content?: ContentState
  @Trace data: CardData = { tasks: [], hasMore: false, applicationIds: [] }
  readonly host?: Host
  readonly type: string
  readonly surface: string
  readonly component: string

  constructor(instance: number, surface: string, component: string, type: string) {
    this.host = hosts.get(instance)
    this.type = type
    this.surface = surface
    this.component = component
  }

  more(): void {
    this.host?.action(cardEvent(this.surface, this.component, 'load_more_tasks'))
  }
}

@ComponentV2
struct TaskRow {
  @Require @Param app: Campus
  @Require @Param brief: TaskBrief

  build() {
    Column() {
      FeedCard({ app: this.app, item: this.brief.item, hideAuthor: true, status: this.brief.status })
      if (this.brief.reason) {
        Text(this.brief.reason).fontColor(Ink.secondary).lineHeight(20).fontSize(13)
          .width('100%').padding({ left: 16, right: 16, bottom: 14 })
      }
    }.width('100%')
  }
}

@ComponentV2
struct BusinessCard {
  @Require @Param app: Campus
  @Require @Param binding: Binding
  @Local detail: TaskDetailView | undefined = undefined
  @Local task: TaskBrief | undefined = undefined
  @Local person: UserHomepageView | undefined = undefined
  @Local candidates: TaskCandidateView[] = []
  @Local busy: boolean = false
  @Local error: string = ''
  private request: number = 0

  aboutToAppear(): void {
    this.load()
  }

  @Monitor('binding.data', 'app.taskVersion')
  async load(): Promise<void> {
    const data = this.binding.data
    const kind = this.binding.type
    const request = ++this.request
    this.error = ''
    this.busy = true
    try {
      if (kind === 'UserCreditBadge' && data.userId) {
        const person = (await this.app.api.profile.getUserHomepage(data.userId)).data.data
        if (request === this.request) this.person = person
      } else if (kind === 'ApplicantComparison' && data.taskId) {
        const items = (await this.app.api.applications.listApplications(data.taskId)).data.data ?? []
        if (request === this.request) this.candidates = items.filter((person: TaskCandidateView) =>
          person.status === 'PENDING' && (!data.applicationIds.length ||
          data.applicationIds.includes(person.applicationId ?? '')))
      } else if ((kind === 'FulfillmentTracker' || kind === 'TaskCard') && data.taskId) {
        const detail = (await this.app.api.tasks.getTaskDetail(data.taskId)).data.data
        if (request === this.request) {
          this.detail = detail
          this.task = taskBrief(detail)
        }
      }
    } catch (error) {
      if (request !== this.request) return
      this.error = issue(error as Error)
      this.detail = undefined
      this.task = undefined
      this.person = undefined
      this.candidates = []
    } finally {
      if (request === this.request) this.busy = false
    }
  }

  @Builder
  credit() {
    Column({ space: 10 }) {
      Row({ space: 10 }) {
        Avatar({ name: this.person?.nickname ?? '', url: this.person?.avatarUrl })
        Text(this.person?.nickname).fontColor(Ink.text).fontWeight(FontWeight.Medium).fontSize(16).layoutWeight(1)
        Text('查看主页').fontColor(Ink.brand).fontSize(14)
      }.width('100%').onClick(() => this.app.open(Page.Profile, { id: this.person?.userId }))
      if (this.person?.reviewSummary) {
        Cooperation({ summary: this.person.reviewSummary })
      }
    }.width('100%').padding(14)
  }

  @Builder
  comparison() {
    Column({ space: 12 }) {
      SectionTitle({ title: '接单申请（' + this.candidates.length + '）', more: '查看全部',
        action: () => this.app.open(Page.Task, { id: this.binding.data.taskId }) })
      if (!this.candidates.length) {
        Text('当前没有可选的申请').fontSize(14).fontColor(Ink.muted)
      }
      ForEach(this.candidates, (person: TaskCandidateView) => {
        Column({ space: 7 }) {
          Row({ space: 6 }) {
            CandidateIdentity({ person: person }).layoutWeight(1)
              .onClick(() => this.app.open(Page.Profile, { id: person.applicantId }))
            Button('核对申请').fontSize(13).fontColor(Ink.brand).backgroundColor(Ink.soft)
              .onClick(() => this.app.open(Page.Task, {
                id: this.binding.data.taskId, applicationId: person.applicationId
              }))
          }.width('100%')
          if (person.message) {
            Text(person.message).fontColor(Ink.text).fontSize(15).lineHeight(23)
          }
          Text(clock(person.createdAt)).fontColor(Ink.muted).fontSize(12)
        }.width('100%').alignItems(HorizontalAlign.Start)
      }, (person: TaskCandidateView) => String(person.applicationId))
    }.width('100%').padding(14).alignItems(HorizontalAlign.Start)
  }

  @Builder
  tracker() {
    Column({ space: 8 }) {
      SectionTitle({ title: this.detail ? stage(this.detail, this.app.userId, Date.now()) : '履约进度',
        more: '履约详情', action: () => this.app.open(Page.Task, {
          id: this.binding.data.taskId, proofId: this.detail?.submissions?.[0]?.proof?.id
        }) })
      Text(this.detail?.title).fontSize(16).lineHeight(23).fontColor(Ink.text)
      if (this.detail?.status === 'PENDING_CONFIRMATION') {
        Text('自动验收时间 · ' + clock(this.detail.autoConfirmAt)).fontSize(14).fontColor(Ink.secondary)
      } else if (this.detail?.status === 'IN_PROGRESS') {
        Text(timing(this.detail, this.app.userId, Date.now())).fontSize(14).fontColor(Ink.secondary)
        if (this.detail.submissions?.[0]?.proof?.rejectReason) {
          Text('退回原因 · ' + this.detail.submissions[0].proof?.rejectReason).fontSize(14).fontColor(Ink.red)
        }
      }
    }.width('100%').padding(14).alignItems(HorizontalAlign.Start)
  }

  build() {
    Column() {
      if (this.binding.type === 'ApprovalConfirmPanel') {
        if (this.binding.host?.review?.current && matches(this.binding.host.review.current, this.binding.surface,
          this.binding.data.interruptId, this.binding.data.approvalId)) {
          ReviewPanel({ session: this.binding.host.review, value: this.binding.host.review.current })
        } else {
          Text('正在核对待确认操作…').fontSize(14).fontColor(Ink.muted).padding(14)
        }
      } else if (this.binding.type === 'TaskDraftEditor' && this.binding.data.draftId) {
        DraftCard({ app: this.app, draftId: this.binding.data.draftId, version: this.binding.data.draftVersion })
      } else if (this.binding.type === 'TaskList') {
        ForEach(this.binding.data.tasks, (brief: TaskBrief, index: number) => {
          if (index > 0) {
            Divider().color(Ink.line)
          }
          TaskRow({ app: this.app, brief: brief })
        }, (brief: TaskBrief) => JSON.stringify(brief))
        if (!this.binding.data.tasks.length) {
          Text('没有匹配的任务').fontColor(Ink.muted).fontSize(14).padding(16)
        }
        if (this.binding.data.hasMore) {
          Button('继续查看').fontColor(Ink.brand).backgroundColor(Color.Transparent)
            .fontSize(15).onClick(() => this.binding.more())
        }
      } else if (this.binding.type === 'TaskCard' && (this.task || this.binding.data.tasks.length)) {
        TaskRow({ app: this.app, brief: this.task ?? this.binding.data.tasks[0] })
      } else if (this.person && this.binding.type === 'UserCreditBadge') {
        this.credit()
      } else if (this.detail && this.binding.type === 'FulfillmentTracker') {
        this.tracker()
      } else if (this.busy) {
        LoadingProgress().color(Ink.brand).width(24).height(24).margin(12)
      } else if (!this.error && this.binding.type === 'ApplicantComparison' && this.binding.data.taskId) {
        this.comparison()
      } else if (!this.error) {
        Text('暂时无法查看这条记录').fontColor(Ink.muted).fontSize(14).padding(14)
      }
      if (this.error) {
        Text(this.error + '，点击重试').fontSize(14).fontColor(Ink.red).padding(14).onClick(() => this.load())
      }
    }.width('100%').border({ width: 0.8, color: Ink.line, radius: 15 }).backgroundColor(Ink.paper)
  }
}

@ComponentV2
struct CardContent {
  @Require @Param binding: Binding

  build() {
    if (this.binding.content) {
      AssistantContent({ content: this.binding.content, app: this.binding.host?.app })
    } else if (this.binding.field) {
      AssistantField({ field: this.binding.field, update: (value: FieldValue) => {
        if (this.binding.field?.path) this.binding.host?.update(this.binding.surface, this.binding.field.path, value)
      } })
    } else if (this.binding.host?.app) {
      BusinessCard({ app: this.binding.host.app, binding: this.binding })
    } else {
      Column({ space: 6 }) {
        Text('互助任务').fontColor(Ink.brand).fontSize(13)
        Text(this.binding.data.tasks[0]?.item.title).fontSize(17).fontWeight(FontWeight.Medium)
      }.alignItems(HorizontalAlign.Start).padding(16).width('100%').backgroundColor(Ink.soft).borderRadius(12)
    }
  }
}

@Builder
function buildCard(view: CustomView) {
  // 外层由 AGenUI 分配高度，内层按可用宽度测出完整正文并通知引擎。
  Scroll() {
    CardContent({ binding: (view as CardNode).binding })
      .onAreaChange((_oldArea, area) => {
        (view as CardNode).measure(Number(area.height), Number(area.width))
      })
  }.width('100%').scrollBar(BarState.Off).enableScrollInteraction(false)
    .onSizeChange((_old, next) => {
      if (Number(next.height) === 0) (view as CardNode).remeasure(Number(next.width))
    })
}

class CardNode extends A2UIComponent {
  readonly binding: Binding
  private width: number = 0
  private height: number = 0

  constructor(surface: string, id: string, type: string, ptr: bigint, instance: number) {
    super(surface, id, type, ptr, wrapBuilder<[CustomView]>(buildCard), instance)
    this.binding = new Binding(instance, surface, id, type)
  }

  measure(height: number, width: number): void {
    if (!width || !height || (this.width === width && this.height === height)) return
    this.width = width
    this.height = height
    this.reportContentHeight(height, width)
  }

  // 引擎重置高度时，仅同宽的容器能复用测量值。折叠换行后由正文上报新的宽高。
  remeasure(width: number): void {
    if (this.height && Math.abs(width - this.width) < 0.5) this.reportContentHeight(this.height, this.width)
  }

  protected onUpdateProperties(properties: A2UIComponentProps): void {
    if (this.binding.type === 'CampusContent') {
      this.binding.content = contentState(properties)
      return
    }
    if (this.binding.type === 'CampusField') {
      this.binding.field = controlState(properties)
      return
    }
    const data = cardData(this.binding.type, properties)
    if (JSON.stringify(data) !== JSON.stringify(this.binding.data)) this.binding.data = data
  }
}

let registered: boolean = false

export function attachCards(instance: number, app: Campus | undefined, review: ReviewSession | undefined,
  action: (event: string) => void, update: UpdateField): void {
  hosts.set(instance, { app, review, action, update })
  if (registered) return
  registered = true
  AGenUI.registerDeepParseProperty('Button', 'action')
  customCards.concat('CampusField', 'CampusContent').forEach((name: string) => {
    AGenUI.registerComponent(name, (surface: string, id: string, type: string, ptr: bigint, instance: number) =>
      new CardNode(surface, id, type, ptr, instance))
  })
}

export function detachCards(instance: number): void {
  hosts.delete(instance)
}
