import { attachment } from '../agent/context'
import { UserHomepageView } from '../business/api'
import { Campus, Page, issue, Route } from '../business/Campus'
import { FeedCard } from '../discovery/FeedCard'
import { Feed, Query } from '../discovery/query'
import { Avatar, Chip, Header, Ink, NextFrame, Notice, Sections, toast } from '../ui/Common'
import { Result, Rows, Tail } from '../ui/Rows'
import { Follow } from './Follow'
import { changeBlock } from './Relations'
import { Cooperation, ReplyHistory, ReviewRow } from './ProfileContent'
import { postFilters, postStatus, updateReaction } from '../community/posts'
import { ProfileTab, Publication, publications } from './publications'

const titles: string[] = ['我的帖子', '任务', '合作评价', '我的评论', '我的收藏']
const searchHints: string[] = ['搜索我的帖子', '', '', '搜索评论或原帖', '搜索收藏的帖子']
const empty: string[] = ['还没有发布帖子', '还没有公开的任务', '暂无评价', '还没有发表过评论', '还没有收藏帖子']
const statuses: string[] = ['全部状态'].concat(postFilters.map((s: string) => postStatus(s)))

@ObservedV2
class Timeline {
  @Trace rows: Rows<Publication> = new Rows<Publication>(12, (row: Publication) => row.id)
  @Trace input: string = ''
  @Trace keyword: string = ''
  @Trace tag: string = ''
  @Trace filter: number = 0
  stale: boolean = true
  offset: number = 0
  row: number = -1
}

@ComponentV2
export struct Profile {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Param records: boolean = false
  @Local user: UserHomepageView | undefined = undefined
  @Local error: string = ''
  @Local tab: ProfileTab = ProfileTab.Posts
  @Local pane: Timeline = new Timeline()
  private timelines: Map<number, Timeline> = new Map()
  private request: number = 0
  private timer: number = -1
  private scroller: ListScroller = new ListScroller()

  private userId(): number {
    return this.route.id ?? this.app.userId
  }

  private self(): boolean {
    return this.userId() === this.app.userId
  }

  aboutToAppear(): void {
    this.loadUser()
    this.select(this.records && this.route.index === 1 ? ProfileTab.Comments :
      this.records && this.route.index === 2 ? ProfileTab.Bookmarks : ProfileTab.Posts)
  }

  aboutToDisappear(): void {
    clearTimeout(this.timer)
    this.timelines.clear()
  }

  @Monitor('app.userId')
  identity(): void {
    this.timelines.clear()
    this.loadUser()
    this.select(ProfileTab.Posts)
  }

  @Monitor('app.relationsVersion', 'app.profile', 'app.taskVersion')
  async loadUser(): Promise<void> {
    if (this.records || !this.userId()) return
    const key = ++this.request
    this.error = ''
    try {
      const info = (await this.app.api.profile.getUserHomepage(this.userId())).data.data
      if (key !== this.request) return
      this.user = info
      if (!info) this.error = '这位同学的主页暂不可见'
      if (this.app.userId && !this.self()) {
        const status = (await this.app.api.chat.checkBlock(this.userId())).data.data
        if (key === this.request) this.app.blocked.set(this.userId(), !!status?.blocked)
      }
    } catch (error) {
      if (key !== this.request) return
      if (!this.user) this.error = issue(error as Error)
      else toast(this.getUIContext(), issue(error as Error))
    }
  }

  private load(reset: boolean, keep: boolean = false): void {
    const pane = this.pane
    const tab = this.tab
    pane.stale = false
    pane.rows.load((page: number, size: number): Promise<Result<Publication>> =>
      publications(this.app.api, this.userId(), this.self(), tab, page, pane.keyword, pane.tag, pane.filter, size), reset, keep)
  }

  @Monitor('app.feedVersion')
  reload(): void {
    this.timelines.forEach((pane: Timeline) => { pane.stale = true })
    this.load(true, true)
  }

  @Monitor('app.commentChange')
  commentsChanged(): void {
    const change = this.app.commentChange
    if (!change) return
    this.timelines.forEach((list: Timeline) => {
      const item = list.rows.items.find((item: Publication) => item.card?.itemType === 'POST' && item.id === change.postId)
      if (item?.card) item.card.replyCount = change.total
    })
    const comments = this.timelines.get(ProfileTab.Comments)
    if (comments) {
      if (this.tab === ProfileTab.Comments) this.load(true, true)
      else comments.stale = true
    }
  }

