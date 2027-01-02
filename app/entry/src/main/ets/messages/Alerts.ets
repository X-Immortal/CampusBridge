import { NotificationView } from '../business/api'
import { Campus, issue, Page } from '../business/Campus'
import { apiOrigin } from '../business/Platform'
import { Avatar, confirmAction, Ink, Notice, toast } from '../ui/Common'
import { addVisitMarks, categories, highlighted, needsRead, noticeLine, NoticeLine } from './presentation'

@ComponentV2
struct AlertItem {
  @Require @Param app: Campus
  @Require @Param line: NoticeLine
  @Require @Param dot: boolean
  @Event open: (compose: boolean) => void = () => {}
  @Event follow: () => void = () => {}
  @Event remove: () => void = () => {}

  private following(): boolean {
    const actor = this.line.notice.actor
    return this.app.following.get(actor?.id ?? '') ?? !!actor?.following
  }

  @Builder
  badge() {
    if (this.line.notice.actor) {
      Avatar({ name: this.line.notice.actor.nickname || '同学', userId: this.line.notice.actor.id ?? '',
        url: this.line.notice.actor.avatarUrl, diameter: 42 })
    } else {
      Stack() {
        SymbolGlyph(this.line.notice.relatedType === 'TASK' || this.line.notice.relatedType === 'DISPUTE' ?
          $r('sys.symbol.doc_text') : $r('sys.symbol.bell')).fontColor([Ink.brand]).fontSize(19)
      }.height(42).width(42).backgroundColor(Ink.soft).borderRadius(21)
    }
  }

  @Builder
  action() {
    if (this.line.notice.type === 'USER_FOLLOWED' && this.line.notice.actor) {
      if (this.following()) {
        Text(this.line.notice.actor.followsYou ? '互相关注' : '已关注').fontSize(13).fontColor(Ink.muted).height(36)
      } else if (this.line.notice.actor.canFollow && !this.app.blocked.get(this.line.notice.actor.id ?? '')) {
        Button(this.line.notice.actor.followsYou ? '＋ 回关' : '＋ 关注')
          .height(33).fontSize(13).fontColor(Ink.brand).backgroundColor(Ink.soft)
          .onClick(this.follow)
      }
    } else if (this.line.notice.reply?.thumbnailUrl) {
      Image(apiOrigin + this.line.notice.reply.thumbnailUrl).width(52).height(52).objectFit(ImageFit.Cover)
        .margin({ top: 28 }).borderRadius(6)
    }
  }

  build() {
    Row({ space: 9 }) {
      Stack({ alignContent: Alignment.TopEnd }) {
        this.badge()
        if (this.dot) {
          Circle().width(9).height(9).fill(Ink.red).stroke(Ink.paper).strokeWidth(1)
            .translate({ x: 0, y: 1 }).accessibilityText('未查看')
        }
      }
      Column({ space: 5 }) {
        Text() {
          Span(this.line.heading).fontColor(Ink.text).fontWeight(FontWeight.Bold)
          if (this.line.action) {
            Span('  ' + this.line.action).fontColor(Ink.secondary).fontSize(14)
          }
        }.fontSize(15).lineHeight(22)
        if (this.line.body) {
          Text(this.line.body).fontSize(14).fontColor(Ink.text).lineHeight(22)
            .maxLines(this.line.notice.reply ? 3 : 12).textOverflow({ overflow: TextOverflow.Ellipsis })
            .copyOption(CopyOptions.LocalDevice)
        }
        if (this.line.source) {
          Text(this.line.source).fontColor(Ink.muted).fontSize(13).lineHeight(20)
            .maxLines(2).textOverflow({ overflow: TextOverflow.Ellipsis })
            .padding({ left: 8 }).border({ width: { left: 2 }, color: Ink.brandLine })
        }
        Flex({ wrap: FlexWrap.Wrap, alignItems: ItemAlign.Center }) {
          Text(this.line.time).fontSize(12).fontColor(Ink.muted).height(34).margin({ right: 14 })
          if (this.line.link && this.line.notice.type !== 'USER_FOLLOWED') {
            Text(this.line.link).height(34).fontColor(Ink.brand).fontSize(13)
              .onClick(() => this.open(!!this.line.notice.reply?.canReply))
          }
          Blank()
          Text('···').fontSize(18).fontWeight(FontWeight.Bold).fontColor(Ink.muted).width(38).height(34).textAlign(TextAlign.End)
            .accessibilityText('更多操作').bindMenu([{ value: '删除通知', action: () => this.remove() }])
        }.width('100%')
      }.alignItems(HorizontalAlign.Start).layoutWeight(1)
      this.action()
    }.width('100%').alignItems(VerticalAlign.Top).padding({ left: 16, right: 16, top: 15, bottom: 8 })
      .onClick(() => this.open(false))
  }
}

