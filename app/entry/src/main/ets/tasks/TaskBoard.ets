import { Campus, issue, Page } from '../business/Campus'
import { Feed, Query } from '../discovery/query'
import { Chip, confirmAction, Header, IconButton, Ink, Notice, PublishButton, Sections, toast } from '../ui/Common'
import { Result, Rows, Tail } from '../ui/Rows'
import { TaskReward } from './TaskHeading'
import { Board, latestRecords, records, sortLabels, statusLabels, TaskRecord } from './records'

const empty: string[] = ['暂时没有待办', '还没有发布任务', '还没有接单', '没有保存的草稿', '还没有申请接单']

function options(names: string[]): SelectOption[] {
  return names.map((name: string): SelectOption => ({ value: name }))
}

@ComponentV2
export struct TaskBoard {
  @Require @Param app: Campus
  @Param drafts: boolean = false
  @Param initial: Board | undefined = undefined
  @Local board: Board = Board.Pending
  @Local rows: Rows<TaskRecord> = new Rows<TaskRecord>(15, (row: TaskRecord) => row.applicationId ?? row.id)
  @Local recent: Rows<TaskRecord> = new Rows<TaskRecord>(2)
  @Local keyword: string = ''
  @Local term: string = ''
  @Local sort: number = 0
  @Local stateIndex: number = 0
  @Local deleting: boolean = false

  aboutToAppear(): void {
    this.board = this.drafts ? Board.Drafts : this.initial ?? Board.Pending
    this.load(true)
  }

  @Monitor('app.taskVersion', 'app.profile')
  refresh(): void {
    this.load(true, true)
  }

  @Monitor('app.tab', 'app.foreground', 'app.alertVersion', 'app.minute', 'app.destination')
  resume(): void {
    const top = this.app.paths.getAllPathName().slice(-1)[0]
    const visible = this.drafts ? top === Page.Drafts : this.initial !== undefined ? top === Page.Records :
      this.app.tab === 1 && (!this.app.destination || this.app.split)
    if (visible && this.app.foreground && !this.rows.busy && !this.deleting) this.refresh()
  }

  private load(reset: boolean, keep: boolean = false): void {
    if (!this.app.userId || (this.board === Board.Drafts && !this.app.profile?.verified)) return
    this.rows.load((page: number, size: number): Promise<Result<TaskRecord>> => records(this.app.api, this.board, this.term,
      this.stateIndex, this.sort, page, size), reset, keep).then(() => {
      if (reset && this.board === Board.Pending && !this.rows.busy && !this.rows.items.length &&
        !this.rows.error && this.app.userId) this.loadRecent()
    })
  }

  private loadRecent(): void {
    this.recent.load(async (): Promise<Result<TaskRecord>> => ({ items: await latestRecords(this.app.api.tasks) }), true, true)
  }

  private switchTo(board: Board): void {
    if (this.board === board) return
    this.board = board
    this.stateIndex = 0
    this.sort = 0
    this.keyword = ''
    this.term = ''
    this.filter()
  }

  private filter(): void {
    if (this.initial === undefined && !this.drafts) this.app.closeDetail()
    this.load(true)
  }

  private async remove(row: TaskRecord): Promise<void> {
    if (!row.version || this.deleting || !await confirmAction(this.getUIContext(), '删除草稿？',
      '删除后无法找回“' + row.title + '”。', '删除', '取消', true)) return
    this.deleting = true
    try {
      await this.app.api.tasks.deleteTaskDraft(row.id, row.version)
      this.app.taskVersion++
      toast(this.getUIContext(), '草稿已删除')
    } catch (error) {
      toast(this.getUIContext(), issue(error as Error))
      this.refresh()
    } finally {
      this.deleting = false
    }
  }

  private read(row: TaskRecord): void {
    if (row.unavailable) toast(this.getUIContext(), '任务已不可见')
    else if (this.board === Board.Drafts) this.app.open(Page.TaskEdit, { id: row.id, text: 'draft' })
    else if (this.initial === undefined) this.app.selectDetail(Page.Task, {
      id: row.id, proofId: row.proofId, applicationId: row.applicationId
    })
    else this.app.open(Page.Task, { id: row.id, proofId: row.proofId })
  }

