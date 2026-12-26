import { KeyboardAvoidMode } from '@kit.ArkUI'
import { common } from '@kit.AbilityKit'
import { Assistant, TaskAssistant } from '../agent/Assistant'
import { AssistantSpace } from '../agent/AssistantSpace'
import { Campus, Page, Route } from '../business/Campus'
import { apiOrigin } from '../business/Platform'
import { AppBrand, Header, Ink, Notice } from '../ui/Common'
import { Inbox } from '../messages/Inbox'
import { Personal } from '../account/Personal'
import { Auth } from '../account/Auth'
import { Discovery } from '../discovery/Discovery'
import { ImagePreview } from '../ui/ImagePreview'
import { TaskEdit } from '../tasks/TaskEdit'
import { TaskBoard } from '../tasks/TaskBoard'
import { TaskDetail } from '../tasks/TaskDetail'
import { Verification } from '../account/Verification'
import { Points } from '../account/Points'
import { ProfileEdit } from '../account/ProfileEdit'
import { Security } from '../account/Security'
import { Report } from '../moderation/Report'
import { Decision, Reports } from '../moderation/Reports'
import { Relations } from '../account/Relations'
import { Profile } from '../account/Profile'
import { PostEditor } from '../community/PostEditor'
import { PostDetail } from '../community/PostDetail'
import { Conversation } from '../messages/Conversation'
import { PreferencesPage } from '../agent/PreferencesPage'
import { Sample } from './Sample'

const labels: string[] = ['发现', '任务', '助手', '消息', '我的']
const icons: Resource[] = [$r('sys.symbol.compass_circle'), $r('sys.symbol.checkmark_clipboard'), $r('sys.symbol.wand_and_stars'),
  $r('sys.symbol.message'), $r('sys.symbol.person')]
const selectedIcons: Resource[] = [$r('sys.symbol.compass_circle_fill'), $r('sys.symbol.checkmark_clipboard_fill'),
  $r('sys.symbol.wand_and_stars_fill'), $r('sys.symbol.message_fill'), $r('sys.symbol.person_fill')]

@Entry
@ComponentV2
struct Index {
  @Local app: Campus = new Campus()
  @Local space: AssistantSpace = new AssistantSpace()
  @Local feedScrolled: boolean = false
  private feed: Scroller = new Scroller()
  private timer: number = -1
  private keyboardHeight = (height: number): void => {
    this.space.keyboard = height > 0
  }

  @Monitor('app.userId')
  accountChanged(): void {
    if (!this.app.userId) this.space.clear()
  }

  aboutToAppear(): void {
    const context = this.getUIContext().getHostContext() as common.UIAbilityContext
    this.space.initialize(this.app, context)
    try {
      context.windowStage.getMainWindowSync().on('keyboardHeightChange', this.keyboardHeight)
    } catch (error) {
      this.space.keyboard = false
    }
    this.app.start()
    // 截止时间到达时不一定产生通知，前台按分钟核对待办。
    this.timer = setInterval(() => {
      if (!this.app.foreground || !this.app.ready) return
      this.app.minute = Date.now()
      this.app.refreshCounts()
    }, 60000)
  }

  aboutToDisappear(): void {
    clearInterval(this.timer)
    const context = this.getUIContext().getHostContext() as common.UIAbilityContext
    try {
      context.windowStage.getMainWindowSync().off('keyboardHeightChange', this.keyboardHeight)
    } catch (error) {
      this.space.keyboard = false
    }
    this.space.clear()
    this.app.live.stop()
    this.app.api.tokens.onExpired = undefined
  }

  onPageHide(): void {
    this.app.foreground = false
    this.app.live.stop()
  }

  onPageShow(): void {
    this.app.foreground = true
    if (this.app.userId) this.app.live.start()
    this.app.refreshCounts()
  }

