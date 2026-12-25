import { VERSION_NAME } from 'BuildProfile'
import { PointAccountView, UserHomepageView } from '../business/api'
import { Campus, issue, Page } from '../business/Campus'
import { Avatar, confirmAction, Header, Ink, MenuRow, toast } from '../ui/Common'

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

  @Monitor('app.tab', 'app.profile', 'app.taskVersion', 'app.relationsVersion')
  enter(): void {
    if (this.app.tab === 4) this.load()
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

  private async checkIn(): Promise<void> {
    if (this.busy || this.points?.checkedInToday) return
    this.busy = true
    try {
      this.points = (await this.app.api.points.checkIn()).data.data
      this.request++
      toast(this.getUIContext(), '签到成功，已领取 5 积分')
    } catch (error) {
      toast(this.getUIContext(), issue(error as Error))
      await this.load()
    } finally {
      this.busy = false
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
  account() {
    Row({ space: 14 }) {
      Avatar({ diameter: 64, name: this.app.profile?.nickname ?? '',
        url: this.app.profile?.avatarUrl ? this.app.profile?.avatarUrl + '?v=' + this.app.avatarVersion : undefined })
      Column({ space: 7 }) {
        Text(this.app.profile?.nickname || '校园用户').fontColor(Ink.text).fontSize(21).fontWeight(FontWeight.Bold)
          .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis })
        Text(this.app.profile?.bio || this.app.profile?.college || '查看个人主页')
          .fontColor(Ink.muted).fontSize(14).maxLines(2).textOverflow({ overflow: TextOverflow.Ellipsis })
      }.alignItems(HorizontalAlign.Start).layoutWeight(1)
      SymbolGlyph($r('sys.symbol.chevron_right')).fontColor([Ink.muted]).fontSize(16)
    }.width('100%').padding({ top: 7, bottom: 12 }).onClick(() => this.app.open(Page.Profile, { id: this.app.userId }))
    Row({ space: 24 }) {
      Text((this.me?.followingCount ?? '—') + ' 关注').fontColor(Ink.text).fontSize(15).height(44)
        .onClick(() => this.app.open(Page.Relations, { id: this.app.userId, index: 0 }))
      Text((this.me?.followerCount ?? '—') + ' 粉丝').fontColor(Ink.text).fontSize(15).height(44)
        .onClick(() => this.app.open(Page.Relations, { id: this.app.userId, index: 1 }))
      Blank()
      Text(this.app.profile?.verified ? '已通过校园实名' : '去校园实名').fontSize(14).height(44)
        .fontColor(this.app.profile?.verified ? Ink.green : Ink.brand).onClick(() => this.app.open(Page.Verification))
    }.width('100%')
    if (this.points) {
      Row({ space: 8 }) {
        Column({ space: 5 }) {
          Text('可用积分').fontSize(13).fontColor(Ink.muted)
          Text(String(this.points.balance ?? 0)).fontSize(25).fontColor(Ink.brand).fontWeight(FontWeight.Bold)
        }.alignItems(HorizontalAlign.Start).layoutWeight(1)
        Column({ space: 5 }) {
          Text('冻结积分').fontSize(13).fontColor(Ink.muted)
          Text(String(this.points.frozenBalance ?? 0)).fontSize(25).fontColor(Ink.text).fontWeight(FontWeight.Bold)
        }.alignItems(HorizontalAlign.Start).layoutWeight(1)
        Button(this.points.checkedInToday ? '已签到' : '签到 +5').fontSize(14)
          .backgroundColor(this.points.checkedInToday ? Ink.paper : Ink.brand)
          .fontColor(this.points.checkedInToday ? Ink.brand : Ink.paper)
          .enabled(!this.busy && !this.points.checkedInToday).onClick(() => this.checkIn())
      }.width('100%').backgroundColor(Ink.soft).padding(17).borderRadius(16).margin({ top: 8, bottom: 6 })
        .onClick(() => this.app.open(Page.Points))
    }
    if (this.failure) {
      Text(this.failure + '，点击重试').fontColor(Ink.red).fontSize(14).onClick(() => this.load())
    }
    MenuRow({ title: '积分明细', icon: $r('sys.symbol.list_square'),
      detail: this.points ? '近 7 天已签到 ' + (this.points.recentCheckInDates?.length ?? 0) + ' 天' : '',
      action: () => this.app.open(Page.Points) })
    Divider().color(Ink.line)
    MenuRow({ title: '我的帖子', icon: $r('sys.symbol.doc_text'), action: () => this.app.open(Page.Posts) })
    MenuRow({ title: '我的评论', icon: $r('sys.symbol.message'), action: () => this.app.open(Page.Posts, { index: 1 }) })
    MenuRow({ title: '我的收藏', icon: $r('sys.symbol.bookmark'), action: () => this.app.open(Page.Posts, { index: 2 }) })
    Divider().color(Ink.line)
    MenuRow({ title: '我的举报', icon: $r('sys.symbol.person_shield'), action: () => this.app.open(Page.Reports) })
    MenuRow({ title: '黑名单', icon: $r('sys.symbol.person_xmark'), action: () => this.app.open(Page.Blocked) })
    MenuRow({ title: '账号安全', icon: $r('sys.symbol.lock'), action: () => this.app.open(Page.Security) })
    MenuRow({ title: '退出登录', icon: $r('sys.symbol.arrow_left'), action: () => this.signOut() })
  }

  @Builder
  guest() {
    Column({ space: 10 }) {
      Avatar({ diameter: 74 })
      Button('登录').fontColor(Ink.paper).fontSize(16).backgroundColor(Ink.brand).width(152).height(44)
        .margin({ top: 12 }).onClick(() => this.app.open(Page.Auth))
      Text('注册账号').fontColor(Ink.brand).fontSize(15).height(44)
        .onClick(() => this.app.open(Page.Auth, { text: 'register' }))
    }.width('100%').padding({ top: 12, bottom: 32 })
  }

  build() {
    Column() {
      Header({ title: '我的', label: this.app.userId ? '编辑资料' : '',
        action: () => this.app.open(Page.ProfileEdit) })
      Refresh({ refreshing: $$this.refreshing }) {
        Scroll() {
          Column() {
            if (this.app.userId) {
              this.account()
            } else {
              this.guest()
            }
            Text('CampusBridge  ' + VERSION_NAME).fontSize(12).fontColor(Ink.muted).margin({ top: 14, bottom: 23 })
          }.width('100%').padding({ left: 18, right: 18 })
        }.height('100%').align(Alignment.Top)
      }.layoutWeight(1).onRefreshing(() => {
        if (this.app.userId) this.load()
        else this.refreshing = false
      })
    }.width('100%').height('100%')
  }
}