@ComponentV2
export struct Alerts {
  @Require @Param app: Campus
  @Require @Param entry: number
  @Local category: number = 0
  @Local input: string = ''
  @Local query: string = ''
  @Local items: NoticeLine[] = []
  @Local marks: Map<string, boolean> = new Map()
  @Local page: number = 1
  @Local pages: number = 1
  @Local revision: number = 0
  @Local loading: boolean = false
  @Local refreshing: boolean = false
  @Local busy: boolean = false
  @Local error: string = ''
  private request: number = 0
  private visit: number = 0
  private timer: number = -1

  aboutToAppear(): void {
    this.enter()
  }

  aboutToDisappear(): void {
    clearTimeout(this.timer)
    this.visit++
    this.request++
  }

  @Monitor('entry')
  enter(): void {
    if (this.app.tab !== 3 || !this.app.userId) return
    this.marks = new Map()
    this.readExisting(++this.visit)
    this.load(this.page)
  }

  private async readExisting(visit: number): Promise<void> {
    try {
      const data = (await this.app.api.notifications.markAllRead()).data.data
      if (visit === this.visit) addVisitMarks(this.marks, data?.updatedIds ?? [])
      this.app.refreshCounts()
    } catch (error) {
      if (visit === this.visit) toast(this.getUIContext(), '通知未能自动标为已读，可逐条查看')
    }
  }

  @Monitor('app.alertVersion', 'app.relationsVersion')
  synchronize(): void {
    if (this.app.tab === 3) this.load(this.page)
  }

  private async load(page: number, reset: boolean = false): Promise<void> {
    const request = ++this.request
    this.error = ''
    this.loading = true
    if (reset) {
      this.items = []
      this.page = page
    }
    try {
      const result = (await this.app.api.notifications.list1(undefined, categories[this.category - 1],
        undefined, this.query || undefined, page, 20)).data.data
      if (request !== this.request) return
      const pages = Math.max(1, Math.ceil((result?.total ?? 0) / 20))
      if (page > pages) {
        this.load(pages, true)
        return
      }
      this.items = (result?.items ?? []).map((n: NotificationView) => noticeLine(n))
      this.page = page
      this.pages = pages
      this.revision++
    } catch (error) {
      if (request === this.request) this.error = issue(error as Error)
    } finally {
      if (request === this.request) {
        this.loading = false
        this.refreshing = false
      }
    }
  }

  private filter(category: number): void {
    clearTimeout(this.timer)
    this.category = category
    this.query = this.input.trim()
    this.load(1, true)
  }

  private async activate(line: NoticeLine, compose: boolean, follow: boolean = false): Promise<void> {
    const notice = line.notice
    const id = notice.id
    const visit = this.visit
    if (!id || this.busy) return
    this.busy = true
    try {
      if (follow && notice.actor?.canFollow && notice.actor?.id) await this.app.follow(notice.actor.id, true)
      if (needsRead(notice, this.marks)) {
        await this.app.api.notifications.markRead(id)
        this.app.refreshCounts()
      }
      if (visit !== this.visit) return
      this.marks.set(id, false)
      if (!follow && line.link) await this.navigate(notice, compose, visit)
    } catch (error) {
      if (visit === this.visit) toast(this.getUIContext(), issue(error as Error))
    } finally {
      this.busy = false
    }
  }

  private async navigate(notice: NotificationView, compose: boolean, visit: number): Promise<void> {
    const id = notice.relatedId
    if (!id || this.app.tab !== 3) return
    switch (notice.relatedType) {
      case 'POST':
        this.app.open(Page.Post, { id, replyId: notice.reply?.id, compose,
          text: notice.type === 'CONTENT_REVIEWED' ? '' : 'discussion' })
        break
      case 'USER': this.app.open(Page.Profile, { id }); break
      case 'VERIFICATION': this.app.open(Page.Verification); break
      case 'REPORT': this.app.open(Page.Decision, { id }); break
      case 'TASK':
        this.app.open(Page.Task, { id, proofId: notice.proofId ?? undefined, negotiationId: notice.negotiationId ?? undefined,
          applicationId: notice.type === 'APPLICATION_CREATED' ? notice.applicationId ?? undefined : undefined,
          focus: notice.type === 'REVIEW_RECEIVED' ? 'reviews' : undefined })
        break
      case 'DISPUTE':
        const task = (await this.app.api.disputes.detail(id)).data.data?.dispute?.taskId
        if (task && this.app.tab === 3 && this.visit === visit) {
          this.app.open(Page.Task, { id: task, focus: 'dispute' })
        }
        break
    }
  }