  @Builder
  destination(name: string, param: object) {
    NavDestination() {
      if (name === Page.Auth) {
        Auth({ app: this.app, route: param as Route })
      } else if (name === Page.Search || name === Page.Browse) {
        Discovery({ app: this.app, search: name === Page.Search, route: param as Route })
      } else if (name === Page.Images) {
        ImagePreview({ app: this.app, route: param as Route })
      } else if (name === Page.TaskEdit) {
        TaskEdit({ app: this.app, route: param as Route })
      } else if (name === Page.Records) {
        TaskBoard({ app: this.app, initial: (param as Route).index })
      } else if (name === Page.Drafts) {
        TaskBoard({ app: this.app, drafts: true })
      } else if (name === Page.Task) {
        TaskDetail({ app: this.app, route: param as Route })
      } else if (name === Page.Verification) {
        Verification({ app: this.app, route: param as Route })
      } else if (name === Page.Points) {
        Points({ app: this.app, route: param as Route })
      } else if (name === Page.ProfileEdit) {
        ProfileEdit({ app: this.app, route: param as Route })
      } else if (name === Page.Security) {
        Security({ app: this.app, route: param as Route })
      } else if (name === Page.Report) {
        Report({ app: this.app, route: param as Route })
      } else if (name === Page.Reports) {
        Reports({ app: this.app })
      } else if (name === Page.Decision) {
        Decision({ app: this.app, route: param as Route })
      } else if (name === Page.Blocked) {
        Relations({ app: this.app, route: param as Route, blacklist: true })
      } else if (name === Page.Relations) {
        Relations({ app: this.app, route: param as Route })
      } else if (name === Page.Posts) {
        Profile({ app: this.app, route: param as Route, records: true })
      } else if (name === Page.Profile) {
        Profile({ app: this.app, route: param as Route })
      } else if (name === Page.PostEdit) {
        PostEditor({ app: this.app, route: param as Route })
      } else if (name === Page.Post) {
        PostDetail({ app: this.app, route: param as Route })
      } else if (name === Page.Conversation) {
        Conversation({ app: this.app, route: param as Route })
      } else if (name === Page.Assistant) {
        TaskAssistant({ app: this.app, space: this.space, route: param as Route })
      } else if (name === Page.Preferences) {
        PreferencesPage({ app: this.app, route: param as Route })
      } else if (name === Page.Sample) {
        Sample({ app: this.app })
      }
    }.hideTitleBar(true).backgroundColor(Ink.paper)
      .onShown(() => {
        this.app.destination = param as Route
        const docked = name === Page.Assistant || name === Page.Post || name === Page.PostEdit ||
          name === Page.Conversation || name === Page.TaskEdit
        this.getUIContext().setKeyboardAvoidMode(docked ? KeyboardAvoidMode.RESIZE : KeyboardAvoidMode.OFFSET)
      })
      .onDisAppear(() => {
        if (!this.app.paths.size()) this.rootVisible()
      })
      .onBackPressed(() => {
        if (this.app.leaveChecks.get(param as Route)?.()) return true
        if (!this.app.split || this.app.selection !== param) return false
        this.app.closeDetail()
        return true
      })
  }

  private rootVisible(): void {
    this.app.selection = undefined
    this.app.destination = undefined
    this.getUIContext().setKeyboardAvoidMode(this.app.tab === 2 ? KeyboardAvoidMode.RESIZE : KeyboardAvoidMode.OFFSET)
  }

  private badge(index: number): number {
    if (!this.app.userId) return 0
    return index === 1 ? this.app.tasks : index === 3 ? this.app.chats + this.app.alerts : 0
  }

  private backToTop(index: number): boolean {
    return index === 0 && this.app.tab === 0 && this.feedScrolled
  }

  @Builder
  nav(index: number) {
    Column({ space: 3 }) {
      Stack({ alignContent: Alignment.TopEnd }) {
        if (index === 2) {
          Image(this.app.tab === index ? $r('app.media.assistant') : $r('app.media.assistant_outline'))
            .height(25).width(25).objectFit(ImageFit.Contain)
        } else {
          SymbolGlyph(this.backToTop(index) ? $r('sys.symbol.arrow_up_circle_fill') :
            this.app.tab === index ? selectedIcons[index] : icons[index])
            .fontColor([this.app.tab === index ? Ink.brand : Ink.muted]).fontSize('23vp')
            .width(25).height(25)
        }
        if (index === 2 && this.app.userId && this.space.unread.size) {
          Circle().width(8).height(8).fill(Ink.red).translate({ x: 5, y: -2 })
        } else if (this.badge(index) > 0) {
          Text(this.badge(index) > 99 ? '99+' : String(this.badge(index))).fontSize(10).maxFontScale(1.15).fontWeight(FontWeight.Medium).fontColor(Ink.paper)
            .backgroundColor(Ink.red).padding({ left: 4, right: 4 }).height(18).constraintSize({ minWidth: 18 })
            .textAlign(TextAlign.Center).border({ width: 1.3, color: Ink.paper, radius: 10 })
            .translate({ x: 12, y: -5 })
        }
      }
      Text(this.backToTop(index) ? '回顶部' : labels[index]).fontSize(11)
        .fontColor(this.app.tab === index ? Ink.brand : Ink.muted)
        .fontWeight(this.app.tab === index ? FontWeight.Bold : FontWeight.Regular)
    }.width('100%').height(56).justifyContent(FlexAlign.Center)
  }

