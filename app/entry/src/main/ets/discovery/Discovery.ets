import { ContentItemView, UserSearchView } from '../business/api'
import { Campus, Page, Route } from '../business/Campus'
import { category, reward } from '../business/format'
import { Avatar, Chip, IconButton, Ink, MenuRow, Notice, Sections, SectionTitle } from '../ui/Common'
import { ChoiceGroup } from '../ui/ChoiceGroup'
import { Result, Rows, Tail } from '../ui/Rows'
import { Feed, Query } from './query'
import { Filters } from './Filters'
import { FeedCard } from './FeedCard'

enum DiscoveryPanel { Filters, Topics, Publish }

@ComponentV2
export struct Discovery {
  @Require @Param app: Campus
  @Param search: boolean = false
  @Param route: Route = {}
  @Local query: Query = new Query()
  @Local input: string = ''
  @Local keyword: string = ''
  @Local topics: string[] = []
  @Local panel: DiscoveryPanel = DiscoveryPanel.Filters
  @Local sheet: boolean = false
  @Local rows: Rows<ContentItemView> = new Rows<ContentItemView>()
  @Local people: Rows<UserSearchView> = new Rows<UserSearchView>()
  private scroller: Scroller = new Scroller()

  aboutToAppear(): void {
    this.query = new Query(this.route.query)
    this.input = this.route.text ?? ''
    this.keyword = this.input
    this.loadTopics()
    this.load(true)
  }

  @Monitor('app.userId')
  identity(): void {
    if (!this.app.userId && this.query.following) {
      const query = new Query(this.query)
      query.following = false
      this.query = query
    }
    this.load(true, true)
  }

  @Monitor('app.feedVersion')
  changed(): void {
    this.load(true, true)
  }

  private async loadTopics(): Promise<void> {
    try {
      this.topics = (await this.app.api.posts.recommendedTags()).data.data ?? []
    } catch (error) {
      this.topics = []
    }
  }

  private load(reset: boolean, keep: boolean = false): void {
    if (this.search && !this.keyword && !this.query.tag) return
    if (this.query.section === Feed.People) {
      if (!this.app.userId) return
      this.people.load(async (page: number) =>
        (await this.app.api.profile.searchUsers(this.keyword, page, 15)).data.data, reset, keep)
    } else {
      this.rows.load((page: number): Promise<Result<ContentItemView> | undefined> => this.query.fetch(this.app.api.discovery, this.keyword, page), reset, keep)
    }
  }

  private change(query: Query): void {
    if (this.rows.items.length && this.query.section !== Feed.People && (!this.search || this.keyword)) {
      this.scroller.scrollEdge(Edge.Top)
    }
    this.query = query
    this.sheet = false
    this.load(true)
  }

  private submit(): void {
    this.getUIContext().getFocusController().clearFocus()
    this.keyword = this.input.trim()
    this.change(this.query)
  }

  private tag(name: string): void {
    const next = this.query.select(Feed.Posts)
    next.tag = name === this.query.tag ? '' : name
    this.change(next)
  }

  private show(panel: DiscoveryPanel): void {
    this.panel = panel
    this.sheet = true
  }

  private publish(page: Page): void {
    this.sheet = false
    if (page === Page.PostEdit) this.app.signedIn(() => this.app.open(page))
    else this.app.verified(() => this.app.open(page))
  }

  @Builder
  panelContents() {
    if (this.panel === DiscoveryPanel.Filters) {
      Filters({ query: this.query, apply: (query: Query) => this.change(query) })
    } else if (this.panel === DiscoveryPanel.Topics) {
      Column({ space: 12 }) {
        SectionTitle({ title: '推荐话题', more: this.query.tag ? '清除话题' : '', action: () => this.tag('') })
        this.topicsList()
      }.padding({ left: 20, right: 20, top: 12, bottom: 30 })
    } else {
      Column() {
        SectionTitle({ title: '发布' })
        MenuRow({ title: '发任务', icon: $r('sys.symbol.doc_text'), action: () => this.publish(Page.TaskEdit) })
        MenuRow({ title: '发帖子', icon: $r('sys.symbol.square_and_pencil'), action: () => this.publish(Page.PostEdit) })
        MenuRow({ title: '继续写任务草稿', icon: $r('sys.symbol.doc'), action: () => this.publish(Page.Drafts) })
      }.padding({ left: 20, right: 20, top: 12, bottom: 30 })
    }
  }

