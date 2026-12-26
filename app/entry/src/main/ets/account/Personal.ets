import { Balance } from './Balance'
import { VERSION_NAME } from 'BuildProfile'
import { PointAccountView, UserHomepageView } from '../business/api'
import { Campus, issue, Page } from '../business/Campus'
import { Avatar, confirmAction, Ink, MenuRow } from '../ui/Common'

@ComponentV2
export struct Personal {
  @Require @Param app: Campus
  @Local points: PointAccountView | undefined = undefined
  @Local me: UserHomepageView | undefined = undefined
  @Local busy: boolean = false
  @Local failure: string = ''
  @Local refreshing: boolean = false
  private request: number = 0

  aboutToAppear(): void {
    this.load()
  }

  @Monitor('app.tab', 'app.profile', 'app.taskVersion', 'app.pointsVersion', 'app.relationsVersion',
    'app.destination', 'app.alertVersion', 'app.foreground')
  enter(): void {
    if (this.app.tab === 4 && !this.app.destination && this.app.foreground) this.load()
  }

  @Monitor('app.userId')
  identity(): void {
    this.me = undefined
    this.points = undefined
    this.load()
  }

  private async load(): Promise<void> {
    const request = ++this.request
    if (!this.app.userId) return
    this.failure = ''
    try {
      const points = (await this.app.api.points.account()).data.data
      if (request === this.request) this.points = points
      const data = (await this.app.api.profile.getUserHomepage(this.app.userId)).data.data
      if (request === this.request) this.me = data
    } catch (error) {
      if (request === this.request) this.failure = issue(error as Error)
    } finally {
      if (request === this.request) this.refreshing = false
    }
  }

  private async signOut(): Promise<void> {
    if (!this.busy && await confirmAction(this.getUIContext(), '退出登录？', '退出后仍可浏览公开内容。', '退出登录')) {
      this.busy = true
      await this.app.logout()
      this.busy = false
    }
  }

