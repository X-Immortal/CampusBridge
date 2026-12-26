import { ContentItemView, UserSearchView } from '../business/api'
import { Campus, Page, Route } from '../business/Campus'
import { category, reward } from '../business/format'
import { Avatar, Chip, IconButton, Ink, MenuRow, Notice, Sections, SectionTitle } from '../ui/Common'
import { ChoiceGroup } from '../ui/ChoiceGroup'
import { Result, Rows, Tail } from '../ui/Rows'
import { Feed, highlight, Match, Query } from './query'
import { SuggestionsView } from './SuggestionsView'
import { exactPerson } from './suggestions'
import { Filters } from './Filters'
import { Follow } from '../account/Follow'
import { updateReaction } from '../community/posts'
import { FeedCard } from './FeedCard'

enum DiscoveryPanel { Filters, Topics, Publish }

@ComponentV2
export struct Discovery {
  @Require @Param app: Campus
  @Param search: boolean = false
  @Param route: Route = {}
  @Local query: Query = new Query()
  @Local input: string = ''
  @Local expanded: boolean = false
  @Local keyword: string = ''
  @Local topics: string[] = []
  @Local loadingTopics: boolean = true
  @Local panel: DiscoveryPanel = DiscoveryPanel.Filters
  @Local sheet: boolean = false
  @Local rows: Rows<ContentItemView> = new Rows<ContentItemView>(15,
    (row: ContentItemView) => row.itemType + ':' + row.sourceId)
  @Local people: Rows<UserSearchView> = new Rows<UserSearchView>(15, (user: UserSearchView) => user.userId ?? 0)
  private beforePeople: Query = new Query()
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

  @Monitor('app.findTasks')
  findTasks(): void {
    if (!this.search && !this.route.query) this.change(new Query().select(Feed.Tasks))
  }

  @Monitor('app.relationsVersion')
  relationChanged(): void {
    if (this.query.following) this.load(true, true)
  }

  @Monitor('app.commentChange')
  commentsChanged(): void {
    const change = this.app.commentChange
    if (!change) return
    const card = this.rows.items.find((item: ContentItemView) => item.itemType === 'POST' && item.sourceId === change.postId)
    if (card) card.replyCount = change.total
  }

  @Monitor('app.reaction')
  react(): void {
    const change = this.app.reaction
    if (change) this.rows.items.forEach((item: ContentItemView) => updateReaction(item, change))
  }

  @Monitor('app.feedVersion')
  changed(): void {
    this.load(true, true)
  }

  private async loadTopics(): Promise<void> {
    this.loadingTopics = true
    try {
      this.topics = (await this.app.api.posts.recommendedTags()).data.data ?? []
    } catch (error) {
      this.topics = []
    } finally {
      this.loadingTopics = false
    }
  }

  private load(reset: boolean, keep: boolean = false): void {
    if (this.search && !this.keyword && !this.query.tag) return
    if (this.query.section === Feed.People) {
      if (!this.app.userId) return
      this.people.load(async (page: number, size: number) =>
        (await this.app.api.profile.searchUsers(this.keyword, page, size)).data.data, reset, keep)
    } else {
      if (reset && this.preview()) {
        this.people.load(async (page: number) =>
          (await this.app.api.profile.searchUsers(this.keyword, page, 5)).data.data, true, keep)
      }
      this.rows.load((page: number, size: number): Promise<Result<ContentItemView> | undefined> =>
        this.query.fetch(this.app.api.discovery, this.keyword, page, size), reset, keep)
    }
  }

  private change(query: Query): void {
    if (this.rows.items.length && this.query.section !== Feed.People && (!this.search || this.keyword)) {
      this.scroller.scrollEdge(Edge.Top)
    }
    this.expanded = false
    this.query = query
    this.sheet = false
    this.load(true)
  }