  @Builder
  topicsList() {
    if (this.topics.length) {
      ChoiceGroup({ title: '', options: this.topics, selected: this.topics.indexOf(this.query.tag),
        choose: (i: number) => this.tag(this.topics[i]) })
    } else {
      Text('暂无推荐话题，点击刷新').fontColor(Ink.muted).fontSize(14).height(48).onClick(() => this.loadTopics())
    }
  }

  @Builder
  top() {
    if (this.search) {
      Row() {
        IconButton({ icon: $r('sys.symbol.chevron_left'), label: '返回', action: () => this.app.back() })
        Search({ value: this.input, placeholder: '搜索任务、帖子和同学' })
          .height(39).layoutWeight(1).defaultFocus(true).backgroundColor(Ink.faint)
          .onChange((v: string) => { this.input = v; if (!v) this.keyword = '' })
          .onSubmit(() => this.submit())
        Button('搜索').fontSize(15).backgroundColor(Color.Transparent).fontColor(Ink.brand)
          .onClick(() => this.submit())
      }.width('100%').height(56)
    } else {
      Row({ space: 7 }) {
        Image($r('app.media.app_icon')).width(34).height(34)
        Image($r('app.media.wordmark')).width(121).height(23).objectFit(ImageFit.Contain)
        Blank()
        IconButton({ icon: $r('sys.symbol.magnifyingglass'), label: '搜索', action: () => {
          this.app.open(Page.Search, { query: new Query(this.query) })
        } })
        Button() {
          Row({ space: 4 }) {
            SymbolGlyph($r('sys.symbol.plus')).fontColor([Ink.paper]).fontSize(15).fontWeight(FontWeight.Bold)
            Text('发布').fontSize(14).fontWeight(FontWeight.Medium).fontColor(Ink.paper)
          }
        }.backgroundColor(Ink.brand).height(35).padding({ left: 13, right: 14 }).onClick(() => this.show(DiscoveryPanel.Publish))
      }.padding({ left: 16, right: 16 }).height(55).width('100%')
    }
  }

  @Builder
  tabs() {
    Row() {
      Sections({ labels: this.search ? ['综合', '任务', '帖子', '同学'] : ['全部', '找任务', '看帖子'],
        selected: this.query.section, change: (i: number) => {
          if (this.query.section !== i) this.change(this.query.select(i))
        } }).layoutWeight(1)
      if (!this.search && this.app.userId) {
        Text('仅关注').fontSize(13).fontColor(this.query.following ? Ink.brand : Ink.muted)
          .padding({ left: 10, right: 10, top: 6, bottom: 6 }).margin({ right: 15, top: 4 })
          .borderRadius(16).backgroundColor(this.query.following ? Ink.soft : Ink.faint)
          .onClick(() => {
            const next = new Query(this.query)
            next.following = !next.following
            this.change(next)
          })
      }
    }.width('100%')
    Divider().color(Ink.line).strokeWidth(0.6)
  }

  @Builder
  filterBar() {
    if (this.query.section === Feed.Tasks) {
      Row({ space: 15 }) {
        ForEach(['即将截止', '最新发布'], (order: string, i: number) => {
          Text(order).fontSize(14).fontColor(this.query.latest === (i === 1) ? Ink.brand : Ink.muted)
            .height(42).onClick(() => {
              const next = new Query(this.query)
              next.latest = i === 1
              this.change(next)
            })
        })
        Blank()
        Row({ space: 5 }) {
          SymbolGlyph($r('sys.symbol.slider_horizontal_2')).fontSize(15).fontColor([Ink.brand])
          Text('筛选').fontColor(Ink.brand).fontSize(14)
        }.height(42).onClick(() => this.show(DiscoveryPanel.Filters))
      }.padding({ left: 17, right: 17 }).width('100%')
    } else if (this.query.section === Feed.Posts) {
      Row({ space: 10 }) {
        Text('推荐话题').fontColor(Ink.brand).fontSize(14)
        SymbolGlyph($r('sys.symbol.chevron_down')).fontSize(13).fontColor([Ink.brand])
        Blank()
        if (this.query.tag) {
          Chip({ label: '#' + this.query.tag, active: true, close: true, action: () => this.tag('') })
        }
      }.width('100%').height(44).padding({ left: 17, right: 17 }).onClick(() => this.show(DiscoveryPanel.Topics))
    }
    if (this.query.campus || this.query.reward || this.query.category || this.query.following) {
      Scroll() {
        Row({ space: 7 }) {
          if (this.query.following) {
            Chip({ label: '仅关注', active: true, close: true, action: () => {
              const next = new Query(this.query)
              next.following = false
              this.change(next)
            } })
          }
          if (this.query.campus) {
            Chip({ label: this.query.campus, active: true, close: true, action: () => {
              const next = new Query(this.query)
              next.campus = ''
              this.change(next)
            } })
          }
          if (this.query.category) {
            Chip({ label: category(this.query.category), active: true, close: true, action: () => {
              const next = new Query(this.query)
              next.category = ''
              this.change(next)
            } })
          }
          if (this.query.reward) {
            Chip({ label: reward(this.query.reward), active: true, close: true, action: () => {
              const next = new Query(this.query)
              next.reward = ''
              this.change(next)
            } })
          }
          if (!this.rows.busy && (!this.search || this.keyword)) {
            Text(this.rows.total + ' 条').fontSize(13).fontColor(Ink.muted)
          }
        }
      }.scrollable(ScrollDirection.Horizontal).scrollBar(BarState.Off).align(Alignment.Start)
        .width('100%').height(44).padding({ left: 14, right: 14 })
    }
    if (this.search && this.query.scoped) {
      Text('切换到全站搜索').fontSize(14).fontColor(Ink.brand).height(38).onClick(() => this.change(new Query()))
    }
  }

