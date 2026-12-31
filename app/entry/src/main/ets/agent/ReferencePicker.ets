import { Campus, issue } from '../business/Campus'
import { Chip, Ink, Notice } from '../ui/Common'
import { Attachment } from './context'
import { categories, key, search, toggle } from './references'

@ComponentV2
export struct ReferencePicker {
  @Require @Param app: Campus
  @Require @Param initial: Attachment[]
  @Event apply: (items: Attachment[]) => void = () => {}
  @Local selected: Attachment[] = []
  @Local items: Attachment[] = []
  @Local parents: Attachment[] = []
  @Local current: string = categories[0]
  @Local query: string = ''
  @Local more: boolean = false
  @Local busy: boolean = false
  @Local error: string = ''
  private page: number = 0
  private request: number = 0
  private keyword: string = ''

  aboutToAppear(): void {
    this.selected = this.initial.slice()
    this.load()
  }

  private async load(append: boolean = false): Promise<void> {
    const request = ++this.request
    this.busy = true
    this.error = ''
    if (!append) {
      this.items = []
      this.page = 0
      this.keyword = this.query
      this.more = false
    }
    try {
      const result = await search(this.app.api, this.current, this.keyword, this.page + 1,
        this.parents[this.parents.length - 1]?.reference)
      if (request !== this.request) return
      this.items = this.items.concat(result.items)
      this.more = result.more
      this.page++
    } catch (error) {
      if (request === this.request) this.error = issue(error as Error)
    } finally {
      if (request === this.request) this.busy = false
    }
  }

  private checked(item: Attachment): boolean {
    return this.selected.some((other: Attachment) => key(other) === key(item))
  }

  @Builder
  row(item: Attachment) {
    Row({ space: 6 }) {
      Row({ space: 10 }) {
        SymbolGlyph(this.checked(item) ? $r('sys.symbol.checkmark_circle_fill') : $r('sys.symbol.circle'))
          .fontSize(20).fontColor([this.checked(item) ? Ink.brand : Ink.muted])
        Text(item.label).layoutWeight(1).fontSize(15).lineHeight(22).fontColor(Ink.text)
          .maxLines(3).textOverflow({ overflow: TextOverflow.Ellipsis })
      }.layoutWeight(1).constraintSize({ minHeight: 46 }).onClick(() => {
        this.selected = toggle(this.selected, item)
      }).accessibilityGroup(true).accessibilitySelected(this.checked(item))
      if (item.reference.type === 'task' || item.reference.type === 'post' ||
        (item.reference.type === 'reply' && this.parents.length === 1)) {
        Button(item.reference.type === 'task' ? '关联记录' : '回复').backgroundColor(Ink.faint)
          .fontSize(14).fontColor(Ink.brand).onClick(() => {
            this.parents.push(item)
            this.load()
          })
      }
    }.width('100%').padding({ top: 5, bottom: 5 })
  }

  build() {
    Column({ space: 10 }) {
      Row() {
        Text('引用业务记录').fontSize(19).fontColor(Ink.text).fontWeight(FontWeight.Bold).layoutWeight(1)
        Button('完成（' + this.selected.length + '）').backgroundColor(Ink.brand).fontSize(14)
          .onClick(() => this.apply(this.selected))
      }.width('100%')
      Scroll() {
        Row({ space: 8 }) {
          ForEach(categories, (category: string) => {
            Chip({ label: category, active: category === this.current, action: () => {
              this.current = category
              this.parents = []
              this.query = ''
              this.load()
            } })
          }, (category: string) => category)
        }
      }.scrollable(ScrollDirection.Horizontal).width('100%').align(Alignment.Start)
      if (this.parents.length) {
        Row({ space: 6 }) {
          Button('返回').fontSize(14).fontColor(Ink.brand).backgroundColor(Ink.soft).onClick(() => {
            this.parents.pop()
            this.load()
          })
          Text(this.parents[this.parents.length - 1]?.label).fontSize(15).fontColor(Ink.secondary).maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis }).layoutWeight(1)
        }.width('100%')
      } else {
        Search({ value: this.query, placeholder: '搜索' + this.current }).searchButton('搜索')
          .onChange((value: string) => { this.query = value }).onSubmit(() => this.load())
      }
      if (!this.items.length) {
        Notice({ busy: this.busy, title: this.error || '暂无可引用的记录', label: this.error ? '重试' : '',
          action: () => this.load() }).layoutWeight(1)
      } else {
        List() {
          ForEach(this.items, (item: Attachment) => {
            ListItem() { this.row(item) }
          }, (item: Attachment) => key(item))
          if (this.more || this.error) {
            ListItem() {
              Button(this.busy ? '正在加载' : this.error ? '重新加载' : '加载更多').width('100%')
                .fontColor(Ink.brand).backgroundColor(Ink.faint).enabled(!this.busy).onClick(() => this.load(true))
            }
          }
        }.width('100%').layoutWeight(1).divider({ strokeWidth: 1, color: Ink.line })
      }
    }.width('100%').height('100%').padding(18).backgroundColor(Ink.paper)
  }
}