  private findTasks(): void {
    if (this.initial !== undefined) {
      this.app.open(Page.Browse, { query: new Query().select(Feed.Tasks) })
      return
    }
    this.app.findTasks++
    this.app.tab = 0
  }

  private emptyLabel(): string {
    if (this.rows.error) return '重试'
    if (this.term || this.stateIndex) return '清除筛选'
    return this.board === Board.Published || this.board === Board.Drafts ? '发布任务' : '去找任务'
  }

  private emptyAction(): void {
    if (this.rows.error) this.load(true)
    else if (this.term || this.stateIndex) {
      this.keyword = ''
      this.term = ''
      this.stateIndex = 0
      this.filter()
    } else if (this.board === Board.Published || this.board === Board.Drafts) {
      this.app.verified(() => this.app.open(Page.TaskEdit))
    } else this.findTasks()
  }

  @Builder
  filters() {
    Column({ space: 8 }) {
      Search({ value: this.keyword, placeholder: this.board === Board.Drafts ? '搜索草稿' :
        this.board === Board.Applications ? '搜索任务或申请留言' : '搜索任务' })
        .height(40).fontColor(Ink.text).backgroundColor(Ink.faint)
        .onChange((value: string) => {
          this.keyword = value
          if (!value && this.term) {
            this.term = ''
            this.filter()
          }
        })
        .onSubmit(() => {
          this.getUIContext().getFocusController().clearFocus()
          this.term = this.keyword.trim()
          this.filter()
        })
      if (this.board === Board.Accepted || this.board === Board.Applications) {
        Row({ space: 10 }) {
          Chip({ label: '接单记录', active: this.board === Board.Accepted, action: () => this.switchTo(Board.Accepted) })
          Chip({ label: '申请记录', active: this.board === Board.Applications,
            action: () => this.switchTo(Board.Applications) })
        }
      }
      Flex({ wrap: FlexWrap.Wrap, alignItems: ItemAlign.Center, justifyContent: FlexAlign.SpaceBetween }) {
        if (this.board !== Board.Drafts) {
          Select(options(statusLabels(this.board))).value(statusLabels(this.board)[this.stateIndex])
            .selected(this.stateIndex).font({ size: 14 }).fontColor(Ink.text)
            .backgroundColor(Ink.paper).selectedOptionFontColor(Ink.brand)
            .onSelect((value: number) => {
              if (value === this.stateIndex) return
              this.stateIndex = value
              this.filter()
            })
        }
        Select(options(sortLabels(this.board))).value(sortLabels(this.board)[this.sort]).selected(this.sort)
          .font({ size: 14 }).fontColor(Ink.text).backgroundColor(Ink.paper).selectedOptionFontColor(Ink.brand)
          .onSelect((value: number) => {
            if (value === this.sort) return
            this.sort = value
            this.filter()
          })
        Text(this.rows.total + ' 条').fontColor(Ink.muted).fontSize(13)
      }.width('100%')
    }.padding({ left: 16, right: 16, top: 7, bottom: 4 }).alignItems(HorizontalAlign.Start).width('100%')
  }

  @Builder
  draftActions(row: TaskRecord) {
    Row({ space: 16 }) {
      IconButton({ icon: $r('sys.symbol.trash'), label: '删除草稿', diameter: 17, tint: Ink.muted,
        action: () => this.remove(row) })
      Blank()
      if (row.version) {
        Row({ space: 5 }) {
          Image($r('app.media.assistant')).width(17).height(17)
          Text('让助手完善').fontColor(Ink.secondary).fontSize(14)
        }.height(40).onClick(() => this.app.open(Page.Assistant, {
          source: { draftId: row.id, draftVersion: row.version, title: row.title }, focus: 'draft'
        }))
      }
      Button('继续编辑').fontSize(14).fontColor(Ink.brand).fontWeight(FontWeight.Medium).backgroundColor(Ink.soft)
        .height(33).onClick(() => this.read(row))
    }.width('100%').padding({ right: 4 })
  }