  @Monitor('app.reaction')
  reaction(): void {
    const change = this.app.reaction
    if (!change) return
    this.timelines.forEach((list: Timeline) => {
      list.rows.items.forEach((item: Publication) => updateReaction(item.card, change))
    })
    if (change.like) return
    const pane = this.timelines.get(ProfileTab.Bookmarks)
    if (!pane) return
    if (change.active) {
      if (pane === this.pane) this.load(true, true)
      else pane.stale = true
      return
    }
    this.getUIContext().animateTo({ duration: 200 }, () => {
      pane.rows.items = pane.rows.items.filter((item: Publication) => item.id !== change.postId)
      pane.rows.total = pane.rows.items.length
    })
  }

  private select(tab: ProfileTab): void {
    if (this.timelines.has(tab) && this.tab === tab) return
    clearTimeout(this.timer)
    const switching = this.timelines.has(this.tab)
    if (switching) this.remember()
    this.tab = tab
    const pane = this.timelines.get(tab) ?? new Timeline()
    this.pane = pane
    this.timelines.set(tab, pane)
    if (pane.keyword !== pane.input.trim()) this.apply()
    else if (pane.stale) this.load(true, !!pane.rows.items.length)
    if (switching) this.restore(pane)
  }

  private remember(): void {
    const pane = this.pane
    pane.row = -1
    pane.offset = 0
    try {
      const header = this.scroller.getItemRect(0)
      if (header.height > 0 && header.y + header.height > 0) {
        pane.offset = Math.max(0, -header.y)
        return
      }
      // 以吸顶栏目下方的第一条可见记录为准，图片加载前后的列表总高度可能不同。
      const at = this.scroller.getVisibleListContentInfo(20, 54)
      const row = at.itemIndexInGroup ?? 0
      pane.offset = this.scroller.getItemRectInGroup(1, row).y
      pane.row = row
    } catch (error) {
      // 列表尚未完成布局，切回时从顶部开始。
    }
  }

  private restore(pane: Timeline): void {
    const ui = this.getUIContext()
    ui.postFrameCallback(new NextFrame((): void => {
      if (this.pane !== pane || !this.timelines.size) return
      if (pane.row < 0) {
        this.scroller.scrollTo({ xOffset: 0, yOffset: pane.offset, animation: false })
        return
      }
      this.scroller.scrollToItemInGroup(1, pane.row, false, ScrollAlign.START)
      ui.postFrameCallback(new NextFrame((): void => {
        if (this.pane !== pane || pane.row < 0 || !this.timelines.size) return
        try {
          const rect = this.scroller.getItemRectInGroup(1, pane.row)
          if (rect.height) this.scroller.scrollBy(0, rect.y - pane.offset)
        } catch (error) {
          // 记录被移除时使用列表已定位到的位置。
        }
      }))
    }))
  }

  private apply(): void {
    clearTimeout(this.timer)
    this.pane.row = -1
    this.pane.offset = 0
    this.pane.keyword = this.pane.input.trim()
    this.load(true)
  }

  private topic(tag: string): void {
    if (this.tab === ProfileTab.Bookmarks) {
      this.pane.tag = this.pane.tag === tag ? '' : tag
      this.apply()
    } else {
      const query = new Query().select(Feed.Posts)
      query.tag = tag
      this.app.open(Page.Search, { query })
    }
  }

  private relations(index: number): void {
    this.app.signedIn(() => this.app.open(Page.Relations, { id: this.userId(), index, text: this.user?.nickname }))
  }

  private chat(): void {
    this.app.signedIn(() => {
      if (!this.self()) this.app.open(Page.Conversation, { id: this.userId(), text: this.user?.nickname })
    })
  }

  private block(): void {
    this.app.signedIn(() => changeBlock(this.getUIContext(), this.app, this.userId(),
      this.user?.nickname || '同学', !this.app.blocked.get(this.userId())))
  }

  @Builder
  tags(label: string, values: string[], accent: boolean) {
    Text(label).fontColor(Ink.muted).fontSize(13).margin({ top: 6, right: 6 })
    ForEach(values, (value: string) => {
      Text(value).fontSize(13).fontColor(accent ? Ink.brand : Ink.secondary)
        .padding({ left: 9, right: 9, top: 4, bottom: 4 }).borderRadius(9)
        .backgroundColor(accent ? Ink.soft : Ink.faint).margin({ top: 6, right: 6 })
    })
  }

