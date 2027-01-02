import { Campus, issue, Page, Route } from '../business/Campus'
import { PagedResultUserFollowView, UserBlockView, UserFollowView } from '../business/api'
import { relative } from '../business/format'
import { Avatar, confirmAction, Header, Ink, Notice, Sections, toast } from '../ui/Common'
import { Result, Rows, Tail } from '../ui/Rows'

interface Person {
  userId: string
  name: string
  avatar?: string | null
  time?: string
  mutual?: boolean
  verified?: boolean
}

export async function changeBlock(ui: UIContext, app: Campus, id: string, name: string, block: boolean): Promise<void> {
  if (!id || app.userId === id || app.pendingFollows.has(id)) return
  const owner = app.userId
  if (block && !await confirmAction(ui, '拉黑「' + name + '」？', '你们将无法互发私信，已有的关注关系也会解除。',
    '确认拉黑', '取消', true)) return
  if (owner !== app.userId || app.pendingFollows.has(id)) return
  app.pendingFollows.add(id)
  try {
    if (block) {
      await app.api.chat.blockUser(id)
      if (owner !== app.userId) return
      app.following.set(id, false)
    } else {
      await app.api.chat.unblockUser(id)
    }
    if (owner !== app.userId) return
    app.blocked.set(id, block)
    app.relationsVersion++
    toast(ui, block ? '已加入黑名单' : '已解除拉黑')
  } catch (error) {
    toast(ui, issue(error as Error))
  } finally {
    app.pendingFollows.delete(id)
  }
}

@ComponentV2
export struct Relations {
  @Require @Param app: Campus
  @Require @Param route: Route
  @Param blacklist: boolean = false
  @Local followers: boolean = false
  @Local rows: Rows<Person> = new Rows<Person>(16, (person: Person) => person.userId)

  aboutToAppear(): void {
    this.followers = this.route.index === 1
    this.load(true)
  }

  @Monitor('app.relationsVersion')
  refresh(): void {
    this.load(true, true)
  }

  private async fetch(page: number, size: number): Promise<Result<Person>> {
    const id = this.route.id ?? this.app.userId
    if (this.blacklist) {
      const list = (await this.app.api.chat.getBlockedUsers()).data.data ?? []
      return {
        items: list.map((v: UserBlockView): Person => ({ userId: v.blockedId ?? '', name: v.blockedNickname ?? '同学',
          avatar: v.blockedAvatarUrl, time: v.createdAt })), total: list.length
      }
    }
    const api = this.app.api.follows
    const data: PagedResultUserFollowView | undefined = this.followers ?
      (await api.followers(id, page, size)).data.data : (await api.following(id, page, size)).data.data
    return {
      items: data?.items?.map((v: UserFollowView): Person => ({ userId: v.userId ?? '', name: v.nickname || '校园用户',
        avatar: v.avatarUrl, verified: v.verified, time: v.followedAt, mutual: v.mutualFollow })), total: data?.total
    }
  }

  private load(reset: boolean, keep: boolean = false): void {
    this.rows.load((page: number, size: number): Promise<Result<Person>> => this.fetch(page, size), reset, keep)
  }

  @Builder
  row(person: Person) {
    Row({ space: 12 }) {
      Avatar({ name: person.name, userId: person.userId, url: person.avatar, diameter: 46 })
      Column({ space: 6 }) {
        Row({ space: 6 }) {
          Text(person.name).fontColor(Ink.text).fontSize(16).fontWeight(FontWeight.Bold)
            .maxLines(1).textOverflow({ overflow: TextOverflow.Ellipsis }).flexShrink(1)
          if (person.verified) {
            SymbolGlyph($r('sys.symbol.checkmark_circle')).fontSize(15).fontColor([Ink.brand]).accessibilityText('已实名')
          }
          if (person.mutual) {
            Text('互相关注').fontColor(Ink.brand).fontSize(12).backgroundColor(Ink.soft).padding(4).borderRadius(5)
          }
        }
        Text(relative(person.time) + (this.blacklist ? ' 拉黑' : ' 关注')).fontSize(13).fontColor(Ink.muted)
      }.alignItems(HorizontalAlign.Start).layoutWeight(1)
      if (this.blacklist) {
        Text('解除拉黑').fontSize(14).fontColor(Ink.brand).height(44)
          .enabled(!this.app.pendingFollows.has(person.userId))
          .onClick(() => changeBlock(this.getUIContext(), this.app, person.userId, person.name, false))
      } else if (person.userId !== this.app.userId) {
        Button('私信').fontSize(14).height(36).fontColor(Ink.text)
          .backgroundColor(Ink.paper).border({ color: Ink.line, width: 0.8, radius: 18 })
          .onClick(() => this.app.signedIn(() => this.app.open(Page.Conversation, { id: person.userId, text: person.name })))
      }
    }.padding({ top: 15, bottom: 15, left: 17, right: 17 }).width('100%')
      .onClick(() => this.app.open(Page.Profile, { id: person.userId }))
  }

  build() {
    Column() {
      Header({ app: this.app, title: this.blacklist ? '黑名单' : this.route.text || '关注与粉丝' })
      if (!this.blacklist) {
        Sections({ labels: ['关注', '粉丝'], selected: this.followers ? 1 : 0, change: (i: number) => {
          this.followers = i === 1
          this.load(true)
        } })
        Divider().color(Ink.line)
      }
      if (this.rows.items.length === 0) {
        Notice({ busy: this.rows.busy, title: this.rows.error || (this.blacklist ? '黑名单为空' :
          this.followers ? '还没有粉丝' : '还没有关注任何人'), icon: $r('sys.symbol.person_2'),
          label: this.rows.error ? '重试' : '刷新', action: () => this.load(true) }).layoutWeight(1)
      } else {
        Refresh({ refreshing: $$this.rows.refreshing }) {
          List() {
            ForEach(this.rows.items, (person: Person) => {
              ListItem() { this.row(person) }
            }, (person: Person) => this.rows.revision + ':' + person.userId)
            ListItem() {
              Tail({ busy: this.rows.busy, error: this.rows.error, more: this.rows.items.length < this.rows.total,
                next: () => this.load(false) })
            }
          }.width('100%').height('100%').onReachEnd(() => this.load(false))
            .divider({ color: Ink.line, strokeWidth: 0.6, startMargin: 17, endMargin: 17 })
        }.layoutWeight(1).onRefreshing(() => this.refresh())
      }
    }.width('100%').height('100%')
  }
}
