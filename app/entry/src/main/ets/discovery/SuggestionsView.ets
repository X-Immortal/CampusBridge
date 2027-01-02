import { ContentItemView } from '../business/api'
import { Campus, Page } from '../business/Campus'
import { Ink, SectionTitle } from '../ui/Common'
import { Feed, Query } from './query'
import { recentPublications, suggestedPosts, suggestedTasks, Suggestion } from './suggestions'

@ComponentV2
export struct SuggestionsView {
  @Require @Param app: Campus
  @Param query: Query = new Query()
  @Param exclude: ContentItemView[] = []
  @Param userId: string = ''
  @Event beforeOpen: () => void = () => {}
  @Param allTasks: (() => void) | undefined = undefined
  @Local tasks: Suggestion[] = []
  @Local posts: Suggestion[] = []
  @Local recent: Suggestion[] = []
  private version: number = 0

  aboutToAppear(): void {
    this.update()
  }

  aboutToDisappear(): void {
    this.version++
  }

  @Monitor('app.feedVersion', 'app.userId', 'query', 'userId')
  update(): void {
    const version = ++this.version
    this.tasks = []
    this.posts = []
    this.recent = []
    if (this.userId) {
      recentPublications(this.app.api.profile, this.userId).then((items: Suggestion[]) => {
        if (version === this.version) this.recent = items
      }).catch(() => {})
      return
    }
    if (this.query.section !== Feed.Posts) {
      suggestedTasks(this.app.api.discovery, this.query, this.exclude).then((items: Suggestion[]) => {
        if (version === this.version) this.tasks = items
      }).catch(() => {})
    }
    if (this.query.section !== Feed.Tasks) {
      suggestedPosts(this.app.api.discovery, this.query, this.exclude).then((items: Suggestion[]) => {
        if (version === this.version) this.posts = items
      }).catch(() => {})
    }
  }

  @Monitor('app.relationsVersion')
  followingChanged(): void {
    if (this.query.following) this.update()
  }

  @Builder
  rows(items: Suggestion[]) {
    ForEach(items, (item: Suggestion) => {
      Row({ space: 10 }) {
        if (this.userId) {
          Text(item.task ? '任务' : '帖子').fontSize(13).fontColor(Ink.muted)
        }
        Column({ space: 5 }) {
          Text(item.title).fontSize(15).fontColor(Ink.text).maxLines(this.userId ? 1 : 2)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
          if (!this.userId && item.info) {
            Text(item.info).fontSize(13).lineHeight(19).fontColor(Ink.muted)
              .lineBreakStrategy(LineBreakStrategy.BALANCED)
          }
        }.layoutWeight(1).alignItems(HorizontalAlign.Start)
        if (this.userId) {
          Text(item.info).fontSize(12).fontColor(Ink.muted)
        } else {
          SymbolGlyph($r('sys.symbol.chevron_right')).fontSize(12).fontColor([Ink.muted])
        }
      }.width('100%').padding({ top: 12, bottom: 12 }).constraintSize({ minHeight: 44 })
        .onClick(() => {
          this.beforeOpen()
          this.app.open(item.task ? Page.Task : Page.Post, { id: item.id })
        })
    }, (item: Suggestion) => (item.task ? 't' : 'p') + item.id + ':' + item.title + ':' + item.info)
  }

  build() {
    Column() {
      if (this.recent.length) {
        SectionTitle({ title: '最近发布', more: '查看主页', action: () => this.app.open(Page.Profile, { id: this.userId }) })
        this.rows(this.recent)
      }
      if (this.tasks.length) {
        SectionTitle({ title: this.query.section === Feed.Tasks && !this.query.latest ? '最新发布' : '即将截止',
          more: this.query.section === Feed.All && this.allTasks ? '全部' : '', action: () => this.allTasks?.() })
        this.rows(this.tasks)
      }
      if (this.posts.length) {
        SectionTitle({ title: this.query.tag || this.query.following ? '更多帖子' : '推荐帖子' })
          .margin({ top: this.tasks.length ? 15 : 0 })
        this.rows(this.posts)
      }
    }.width('100%').alignItems(HorizontalAlign.Start)
  }
}