  @Builder
  bio() {
    Column({ space: 9 }) {
      Stack({ alignContent: Alignment.TopEnd }) {
        Image($r('app.media.profile_landscape')).width('43%').constraintSize({ maxWidth: 208 }).aspectRatio(2.72).opacity(0.7).objectFit(ImageFit.Contain)
          .margin({ right: -16 }).accessibilityLevel('no')
        Row({ space: 13 }) {
          Avatar({ url: this.user?.avatarUrl && this.self() ?
            this.user.avatarUrl + '?v=' + this.app.avatarVersion : this.user?.avatarUrl, name: this.user?.nickname ?? '',
            userId: this.userId(), diameter: 65 })
          Column({ space: 5 }) {
            Row({ space: 6 }) {
              Text(this.user?.nickname || '同学').fontColor(Ink.text).fontSize(20).fontWeight(FontWeight.Bold)
                .maxLines(2).textOverflow({ overflow: TextOverflow.Ellipsis }).flexShrink(1)
              if (this.user?.verified) {
                SymbolGlyph($r('sys.symbol.checkmark_circle')).fontColor([Ink.green]).fontSize(16).accessibilityText('已实名')
              }
            }.padding({ right: '29%' })
            if (this.user?.campus || this.user?.college) {
              Text([this.user?.campus ? this.user.campus + '校区' : '', this.user?.college].filter(Boolean).join(' · '))
                .fontColor(Ink.muted).fontSize(13).lineHeight(19)
            }
            Row({ space: 17 }) {
              Text((this.user?.followingCount ?? 0) + ' 关注').fontColor(Ink.text).fontSize(14).height(28)
                .onClick(() => this.relations(0))
              Text((this.user?.followerCount ?? 0) + ' 粉丝').fontColor(Ink.text).fontSize(14).height(28)
                .onClick(() => this.relations(1))
            }
          }.alignItems(HorizontalAlign.Start).layoutWeight(1)
        }.width('100%')
      }.width('100%')
      if (this.user?.bio) {
        Text(this.user.bio).fontColor(Ink.secondary).fontSize(14).lineHeight(22)
      }
      if (this.user?.skillTags?.length || this.user?.interestTags?.length) {
        Flex({ wrap: FlexWrap.Wrap, alignItems: ItemAlign.Center }) {
          if (this.user?.interestTags?.length) {
            this.tags('兴趣', this.user.interestTags, false)
          }
          if (this.user?.skillTags?.length) {
            this.tags('技能', this.user.skillTags, true)
          }
        }.width('100%')
      }
      Row({ space: 11 }) {
        if (this.self()) {
          Button('编辑资料').height(35).fontSize(14).fontColor(Ink.secondary)
            .backgroundColor(Ink.paper).border({ radius: 18, color: Ink.line, width: 1 })
            .onClick(() => this.app.open(Page.ProfileEdit))
        } else {
          Follow({ app: this.app, userId: this.userId(), followed: this.user?.followedByCurrentUser ?? false,
            mutual: this.user?.mutualFollow ?? false })
          if (this.app.blocked.get(this.userId())) {
            Button('解除拉黑').fontSize(14).fontColor(Ink.brand).height(35).backgroundColor(Ink.soft)
              .onClick(() => this.block())
          } else {
            Button('私信').height(35).fontSize(14).fontColor(Ink.text)
              .backgroundColor(Ink.paper).border({ radius: 18, color: Ink.line, width: 1 }).onClick(() => this.chat())
          }
          SymbolGlyph($r('sys.symbol.ellipsis_circle')).fontSize(21).fontColor([Ink.secondary]).padding(9)
            .accessibilityText('更多')
            .bindMenu([{ value: '咨询助手', action: () => this.app.signedIn(() => this.app.open(Page.Assistant, {
              source: { attachments: [attachment({ type: 'user', userId: this.userId() }, this.user?.nickname)] }
            })) }, { value: this.app.blocked.get(this.userId()) ? '解除拉黑' : '拉黑', action: () => this.block() },
              { value: '举报用户', action: () => this.app.report('USER', this.userId(), this.user?.nickname) }])
        }
      }.height(44)
    }.alignItems(HorizontalAlign.Start).width('100%').padding({ left: 16, right: 16, top: 12, bottom: 6 })
  }

  @Builder
  tabs() {
    Column() {
      if (!this.records) {
        Sections({ labels: this.self() ? ['帖子', '任务', '合作评价', '评论', '收藏'] : ['帖子', '任务', '合作评价'],
          selected: this.tab, change: (i: number) => this.select(i) })
        Divider().color(Ink.line)
      }
    }.width('100%').backgroundColor(Ink.paper)
  }

