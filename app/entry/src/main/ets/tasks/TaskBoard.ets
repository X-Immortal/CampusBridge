import { Campus, issue, Page } from '../business/Campus'
import { Chip, confirmAction, Header, IconButton, Ink, Notice, Sections, toast } from '../ui/Common'
import { Result, Rows, Tail } from '../ui/Rows'
import { Board, records, sortLabels, statusLabels, TaskRecord } from './records'

const empty: string[] = ['暂时没有待办', '还没有发布任务', '还没有接单', '没有保存的草稿', '还没有申请接单']

function options(names: string[]): SelectOption[] {
  return names.map((name: string): SelectOption => ({ value: name }))
}

@ComponentV2
export struct TaskBoard {
  @Require @Param app: Campus
  @Param drafts: boolean = false
  @Local board: Board = Board.Pending
  @Local rows: Rows<TaskRecord> = new Rows<TaskRecord>()
  @Local keyword: string = ''
  @Local term: string = ''
  @Local sort: number = 0
  @Local stateIndex: number = 0
  @Local deleting: boolean = false

  aboutToAppear(): void {
    this.board = this.drafts ? Board.Drafts : Board.Pending
    this.load(true)
  }

  @Monitor('app.taskVersion', 'app.profile')
  refresh(): void {
    this.load(true, true)
  }

  @Monitor('app.tab')
  resume(): void {
    if (this.app.tab === 1 && !this.drafts && !this.rows.busy) this.refresh()
  }

  private load(reset: boolean, keep: boolean = false): void {
    if (!this.app.userId || (this.board === Board.Drafts && !this.app.profile?.verified)) return
    this.rows.load((page: number): Promise<Result<TaskRecord>> => records(this.app.api, this.board, this.term,
      this.stateIndex, this.sort, page), reset, keep)
  }

  private switchTo(board: Board): void {
    this.board = board
    this.stateIndex = 0
    this.sort = 0
    this.keyword = ''
    this.term = ''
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
    else this.app.open(Page.Task, { id: row.id })
  }

  @Builder
  filters() {
    Column({ space: 8 }) {
      Search({ value: this.keyword, placeholder: this.board === Board.Drafts ? '搜索草稿' : '搜索当前记录' })
        .height(40).fontColor(Ink.text).backgroundColor(Ink.faint)
        .onChange((value: string) => {
          this.keyword = value
          if (!value && this.term) {
            this.term = ''
            this.load(true)
          }
        })
        .onSubmit(() => {
          this.getUIContext().getFocusController().clearFocus()
          this.term = this.keyword.trim()
          this.load(true)
        })
      if (this.board === Board.Accepted || this.board === Board.Applications) {
        Row({ space: 10 }) {
          Chip({ label: '接单记录', active: this.board === Board.Accepted, action: () => this.switchTo(Board.Accepted) })
          Chip({ label: '申请记录', active: this.board === Board.Applications,
            action: () => this.switchTo(Board.Applications) })
        }
      }
      Row({ space: 9 }) {
        if (this.board !== Board.Drafts) {
          Select(options(statusLabels(this.board))).value(statusLabels(this.board)[this.stateIndex])
            .selected(this.stateIndex).font({ size: 14 }).fontColor(Ink.text)
            .backgroundColor(Ink.paper).selectedOptionFontColor(Ink.brand)
            .onSelect((value: number) => { this.stateIndex = value; this.load(true) })
        }
        Select(options(sortLabels(this.board))).value(sortLabels(this.board)[this.sort]).selected(this.sort)
          .font({ size: 14 }).fontColor(Ink.text).backgroundColor(Ink.paper).selectedOptionFontColor(Ink.brand)
          .onSelect((value: number) => { this.sort = value; this.load(true) })
        Blank()
        Text(this.rows.total + ' 条').fontColor(Ink.muted).fontSize(13)
      }.width('100%')
    }.padding({ left: 16, right: 16, top: 13, bottom: 4 }).alignItems(HorizontalAlign.Start).width('100%')
  }

  @Builder
  record(row: TaskRecord) {
    Column({ space: 8 }) {
      Row() {
        Text(row.status).fontColor(Ink.brand).fontSize(14).fontWeight(FontWeight.Medium)
        Blank()
        Text(row.reward).fontColor(Ink.gold).fontSize(16).fontWeight(FontWeight.Bold)
      }.width('100%')
      Text(row.title).fontWeight(FontWeight.Bold).fontSize(18).fontColor(Ink.text)
        .maxLines(2).lineHeight(24).textOverflow({ overflow: TextOverflow.Ellipsis })
      if (row.context) {
        Text(row.context).fontColor(Ink.muted).fontSize(14).lineHeight(21).maxLines(2)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
      }
      Row() {
        Text(row.time).fontColor(this.board === Board.Pending ? Ink.gold : Ink.muted).fontSize(13).layoutWeight(1)
        if (this.board === Board.Drafts) {
          IconButton({ icon: $r('sys.symbol.trash'), label: '删除草稿', diameter: 18, tint: Ink.muted,
            action: () => this.remove(row) })
        } else if (!row.unavailable) {
          SymbolGlyph($r('sys.symbol.chevron_right')).fontSize(14).fontColor([Ink.muted])
        }
      }.width('100%')
    }.width('100%').alignItems(HorizontalAlign.Start).padding(17).onClick(() => this.read(row))
  }

  @Builder
  list() {
    if (!this.rows.items.length) {
      Notice({ title: this.rows.error || (this.term || this.stateIndex ? '没有符合条件的记录' : empty[this.board]),
        busy: this.rows.busy, icon: $r('sys.symbol.doc_text'), label: this.rows.error ? '重试' : '刷新',
        action: () => this.load(true) })
    } else {
      Refresh({ refreshing: $$this.rows.refreshing }) {
        List() {
          ForEach(this.rows.items, (item: TaskRecord) => {
            ListItem() {
              this.record(item)
            }
          }, (item: TaskRecord, i: number) => this.rows.revision + ':' + i + ':' + item.id)
          ListItem() {
            Tail({ busy: this.rows.busy, more: this.rows.items.length < this.rows.total,
              error: this.rows.error, next: () => this.load(false) })
          }
        }.divider({ color: Ink.line, strokeWidth: 0.6, startMargin: 17, endMargin: 17 })
          .onReachEnd(() => this.load(false)).width('100%').height('100%')
      }.layoutWeight(1).onRefreshing(() => {
        this.refresh()
        this.app.refreshCounts()
      })
    }
  }

  build() {
    Column() {
      Header({ title: this.drafts ? '草稿箱' : '任务', app: this.drafts ? this.app : undefined, label: '发任务',
        icon: $r('sys.symbol.square_and_pencil'), action: () => this.app.verified(() => this.app.open(Page.TaskEdit)) })
      if (!this.drafts) {
        Sections({ labels: ['待我处理', '我发布的', '我参与的', '草稿箱'],
          selected: this.board === Board.Applications ? Board.Accepted : this.board,
          change: (i: number) => this.switchTo(i) })
        Divider().color(Ink.line)
      }
      if (this.board === Board.Drafts && !this.app.profile?.verified) {
        Notice({ title: '校园实名后可保存草稿', icon: $r('sys.symbol.checkmark_shield'), label: '去实名',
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