  private async remove(id?: string): Promise<void> {
    if (this.busy || !id || !await confirmAction(this.getUIContext(), '删除通知？', '相关业务记录会保留。',
      '删除', '取消', true)) return
    this.busy = true
    try {
      await this.app.api.notifications.deleteNotification(id)
      this.marks.delete(id)
      this.app.refreshCounts()
      this.load(this.page)
    } catch (error) {
      toast(this.getUIContext(), issue(error as Error))
    } finally {
      this.busy = false
    }
  }

  @Builder
  filters() {
    Search({ value: this.input, placeholder: '搜索通知' }).height(39).textFont({ size: 14 }).placeholderFont({ size: 14 })
      .fontColor(Ink.text).placeholderColor(Ink.muted).backgroundColor(Ink.faint).borderRadius(20)
      .margin({ left: 16, top: 6, right: 16, bottom: 6 })
      .onChange((v: string) => {
        this.input = v
        clearTimeout(this.timer)
        if (v.trim() !== this.query) this.timer = setTimeout(() => this.filter(this.category), 300)
      }).onSubmit(() => this.filter(this.category))
    Row({ space: 10 }) {
      ForEach(['全部', '任务', '互动', '系统'], (label: string, i: number) => {
        Text(label).textAlign(TextAlign.Center).fontColor(this.category === i ? Ink.brand : Ink.secondary)
          .fontSize(14).fontWeight(this.category === i ? FontWeight.Bold : FontWeight.Regular)
          .layoutWeight(1).height(32).borderRadius(17).backgroundColor(this.category === i ? Ink.soft : Ink.paper)
          .accessibilitySelected(this.category === i).onClick(() => {
            if (i !== this.category) this.filter(i)
          })
      })
    }.padding({ top: 4, left: 16, right: 16, bottom: 9 }).width('100%')
  }

  build() {
    Column() {
      this.filters()
      Divider().color(Ink.line)
      if (!this.items.length) {
        Notice({ skeleton: 'people', title: this.error || (this.query ? '没有找到相关通知' : '还没有通知'),
          illustration: this.error ? undefined : $r('app.media.letter'),
          busy: this.loading, label: this.error ? '重试' : '刷新', action: () => this.load(this.page) }).layoutWeight(1)
      } else {
        if (this.error) {
          Text(this.error + '，点击重试').fontSize(14).fontColor(Ink.red).height(38).onClick(() => this.load(this.page))
        }
        Refresh({ refreshing: $$this.refreshing }) {
          List() {
            ForEach(this.items, (line: NoticeLine) => {
              ListItem() {
                AlertItem({ app: this.app, line, dot: highlighted(line.notice, this.marks),
                  open: (compose: boolean) => this.activate(line, compose), follow: () => this.activate(line, false, true),
                  remove: () => this.remove(line.notice.id) })
              }
            }, (line: NoticeLine) => this.revision + ':' + line.notice.id)
          }.width('100%').height('100%').scrollBar(BarState.Off)
            .divider({ color: Ink.line, strokeWidth: 0.5, startMargin: 68, endMargin: 16 })
        }.layoutWeight(1).onRefreshing(() => this.load(this.page))
        if (this.pages > 1) {
          Row({ space: 15 }) {
            Text('上一页').fontSize(14).height(42).fontColor(this.page === 1 ? Ink.muted : Ink.brand)
              .enabled(this.page > 1).onClick(() => this.load(this.page - 1, true))
            Text(this.page + ' / ' + this.pages).fontSize(14).fontColor(Ink.text)
            Text('下一页').fontSize(14).height(42).fontColor(this.page === this.pages ? Ink.muted : Ink.brand)
              .enabled(this.page < this.pages).onClick(() => this.load(this.page + 1, true))
          }.justifyContent(FlexAlign.End).width('100%').padding({ right: 17 }).enabled(!this.loading)
        }
      }
    }.height('100%').width('100%')
  }
}