  @Builder
  filters() {
    Column({ space: 9 }) {
      Row({ space: 10 }) {
        Search({ value: this.pane.input, placeholder: searchHints[this.tab] }).height(40).layoutWeight(1)
          .fontColor(Ink.text).textFont({ size: 14 }).placeholderFont({ size: 14 }).placeholderColor(Ink.muted)
          .backgroundColor(Ink.faint).borderRadius(20).maxLength(100).onSubmit(() => this.apply())
          .onChange((v: string) => {
            this.pane.input = v
            clearTimeout(this.timer)
            if (v.trim() !== this.pane.keyword) this.timer = setTimeout(() => this.apply(), 300)
          })
        if (this.tab === ProfileTab.Posts) {
          Select(statuses.map((label: string): SelectOption => ({ value: label })))
            .selected(this.pane.filter).value(statuses[this.pane.filter]).font({ size: 14 }).fontColor(Ink.text)
            .backgroundColor(Ink.faint).borderRadius(20).height(40).onSelect((i: number) => {
              this.pane.filter = i
              this.apply()
            })
        }
      }.width('100%')
      if (this.pane.tag) {
        Chip({ label: '#' + this.pane.tag, close: true, active: true, action: () => this.topic('') })
      }
    }.alignItems(HorizontalAlign.Start).padding({ top: 13, left: 16, right: 16, bottom: 6 }).width('100%')
  }

  @Builder
  content(item: Publication) {
    if (item.card) {
      FeedCard({ app: this.app, item: item.card, status: item.status ?? '', keyword: this.pane.keyword,
        hideAuthor: this.tab !== ProfileTab.Bookmarks,
        selectTag: (tag: string) => this.topic(tag) })
    } else if (item.comments) {
      ReplyHistory({ app: this.app, group: item.comments, keyword: this.pane.keyword })
    } else if (item.review) {
      ReviewRow({ app: this.app, review: item.review, nickname: this.user?.nickname ?? '' })
    }
  }

  private emptyText(): string {
    if (!this.pane.keyword && !this.pane.filter && !this.pane.tag) return empty[this.tab]
    return this.tab === ProfileTab.Comments ? '没有找到相关评论' : '没有符合条件的帖子'
  }

  build() {
    Column() {
      Header({ app: this.app, title: this.records ? titles[this.tab] : '个人主页' })
      if (!this.records && !this.user) {
        Notice({ title: this.error, busy: !this.error, label: '重试', action: () => this.loadUser() }).layoutWeight(1)
      } else {
        Refresh({ refreshing: $$this.pane.rows.refreshing }) {
          List({ scroller: this.scroller }) {
            if (!this.records) {
              ListItem() { this.bio() }
            }
            ListItemGroup({ header: this.tabs() }) {
              if (this.self() && searchHints[this.tab]) {
                ListItem() { this.filters() }
              }
              if (this.tab === ProfileTab.Reviews && this.user?.reviewSummary) {
                ListItem() { Cooperation({ summary: this.user.reviewSummary }) }
              }
              ForEach(this.pane.rows.items, (item: Publication) => {
                ListItem() { this.content(item) }
              }, (item: Publication) => this.tab + ':' + this.pane.rows.revision + ':' + item.id)
              ListItem() {
                if (this.pane.rows.items.length) {
                  Tail({ busy: this.pane.rows.busy, more: this.pane.rows.items.length < this.pane.rows.total,
                    error: this.pane.rows.error, next: () => this.load(false) })
                } else {
                  Notice({ title: this.pane.rows.error || this.emptyText(), busy: this.pane.rows.busy,
                    illustration: this.pane.rows.error ? undefined : this.tab === ProfileTab.Comments ? $r('app.media.letter') :
                      this.tab === ProfileTab.Tasks ? $r('app.media.paper_boat') : $r('app.media.notebook'),
                    label: this.pane.rows.error ? '重试' : '', action: () => this.load(true) }).constraintSize({ minHeight: 218 })
                }
              }
            }.divider({ color: Ink.line, strokeWidth: 0.6, startMargin: 16, endMargin: 16 })
          }.sticky(StickyStyle.Header).scrollBar(BarState.Off).height('100%').width('100%').onReachEnd(() => this.load(false))
        }.layoutWeight(1).onRefreshing(() => {
          this.loadUser()
          this.load(true, true)
        })
      }
    }.width('100%').height('100%')
  }
}