  @Builder
  peopleList() {
    if (!this.app.userId) {
      Notice({ title: '登录后搜索同学', label: '登录', icon: $r('sys.symbol.person_2'),
        action: () => this.app.open(Page.Auth) })
    } else if (this.people.items.length === 0) {
      Notice({ title: this.people.error || '没有找到相关同学', busy: this.people.busy,
        label: this.people.error ? '重新加载' : '', action: () => this.load(true) })
    } else {
      List() {
        ForEach(this.people.items, (user: UserSearchView) => {
          ListItem() {
            Row({ space: 14 }) {
              Avatar({ name: user.nickname ?? '', url: user.avatarUrl, diameter: 44 })
              Column({ space: 5 }) {
                Text(user.nickname).fontSize(16).fontColor(Ink.text).fontWeight(FontWeight.Medium)
                Text(user.bio || user.college || user.campus || '校园用户').fontColor(Ink.muted).fontSize(14)
                  .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis })
              }.layoutWeight(1).alignItems(HorizontalAlign.Start)
              SymbolGlyph($r('sys.symbol.chevron_right')).fontColor([Ink.muted]).fontSize(15)
            }.padding(16).onClick(() => this.app.open(Page.Profile, { id: user.userId }))
          }
        }, (user: UserSearchView) => this.people.revision + ':' + user.userId)
        ListItem() {
          Tail({ busy: this.people.busy, more: this.people.items.length < this.people.total,
            error: this.people.error, next: () => this.load(false) })
        }
      }.layoutWeight(1).onReachEnd(() => this.load(false))
    }
  }

  @Builder
  contents() {
    if (this.rows.items.length === 0) {
      Notice({ title: this.rows.error || (this.query.following ? '关注的同学还没有发布相关内容' : '没有符合条件的内容'),
        busy: this.rows.busy, label: this.rows.error ? '重新加载' : this.query.scoped ? '清除筛选' : '刷新',
        action: () => { if (this.rows.error) this.load(true); else this.change(new Query()) } })
    } else {
      Refresh({ refreshing: $$this.rows.refreshing }) {
        List({ scroller: this.scroller }) {
          ForEach(this.rows.items, (item: ContentItemView) => {
            ListItem() {
              FeedCard({ app: this.app, item: item, selectTag: (tag: string) => this.tag(tag) })
            }
          }, (item: ContentItemView, i: number) => this.rows.revision + ':' + item.itemType + ':' + item.sourceId + ':' + i)
          ListItem() {
            Tail({ busy: this.rows.busy, more: this.rows.items.length < this.rows.total,
              error: this.rows.error, next: () => this.load(false) })
          }
        }.width('100%').height('100%').cachedCount(3).onReachEnd(() => this.load(false))
          .divider({ strokeWidth: 0.6, color: Ink.line, startMargin: 17, endMargin: 17 })
      }.layoutWeight(1).onRefreshing(() => this.load(true, true))
    }
  }

  build() {
    Column() {
      this.top()
      this.tabs()
      this.filterBar()
      if (this.search && !this.keyword && !this.query.tag) {
        Column({ space: 12 }) {
          SectionTitle({ title: '推荐话题' })
          this.topicsList()
        }.padding(18)
      } else if (this.query.section === Feed.People) {
        this.peopleList()
      } else {
        this.contents()
      }
    }.width('100%').height('100%').alignItems(HorizontalAlign.Center)
      .bindSheet($$this.sheet, this.panelContents(), { height: SheetSize.FIT_CONTENT, showClose: false,
        backgroundColor: Ink.paper })
  }
}