  private submit(): void {
    this.getUIContext().getFocusController().clearFocus()
    this.keyword = this.input.trim()
    if (this.keyword) {
      this.app.recentSearches = [this.keyword].concat(this.app.recentSearches.filter(s => s !== this.keyword)).slice(0, 5)
    }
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
      Filters({ query: this.query, showSort: this.search, apply: (query: Query) => this.change(query) })
    } else if (this.panel === DiscoveryPanel.Topics) {
      Column({ space: 12 }) {
        SectionTitle({ title: '推荐话题', more: this.query.tag ? '清除话题' : '', action: () => this.tag('') })
        this.topicsList()
        SuggestionsView({ app: this.app, query: this.query, exclude: this.rows.items.slice(0, 3),
          beforeOpen: () => { this.sheet = false }, allTasks: () => this.switchTo(Feed.Tasks) })
      }.padding({ left: 20, right: 20, top: 12, bottom: 30 })
    } else {
      Column({ space: 14 }) {
        Row({ space: 14 }) {
          this.publishChoice('发任务', $r('sys.symbol.checkmark_clipboard_fill'), Page.TaskEdit)
          this.publishChoice('发帖子', $r('sys.symbol.square_and_pencil_fill'), Page.PostEdit)
        }.width('100%')
        MenuRow({ title: '继续写任务草稿', icon: $r('sys.symbol.doc'), action: () => this.publish(Page.Drafts) })
      }.padding({ left: 20, right: 20, top: 16, bottom: 20 })
    }
  }

  @Builder
  publishChoice(label: string, icon: Resource, page: Page) {
    Column({ space: 10 }) {
      SymbolGlyph(icon).fontSize(30).fontColor([page === Page.TaskEdit ? Ink.brand : Ink.gold])
      Text(label).fontSize(16).fontWeight(FontWeight.Medium).fontColor(Ink.text)
    }.layoutWeight(1).padding({ top: 19, bottom: 18 }).borderRadius(16)
      .backgroundColor(page === Page.TaskEdit ? Ink.soft : Ink.goldSoft)
      .accessibilityGroup(true).onClick(() => this.publish(page))
  }

  @Builder
  topicsList() {
    if (this.loadingTopics) {
      LoadingProgress().height(36).width(36).color(Ink.brand)
    } else if (this.topics.length) {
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
          .height(39).layoutWeight(1).defaultFocus(!this.route.text && !this.query.tag).backgroundColor(Ink.faint)
          .onChange((v: string) => {
            this.input = v
            if (!v && this.keyword) {
              this.keyword = ''
              if (this.query.tag) this.load(true)
            }
          })
          .onSubmit(() => this.submit())
        Button('搜索').fontSize(15).backgroundColor(Color.Transparent).fontColor(Ink.brand)
          .onClick(() => this.submit())
      }.width('100%').height(56)
    } else {
      Row({ space: 10 }) {
        if (this.route.query) {
          IconButton({ icon: $r('sys.symbol.chevron_left'), label: '返回', action: () => this.app.back() })
        } else {
          Image($r('app.media.app_icon')).width(32).height(32).borderRadius(9).accessibilityText('CampusBridge')
        }
        Row({ space: 8 }) {
          SymbolGlyph($r('sys.symbol.magnifyingglass')).fontSize(16).fontColor([Ink.muted])
          Text(this.query.section === Feed.Tasks ? '搜任务或地点' : this.query.section === Feed.Posts ?
            '搜帖子或话题' : '搜任务、帖子或同学').fontSize(14).fontColor(Ink.muted).maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis }).layoutWeight(1)
        }.padding({ left: 12, right: 8 }).layoutWeight(1).height(37).borderRadius(20)
          .backgroundColor(Ink.faint).accessibilityGroup(true).onClick(() => {
            this.app.open(Page.Search, { query: new Query(this.query) })
          })
        Button() {
          Row({ space: 3 }) {
            SymbolGlyph($r('sys.symbol.plus')).fontSize(14).fontWeight(FontWeight.Bold).fontColor([Ink.paper])
            Text('发布').fontColor(Ink.paper).fontSize(14).maxFontScale(1.25).fontWeight(FontWeight.Medium)
          }
        }.height(34).padding({ left: 11, right: 12 }).backgroundColor(Ink.brand)
          .accessibilityText('发布').onClick(() => this.show(DiscoveryPanel.Publish))
      }.padding({ left: this.route.query ? 2 : 16, right: 16 }).height(54).width('100%')
    }
  }

  @Builder
  tabs() {
    Row({ space: 6 }) {
      if (this.search) {
        Sections({ labels: this.app.userId ? ['综合', '任务', '帖子', '同学'] : ['综合', '任务', '帖子'],
          selected: this.query.section, change: (i: number) => this.switchTo(i) }).layoutWeight(1)
      } else {
        Sections({ labels: ['全部', '找任务', '看帖子'], selected: this.query.section, prominent: true,
          change: (i: number) => this.switchTo(i) }).layoutWeight(1).constraintSize({ maxWidth: 236 })
      }
      Row({ space: 5 }) {
        if (this.app.userId && this.query.section !== Feed.People) {
          Row({ space: 4 }) {
            SymbolGlyph(this.query.following ? $r('sys.symbol.checkmark_circle_fill') : $r('sys.symbol.circle'))
              .fontSize('15vp').fontColor([this.query.following ? Ink.brand : Ink.muted])
            Text('只看关注').fontSize(12).maxFontScale(1.12)
              .fontColor(this.query.following ? Ink.brand : Ink.muted)
          }.height(44).padding({ left: 4, right: 4, bottom: 6 })
            .accessibilityGroup(true).accessibilityChecked(this.query.following)
            .onClick(() => this.following(!this.query.following))
        }
        if (!this.sideVisible() && (this.search ? (this.query.section === Feed.Tasks || this.query.section === Feed.Posts) : this.query.section !== Feed.Tasks)) {
          Row({ space: 3 }) {
            if (this.query.section === Feed.Tasks) {
              SymbolGlyph($r('sys.symbol.slider_horizontal_2')).fontSize(15).fontColor([Ink.secondary])
            } else {
              Text('#').fontSize(16).fontWeight(FontWeight.Bold).fontColor(Ink.secondary)
            }
            Text(this.query.section === Feed.Tasks ? '筛选' : '话题').fontSize(13)
              .fontColor(Ink.secondary).maxFontScale(1.12)
          }.height(44).padding({ left: 4, right: 4, bottom: 6 })
            .accessibilityGroup(true).onClick(() => this.show(
              this.query.section === Feed.Tasks ? DiscoveryPanel.Filters : DiscoveryPanel.Topics))
        }
      }.justifyContent(FlexAlign.End).constraintSize({ minWidth: this.app.userId ? 133 : 52 })
    }.padding({ left: 8, right: 12 }).width('100%').justifyContent(FlexAlign.SpaceBetween)
    if (this.search) {
      Divider().color(Ink.line).strokeWidth(0.6)
    }
  }

  private switchTo(i: Feed): void {
    if (i === this.query.section) return
    if (i === Feed.People) this.beforePeople = this.query
    const base = this.query.section === Feed.People ? this.beforePeople : this.query
    this.change(base.section === i ? base : base.select(i))
  }

  private following(active: boolean): void {
    if (active === this.query.following) return
    const next = new Query(this.query)
    next.following = active
    this.change(next)
  }

  private order(latest: boolean): void {
    if (latest === this.query.latest) return
    const next = new Query(this.query)
    next.latest = latest
    this.change(next)
  }

  private sideVisible(): boolean {
    return this.app.wide && this.query.section !== Feed.People && (!this.search || !!this.keyword || !!this.query.tag)
  }

  @Builder
  filterBar() {
    if (!this.search && !this.sideVisible() && this.query.section === Feed.Tasks) {
      Row({ space: 18 }) {
        ForEach(['最早截止', '最新发布'], (label: string, i: number) => {
          Text(label).fontSize(13).fontWeight(this.query.latest === (i === 1) ? FontWeight.Medium : FontWeight.Regular)
            .fontColor(this.query.latest === (i === 1) ? Ink.brand : Ink.secondary).height(38)
            .accessibilitySelected(this.query.latest === (i === 1)).onClick(() => this.order(i === 1))
        })
        Blank()
        Row({ space: 5 }) {
          SymbolGlyph($r('sys.symbol.slider_horizontal_2')).fontSize(14).fontColor([Ink.secondary])
          Text('筛选').fontColor(Ink.secondary).fontSize(13)
        }.height(38).accessibilityGroup(true).onClick(() => this.show(DiscoveryPanel.Filters))
      }.width('100%').padding({ left: 17, right: 16 }).backgroundColor(Ink.faint)
    }
    if (this.query.filtered || (this.search && this.query.scoped && this.query.section !== Feed.People)) {
      Row({ space: 7 }) {
        Scroll() {
          Row({ space: 7 }) {
            if (this.search && this.query.section === Feed.Tasks && this.query.latest) {
              Chip({ label: '最新发布', active: true, close: true, action: () => this.order(false) })
            }
            if (this.query.tag) {
              Chip({ label: '#' + this.query.tag, active: true, close: true, action: () => this.tag('') })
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
            if (!this.rows.busy && !this.rows.error && (!this.search || this.keyword || this.query.tag)) {
              Text('共 ' + this.rows.total + ' 条').fontSize(13).fontColor(Ink.muted)
            }
            if (this.search && !this.keyword && !this.query.tag && !this.query.campus && !this.query.category &&
              !this.query.reward && !this.query.latest) {
              Text(this.query.section === Feed.Tasks ? '在任务中搜索' : this.query.section === Feed.Posts ?
                '在帖子中搜索' : '在关注的同学中搜索').fontSize(13).fontColor(Ink.muted)
            }
          }
        }.scrollable(ScrollDirection.Horizontal).scrollBar(BarState.Off).align(Alignment.Start).layoutWeight(1)
        if (this.search) {
          Text('切换到全站搜索').fontSize(13).fontColor(Ink.brand).height(42).onClick(() => this.change(new Query()))
        } else {
          Text('重置筛选').fontSize(13).fontColor(Ink.brand).height(42)
            .onClick(() => this.change(this.query.clearFilters()))
        }
      }.width('100%').height(44).padding({ left: 14, right: 14 })
    }
  }

  private preview(): boolean {
    return this.search && !!this.app.userId && !!this.keyword && !this.query.scoped
  }

  private matchedUser(): number {
    if (!this.preview() || this.rows.busy || this.rows.error || this.rows.items.length) return 0
    return exactPerson(this.people.items, this.people.total, this.keyword)
  }

  @Builder
  person(user: UserSearchView) {
    Column({ space: 4 }) {
      Row({ space: 11 }) {
        Avatar({ userId: user.userId ?? 0, name: user.nickname ?? '', url: user.avatarUrl, diameter: 42 })
        Row({ space: 6 }) {
          Text() {
            ForEach(highlight(user.nickname || '同学', this.keyword), (part: Match) => {
              Span(part.text).fontColor(part.hit ? Ink.brand : Ink.text)
            })
          }.fontSize(16).fontColor(Ink.text).fontWeight(FontWeight.Bold)
            .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).flexShrink(1)
          if (user.verified) {
            Text('已实名').fontSize(12).fontColor(Ink.brand)
          }
        }.layoutWeight(1)
        if (user.userId && user.userId !== this.app.userId) {
          Row({ space: 3 }) {
            Follow({ app: this.app, userId: user.userId, followed: user.followedByCurrentUser ?? false })
            IconButton({ icon: $r('sys.symbol.message'), label: '私信', diameter: 20, tint: Ink.secondary,
              action: () => this.app.open(Page.Conversation, { id: user.userId, text: user.nickname }) })
          }
        }
      }.width('100%')
      if (user.college || user.campus) {
        Text([user.campus ? user.campus + '校区' : '', user.college].filter(Boolean).join(' · '))
          .fontColor(Ink.muted).fontSize(13).maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis })
          .padding({ left: 53 })
      }
      if (user.bio) {
        Text(user.bio).fontColor(Ink.secondary).fontSize(14).maxLines(2)
          .textOverflow({ overflow: TextOverflow.Ellipsis }).padding({ left: 53 })
      }
    }.padding({ top: 12, bottom: 12, left: 16, right: 16 }).width('100%').alignItems(HorizontalAlign.Start)
      .onClick(() => this.app.open(Page.Profile, { id: user.userId }))
  }

  @Builder
  matchedPeople() {
    Column() {
      ForEach(this.people.items.slice(0, this.expanded ? 5 : 2), (user: UserSearchView) => {
        this.person(user)
      }, (user: UserSearchView) => this.people.revision + ':' + user.userId)
      if (this.matchedUser()) {
        SuggestionsView({ app: this.app, userId: this.matchedUser() }).padding({ left: 16, right: 16, bottom: 6 })
      }
      if (this.people.items.length > 2) {
        Row({ space: 16 }) {
          Text(this.expanded ? '收起' : '再看 ' + (this.people.items.length - 2) + ' 位同学')
            .fontColor(Ink.secondary).fontSize(14).height(40).onClick(() => { this.expanded = !this.expanded })
          if (this.expanded && this.people.total > 5) {
            Text('全部 ' + this.people.total + ' 位').fontColor(Ink.brand).height(40).fontSize(14)
              .onClick(() => this.switchTo(Feed.People))
          }
        }
      }
    }.width('100%')
  }

  @Builder
  peopleList() {
    if (!this.app.userId) {
      Notice({ title: '登录后搜索同学', label: '登录', icon: $r('sys.symbol.person_2'),
        action: () => this.app.open(Page.Auth) })
    } else if (this.people.items.length === 0) {
      Notice({ title: this.people.error || '没有找到相关同学', busy: this.people.busy,
        label: this.people.error ? '重新加载' : '查看相关内容',
        action: () => { if (this.people.error) this.load(true); else this.switchTo(Feed.All) } }).layoutWeight(1)
    } else {
      List() {
        ForEach(this.people.items, (user: UserSearchView) => {
          ListItem() {
            this.person(user)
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
    if (!this.rows.items.length && !(this.preview() && this.people.items.length)) {
      Notice({ title: this.rows.error || (this.query.following ? '关注的同学还没有发布相关内容' : '没有符合条件的内容'),
        busy: this.rows.busy || (this.preview() && this.people.busy),
        label: this.rows.error ? '重新加载' : this.query.filtered ? '清除筛选' : '刷新',
        action: () => { if (this.rows.error || !this.query.filtered) this.load(true); else this.change(this.query.clearFilters()) } })
        .layoutWeight(1)
    } else {
      Refresh({ refreshing: $$this.rows.refreshing }) {
        List({ scroller: this.scroller }) {
          if (this.preview() && this.people.items.length) {
            ListItem() {
              this.matchedPeople()
            }
          }
          if (!this.search && !this.query.scoped) {
            ListItem() {
              Stack({ alignContent: Alignment.Start }) {
                Image($r('app.media.campus_banner')).width('100%').aspectRatio(1000 / 206).borderRadius(11)
                Text('校园动态').fontSize(17).fontWeight(FontWeight.Bold).fontColor('#4D2A5E').margin({ left: '5.8%' })
              }.padding({ left: 16, right: 16, top: 3, bottom: 2 })
            }
          }
          ForEach(this.rows.items, (item: ContentItemView) => {
            ListItem() {
              FeedCard({ app: this.app, item: item, keyword: this.keyword,
                selectTag: (tag: string) => this.tag(tag) })
                .border({ width: { bottom: 7 }, color: Ink.faint })
            }
          }, (item: ContentItemView, i: number) => this.rows.revision + ':' + item.itemType + ':' + item.sourceId + ':' + i)
          if (this.rows.items.length || this.rows.error || this.rows.busy) {
            ListItem() {
              Tail({ busy: this.rows.busy, more: this.rows.items.length < this.rows.total,
                error: this.rows.error, next: () => this.load(this.rows.items.length === 0) })
            }
          }
        }.width('100%').height('100%').cachedCount(3).onReachEnd(() => this.load(false))
          .scrollBar(BarState.Off)
      }.layoutWeight(1).onRefreshing(() => this.load(true, true))
    }
  }

  @Builder
  mainList() {
    Column() {
      this.tabs()
      this.filterBar()
      if (this.search && !this.keyword && !this.query.tag) {
        Scroll() {
          Column({ space: 12 }) {
            if (this.app.recentSearches.length > 0) {
              SectionTitle({ title: '最近搜索', more: '清空', action: () => { this.app.recentSearches = [] } })
              ChoiceGroup({ title: '', options: this.app.recentSearches, selected: -1, choose: (i: number) => {
                this.input = this.app.recentSearches[i]
                this.submit()
              } })
            }
            if (this.query.section === Feed.All || this.query.section === Feed.Posts) {
              SectionTitle({ title: '推荐话题' })
              this.topicsList()
            }
            if (this.query.section !== Feed.People) {
              SuggestionsView({ app: this.app, query: this.query, beforeOpen: () => {
                this.getUIContext().getFocusController().clearFocus()
              } })
            } else if (!this.app.recentSearches.length) {
              Text('输入昵称查找同学').fontSize(15).fontColor(Ink.muted).margin({ top: 30 })
            }
          }.width('100%').padding(18)
        }.layoutWeight(1).align(Alignment.Top)
      } else if (this.query.section === Feed.People) {
        this.peopleList()
      } else {
        this.contents()
      }
    }.layoutWeight(1).height('100%')
  }

  @Builder
  sidebar() {
    Scroll() {
      Column({ space: 12 }) {
        if (this.query.section === Feed.Tasks) {
          Filters({ query: this.query, showSort: true, apply: (q: Query) => this.change(q) })
        } else {
          Column({ space: 14 }) {
            SectionTitle({ title: '推荐话题', more: this.query.tag ? '清除话题' : '', action: () => this.tag('') })
            this.topicsList()
          }.width('100%').padding({ left: 18, right: 12, top: 10 })
        }
        if (this.rows.items.length) {
          Divider().color(Ink.line)
          SuggestionsView({ app: this.app, query: this.query, exclude: this.rows.items.slice(0, 3),
            allTasks: () => this.switchTo(Feed.Tasks) }).padding({ left: 18, right: 16 })
        }
      }.width('100%').padding({ bottom: 20 })
    }.width('34%').constraintSize({ minWidth: 244, maxWidth: 316 }).height('100%').align(Alignment.Top)
  }

  build() {
    Column() {
      this.top()
      Row() {
        this.mainList()
        if (this.sideVisible()) {
          Divider().vertical(true).color(Ink.line).height('100%')
          this.sidebar()
        }
      }.width('100%').layoutWeight(1)
    }.width('100%').height('100%').constraintSize({ maxWidth: 1080 })
      .bindSheet($$this.sheet, this.panelContents(), { height: SheetSize.FIT_CONTENT, showClose: false,
        backgroundColor: Ink.paper })
  }
}