  @Builder
  record(row: TaskRecord) {
    Column({ space: 7 }) {
      Row({ space: 8 }) {
        Text(row.title).fontWeight(FontWeight.Bold).fontSize(16).fontColor(Ink.text)
          .maxLines(2).lineHeight(24).lineBreakStrategy(LineBreakStrategy.BALANCED)
          .textOverflow({ overflow: TextOverflow.Ellipsis }).layoutWeight(1)
        if (row.rewardType) {
          TaskReward({ kind: row.rewardType, amount: row.rewardAmount }).margin({ top: 2 })
        }
      }.width('100%').alignItems(VerticalAlign.Top)
      if (this.board === Board.Drafts) {
        if (row.note) {
          Text(row.note).fontColor(Ink.secondary).fontSize(14).lineHeight(21)
            .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis })
        }
        Row({ space: 10 }) {
          Text(row.context).fontSize(13).fontColor(Ink.secondary)
          Text(row.time).fontSize(13).fontColor(Ink.muted).layoutWeight(1).maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
        }.width('100%')
        this.draftActions(row)
      } else {
        if (row.context || row.note) {
          Flex({ wrap: FlexWrap.Wrap, alignItems: ItemAlign.Center }) {
            if (row.context) {
              Text(row.context).fontSize(14).fontColor(Ink.secondary).maxLines(1).lineHeight(21)
                .textOverflow({ overflow: TextOverflow.Ellipsis }).margin({ right: 12 })
            }
            if (row.note) {
              Text(row.note).fontSize(13).fontColor(row.warning ? Ink.gold : Ink.muted).lineHeight(21).maxLines(2).textOverflow({ overflow: TextOverflow.Ellipsis })
            }
          }.width('100%')
        }
        Flex({ wrap: FlexWrap.Wrap, alignItems: ItemAlign.Center, justifyContent: FlexAlign.SpaceBetween }) {
          if (row.time) {
            Row({ space: 5 }) {
              if (row.due) {
                SymbolGlyph($r('sys.symbol.clock')).fontSize(14).fontColor([Ink.gold])
              }
              Text(row.time).fontColor(row.due ? Ink.gold : Ink.muted).fontSize(13).flexShrink(1)
            }.margin({ right: 6 })
          }
          if (row.action) {
            Row({ space: 3 }) {
              Text(row.status).fontWeight(FontWeight.Medium).fontColor(Ink.brand).fontSize(14)
              SymbolGlyph($r('sys.symbol.chevron_right')).fontSize(12).fontColor([Ink.brand])
            }.padding({ top: 7, bottom: 7, left: 13, right: 9 }).backgroundColor(Ink.soft).borderRadius(21)
          } else {
            Text(row.status).fontSize(14).fontWeight(FontWeight.Medium).fontColor(row.status === '已完成' ?
              Ink.green : row.due ? Ink.brand : Ink.secondary).lineHeight(24)
          }
        }.width('100%').margin({ top: 2 })
      }
    }.width('100%').alignItems(HorizontalAlign.Start).padding({ top: 14, bottom: 12, left: 15, right: 15 })
      .backgroundColor(this.app.split && this.app.selection?.id === row.id &&
        this.app.selection?.applicationId === row.applicationId ? Ink.soft : Ink.paper)
      .borderRadius(15).onClick(() => this.read(row))
  }

  @Builder
  noPending() {
    Scroll() {
      Column({ space: 10 }) {
        if (!this.recent.items.length && !this.recent.error) {
          Image($r('app.media.paper_boat')).width(180).height(100).objectFit(ImageFit.Contain)
        }
        Text('暂无待处理任务').fontWeight(FontWeight.Bold).fontSize(20).fontColor(Ink.text).margin({ bottom: 10 })
        if (this.recent.error) {
          Text(this.recent.error + '，点击重试').fontColor(Ink.red).fontSize(14).height(44)
            .onClick(() => this.loadRecent())
        } else if (this.recent.items.length) {
          Text('最近的接单和发布').fontColor(Ink.muted).fontSize(15).width('100%').padding({ left: 17 })
          ForEach(this.recent.items, (item: TaskRecord) => {
            Column() {
              Divider().color(Ink.line)
              this.record(item)
            }
          }, (item: TaskRecord) => this.recent.revision + ':' + item.id)
        } else {
          Button('去找任务').backgroundColor(Ink.brand).fontColor(Ink.paper).height(44).fontSize(15)
            .onClick(() => this.findTasks())
        }
        if (this.recent.items.length || this.recent.error) {
          Row({ space: 20 }) {
            Text('查看接单记录').height(44).fontColor(Ink.brand).fontSize(15).onClick(() => this.switchTo(Board.Accepted))
            Text('查看发布记录').height(44).fontColor(Ink.brand).fontSize(15).onClick(() => this.switchTo(Board.Published))
          }
        }
      }.width('100%').padding({ top: 28, bottom: 44 })
    }.width('100%').layoutWeight(1)
  }

  @Builder
  list() {
    if (this.board === Board.Pending && !this.rows.busy && !this.rows.items.length && !this.rows.error && !this.recent.busy) {
      this.noPending()
    } else if (!this.rows.items.length) {
      Notice({ skeleton: 'list',
        title: this.rows.error || (this.term || this.stateIndex ? '没有符合条件的记录' : empty[this.board]),
        busy: this.rows.busy || (this.board === Board.Pending && this.recent.busy),
        illustration: this.rows.error ? undefined : $r('app.media.paper_boat'), label: this.emptyLabel(),
        action: () => this.emptyAction() }).layoutWeight(1)
    } else {
      Refresh({ refreshing: $$this.rows.refreshing }) {
        List({ space: 10 }) {
          ForEach(this.rows.items, (item: TaskRecord) => {
            ListItem() {
              this.record(item)
            }
          }, (item: TaskRecord, i: number) => this.rows.revision + ':' + i + ':' + item.id)
          ListItem() {
            Tail({ busy: this.rows.busy, more: this.rows.items.length < this.rows.total,
              error: this.rows.error, next: () => this.load(false) })
          }
        }.padding({ left: 11, right: 11 }).contentStartOffset(10).scrollBar(BarState.Off)
          .backgroundColor(Ink.faint)
          .onReachEnd(() => this.load(false)).width('100%').height('100%')
      }.layoutWeight(1).onRefreshing(() => {
        this.refresh()
        this.app.refreshCounts()
      })
    }
  }

  build() {
    Column() {
      if (this.drafts || this.initial !== undefined) {
        Header({ title: this.drafts ? '草稿箱' : '我的任务', app: this.app, label: '发任务',
          action: () => this.app.verified(() => this.app.open(Page.TaskEdit)) })
      } else {
        Row() {
          Text('我的任务').fontSize(23).fontWeight(FontWeight.Bold).fontColor(Ink.text).layoutWeight(1)
          PublishButton({ label: '发任务', action: () => this.app.verified(() => this.app.open(Page.TaskEdit)) })
        }.padding({ left: 18, right: 16 }).height(54).width('100%')
      }
      if (!this.drafts) {
        Sections({ labels: ['待我处理', '我发布的', '我参与的', '草稿箱'], counts: [this.app.tasks],
          selected: this.board === Board.Applications ? Board.Accepted : this.board,
          change: (i: number) => this.switchTo(i) }).padding({ left: 4, right: 7 })
      }
      if (this.board === Board.Drafts && !this.app.profile?.verified) {
        Notice({ title: '校园实名后可保存草稿', illustration: $r('app.media.campus_pass'), label: '去实名',
          action: () => this.app.open(Page.Verification) })
      } else {
        if (this.board !== Board.Pending) {
          this.filters()
        }
        this.list()
      }
    }.width('100%').height('100%')
  }
}