  @Builder
  identityPanel() {
    Row({ space: 13 }) {
      Stack() {
        Avatar({ diameter: 64, name: this.app.profile?.nickname ?? '', userId: this.app.userId,
          url: this.app.profile?.avatarUrl ? this.app.profile?.avatarUrl + '?v=' + this.app.avatarVersion : undefined })
      }.padding(3).borderRadius(35).backgroundColor(Ink.paper)
      Column({ space: 6 }) {
        Row({ space: 5 }) {
          Text(this.app.profile?.nickname || '校园用户').fontColor(Ink.text).fontSize(21).fontWeight(FontWeight.Bold)
            .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).flexShrink(1)
          SymbolGlyph($r('sys.symbol.chevron_right')).fontColor([Ink.secondary]).fontSize(14)
        }
        Text(this.app.profile?.bio || this.app.profile?.college || '查看个人主页')
          .fontColor(Ink.secondary).fontSize(14).lineHeight(21).maxLines(2).textOverflow({ overflow: TextOverflow.Ellipsis })
      }.alignItems(HorizontalAlign.Start).layoutWeight(1)
    }.width('100%').padding({ top: 3, bottom: 6 }).onClick(() => this.app.open(Page.Profile, { id: this.app.userId }))
    Flex({ wrap: FlexWrap.Wrap, alignItems: ItemAlign.Center, justifyContent: FlexAlign.SpaceBetween }) {
      Row({ space: 20 }) {
        ForEach(['关注', '粉丝'], (label: string, i: number) => {
          Row({ space: 6 }) {
            Text(String((i ? this.me?.followerCount : this.me?.followingCount) ?? '—')).fontSize(18)
              .fontColor(Ink.text).fontWeight(FontWeight.Bold)
            Text(label).fontColor(Ink.secondary).fontSize(14)
          }.height(44).accessibilityGroup(true).onClick(() => this.app.open(Page.Relations,
            { id: this.app.userId, index: i }))
        })
      }.margin({ right: 12 })
      Row({ space: 5 }) {
        SymbolGlyph(this.app.profile?.verified ? $r('sys.symbol.checkmark_shield_fill') : $r('sys.symbol.checkmark_shield'))
          .fontColor([this.app.profile?.verified ? Ink.green : Ink.brand]).fontSize(16)
        Text(this.app.profile?.verified ? '已通过校园实名' : '去校园实名').fontSize(13)
          .fontColor(this.app.profile?.verified ? Ink.green : Ink.brand)
        SymbolGlyph($r('sys.symbol.chevron_right')).fontColor([Ink.muted]).fontSize(12)
      }.height(44).accessibilityGroup(true).onClick(() => this.app.open(Page.Verification))
    }.width('100%')
  }

  @Builder
  guest() {
    Row({ space: 16 }) {
      Avatar({ diameter: 66 })
      Column({ space: 6 }) {
        Text('未登录').fontSize(20).fontWeight(FontWeight.Bold).fontColor(Ink.text)
        Text('登录后查看帖子、评论和收藏').fontSize(14).fontColor(Ink.secondary)
      }.layoutWeight(1).alignItems(HorizontalAlign.Start)
    }.width('100%').padding({ top: 14, bottom: 24 }).onClick(() => this.app.open(Page.Auth))
    Row({ space: 14 }) {
      Button('登录').fontColor(Ink.paper).fontSize(16).backgroundColor(Ink.brand).layoutWeight(1).height(44)
        .onClick(() => this.app.open(Page.Auth))
      Button('注册账号').fontColor(Ink.brand).fontSize(16).backgroundColor(Ink.soft).layoutWeight(1).height(44)
        .onClick(() => this.app.open(Page.Auth, { text: 'register' }))
    }.width('100%').margin({ bottom: 14 })
  }

  @Builder
  masthead() {
    Stack({ alignContent: Alignment.TopEnd }) {
      Image($r('app.media.profile_landscape')).width('57%').constraintSize({ maxWidth: 244 }).aspectRatio(2.72)
        .objectFit(ImageFit.Contain).margin({ right: -10, top: 33 }).opacity(0.55).accessibilityLevel('no')
      Column() {
        Row() {
          Text('我的').fontColor(Ink.text).fontSize(23).fontWeight(FontWeight.Bold).layoutWeight(1)
          if (this.app.userId) {
            Row({ space: 5 }) {
              SymbolGlyph($r('sys.symbol.square_and_pencil')).fontSize(16).fontColor([Ink.brand])
              Text('编辑资料').fontSize(14).fontColor(Ink.brand).fontWeight(FontWeight.Medium)
            }.height(42).accessibilityGroup(true).onClick(() => this.app.open(Page.ProfileEdit))
          }
        }.width('100%').height(54)
        if (this.app.userId) {
          this.identityPanel()
        } else {
          this.guest()
        }
      }.width('100%').padding({ left: 18, right: 18, bottom: 5 })
    }.width('100%').clip(true).linearGradient({ direction: GradientDirection.Bottom,
      colors: [[Ink.paper, 0], ['#F9F3FA', 0.35], [Ink.paper, 0.78]] })
  }

  @Builder
  shortcut(label: string, icon: Resource, tint: string, index: number) {
    Column({ space: 8 }) {
      SymbolGlyph(icon).fontSize(24).fontColor([tint])
      Text(label).fontSize(14).fontColor(Ink.text)
    }.layoutWeight(1).constraintSize({ minHeight: 82 }).justifyContent(FlexAlign.Center).accessibilityGroup(true)
      .onClick(() => this.app.signedIn(() => this.app.open(Page.Posts, { index })))
  }

  @Builder
  settings() {
    Column() {
      MenuRow({ title: '我的举报', icon: $r('sys.symbol.person_shield'), action: () => this.app.open(Page.Reports) })
      MenuRow({ title: '黑名单', icon: $r('sys.symbol.person_xmark'), action: () => this.app.open(Page.Blocked) })
      MenuRow({ title: '账号安全', icon: $r('sys.symbol.lock'), action: () => this.app.open(Page.Security) })
    }.width('100%').backgroundColor(Ink.paper).borderRadius(16).padding({ left: 15, right: 15 })
    Text('退出登录').width('100%').height(46).textAlign(TextAlign.Center).fontSize(15).fontColor(Ink.secondary)
      .backgroundColor(Ink.paper).borderRadius(16).enabled(!this.busy).onClick(() => this.signOut())
  }

  build() {
    Refresh({ refreshing: $$this.refreshing }) {
      Scroll() {
        Column() {
          this.masthead()
          if (this.app.userId) {
            Column() {
              if (this.points) {
                Balance({ app: this.app, points: this.points, compact: true })
              }
              if (this.failure) {
                Text(this.failure + '，点击重试').fontColor(Ink.red).fontSize(14).height(40).onClick(() => this.load())
              }
            }.width('100%').padding({ left: 16, right: 16, bottom: 15 }).backgroundColor(Ink.paper)
          }
          Column({ space: 10 }) {
            Row() {
              this.shortcut('我的帖子', $r('sys.symbol.doc_text_fill'), Ink.brand, 0)
              this.shortcut('我的评论', $r('sys.symbol.message_fill'), Ink.green, 1)
              this.shortcut('我的收藏', $r('sys.symbol.star_fill'), '#CC811E', 2)
            }.width('100%').backgroundColor(Ink.paper).borderRadius(16)
            if (this.app.userId) {
              this.settings()
            }
            Text('CampusBridge  ' + VERSION_NAME).fontSize(12).fontColor(Ink.muted).margin({ top: 2, bottom: 15 })
          }.width('100%').padding({ left: 12, right: 12, top: 11 })
        }.width('100%')
      }.height('100%').width('100%').align(Alignment.Top).scrollBar(BarState.Off)
    }.width('100%').height('100%').backgroundColor(Ink.faint).onRefreshing(() => {
      if (this.app.userId) this.load()
      else this.refreshing = false
    })
  }
}