  @Builder
  signInPrompt(tasks: boolean) {
    Column() {
      Header({ title: tasks ? '任务' : '消息' })
      Scroll() {
        Column() {
          Notice({ illustration: tasks ? $r('app.media.paper_boat') : $r('app.media.letter'),
            title: tasks ? '我的任务' : '私信与通知',
            body: tasks ? '查看待办、发过的任务和接单记录。' : '和同学私聊，接收任务和互动通知。',
            label: tasks ? '登录查看我的任务' : '登录查看消息', action: () => this.app.open(Page.Auth) })
          if (tasks) {
            Text('先去找任务').height(42).fontColor(Ink.brand).fontSize(15).onClick(() => {
              this.app.findTasks++
              this.app.tab = 0
            })
          }
        }.width('100%').constraintSize({ maxWidth: 420 }).padding({ bottom: 75 })
      }.layoutWeight(1).width('100%')
    }.height('100%').width('100%')
  }

  build() {
    Navigation(this.app.paths) {
      if (!apiOrigin) {
        Notice({ title: '未配置校园服务地址', body: '请使用配置了服务地址的安装包' })
      } else if (!this.app.ready) {
        Column({ space: 35 }) {
          AppBrand()
          LoadingProgress().width(24).height(24).color(Ink.brand).accessibilityText('正在恢复登录状态')
        }.width('100%').height('100%').padding({ bottom: '10%' }).justifyContent(FlexAlign.Center)
      } else {
        Column() {
          if (this.app.notice) {
            Text(this.app.notice + '   ×').width('100%').fontSize(14).backgroundColor(Ink.soft)
              .fontColor(Ink.brand).padding(12).onClick(() => { this.app.notice = '' })
          }
          Tabs({ index: this.app.tab, barPosition: BarPosition.End }) {
            TabContent() {
              Discovery({ app: this.app, scroller: this.feed, showTop: (visible: boolean) => { this.feedScrolled = visible } })
            }.tabBar(this.nav(0))
            TabContent() {
              if (this.app.userId) {
                TaskBoard({ app: this.app })
              } else {
                this.signInPrompt(true)
              }
            }.tabBar(this.nav(1))
            TabContent() {
              Assistant({ app: this.app, space: this.space })
            }.tabBar(this.nav(2))
            TabContent() {
              if (this.app.userId) {
                Inbox({ app: this.app })
              } else {
                this.signInPrompt(false)
              }
            }.tabBar(this.nav(3))
            TabContent() {
              Personal({ app: this.app })
            }.tabBar(this.nav(4))
          }.layoutWeight(1).barHeight(this.app.tab === 2 && !this.app.destination && this.space.keyboard ? 0 : 58).scrollable(false).animationDuration(0)
            .divider({ strokeWidth: 0.5, color: Ink.line })
            .onTabBarClick((i: number) => {
              if (this.backToTop(i)) this.feed.scrollToIndex(0, true, ScrollAlign.START)
            })
            .onContentWillChange((current: number, next: number) => {
              if (current === next || !this.app.split || !this.app.selection) return true
              return !this.app.leaveChecks.get(this.app.selection)?.(() => {
                this.app.closeDetail()
                this.app.tab = next
              })
            })
            .onChange((i: number) => {
              this.app.closeDetail()
              this.app.tab = i
              this.getUIContext().setKeyboardAvoidMode(i === 2 ? KeyboardAvoidMode.RESIZE : KeyboardAvoidMode.OFFSET)
              if (i !== 3) this.app.refreshCounts()
            })
        }.height('100%').width('100%')
      }
    }.mode(this.app.split ? NavigationMode.Split : NavigationMode.Stack)
      .navBarWidth('46%').navBarWidthRange([340, 460]).minContentWidth(350).enableModeChangeAnimation(false)
      .hideTitleBar(true).navDestination(this.destination).backgroundColor(Ink.paper)
      .onSizeChange((_old, size) => { this.app.wide = Number(size.width) >= 700 })
      .onNavBarStateChange((visible: boolean) => {
        if (visible && !this.app.paths.size()) this.rootVisible()
      })
  }
}
