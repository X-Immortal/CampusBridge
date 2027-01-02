import { CodeResend } from '../account/codeResend'
import { ThreadSource } from '../agent/assistantApi'
import { LiveChannels } from '../messages/LiveChannels'
import { Reaction } from '../community/posts'
import { Query } from '../discovery/query'
import { CreateReportTargetTypeEnum, UserProfileView } from './api'
import { apiOrigin, services } from './Platform'
import { ServiceError, Services } from './session'

export enum Page {
  Auth = 'auth',
  Search = 'search',
  Browse = 'browse',
  ProfileEdit = 'profileEdit',
  Relations = 'relations',
  Security = 'security',
  Points = 'points',
  Posts = 'posts',
  Reports = 'reports',
  Decision = 'decision',
  Blocked = 'blocked',
  Verification = 'verification',
  Conversation = 'conversation',
  Report = 'report',
  TaskEdit = 'taskEdit',
  PostEdit = 'postEdit',
  Drafts = 'drafts',
  Records = 'records',
  Task = 'task',
  Post = 'post',
  Profile = 'profile',
  Images = 'images',
  Assistant = 'assistant',
  Preferences = 'preferences',
  Sample = 'sample'
}

export interface CommentChange {
  postId: string
  total: number
}

export interface Route {
  source?: ThreadSource
  id?: string
  target?: CreateReportTargetTypeEnum
  postId?: string
  compose?: boolean
  conversationId?: string
  taskId?: string
  applicationId?: string
  negotiationId?: string
  proofId?: string
  focus?: string
  replyId?: string
  text?: string
  index?: number
  images?: string[]
  read?: () => Promise<ArrayBuffer>
  query?: Query
  done?: () => void
}

export function issue(error: Error): string {
  return error instanceof ServiceError ? error.message : '操作未完成，请稍后重试'
}

@ObservedV2
export class Campus {
  readonly leaveChecks: Map<Route, (proceed?: () => void) => boolean> = new Map()
  readonly codeResend: CodeResend = new CodeResend()
  readonly paths: NavPathStack = new NavPathStack()
  readonly api: Services = services()
  @Trace drafts: Map<string, string> = new Map()
  @Trace live: LiveChannels = new LiveChannels(this.api, (chat: boolean): void => {
    if (!this.userId) return
    if (chat) this.chatVersion++
    else this.alertVersion++
    this.refreshCounts()
  })
  @Trace foreground: boolean = true
  @Trace minute: number = Date.now()
  @Trace destination?: Route
  @Trace selection?: Route
  @Trace ready: boolean = false
  @Trace wide: boolean = false
  @Trace tab: number = 0
  @Trace commentChange?: CommentChange
  @Trace reaction?: Reaction
  @Trace feedVersion: number = 0
  @Trace findTasks: number = 0
  @Trace pointsVersion: number = 0
  @Trace taskVersion: number = 0
  @Trace userId: string = ''
  @Trace profile?: UserProfileView
  @Trace email: string = ''
  @Trace reportVersion: number = 0
  @Trace chatVersion: number = 0
  @Trace alertVersion: number = 0
  @Trace relationsVersion: number = 0
  @Trace blocked: Map<string, boolean> = new Map()
  @Trace following: Map<string, boolean> = new Map()
  @Trace pendingFollows: Set<string> = new Set()
  @Trace recentSearches: string[] = []
  @Trace avatarVersion: number = 0
  @Trace tasks: number = 0
  @Trace chats: number = 0
  @Trace alerts: number = 0
  @Trace notice: string = ''
  private epoch: number = 0
  private countRequest: number = 0

  async start(): Promise<void> {
    if (!apiOrigin) return
    this.api.tokens.onExpired = () => {
      this.clear()
      this.notice = '登录已过期，请重新登录'
    }
    try {
      await this.api.tokens.access()
      await this.identify()
    } catch (error) {
      if (!(error instanceof ServiceError && error.status === 401)) this.notice = issue(error as Error)
    } finally {
      this.ready = true
    }
  }

  async login(email: string, password: string): Promise<void> {
    await this.api.tokens.login(email, password)
    await this.identify()
  }

  private async identify(): Promise<void> {
    try {
      const user = (await this.api.profile.getCurrentUser()).data.data
      if (user?.role === 'ADMIN') throw new ServiceError(403, 'ADMIN', '请使用 Web 管理端登录')
      if (!user?.id || user.role !== 'USER') throw new ServiceError(401, 'INVALID_USER', '请重新登录')
      const profile = (await this.api.profile.getMyProfile()).data.data
      this.epoch++
      this.email = user.email ?? ''
      this.profile = profile
      this.userId = user.id
      if (this.foreground) this.live.start()
      this.notice = ''
      this.refreshCounts()
    } catch (error) {
      await this.api.tokens.logout().catch(() => {})
      throw error as Error
    }
  }

  async refreshProfile(renew: boolean = false): Promise<void> {
    if (!this.userId) return
    const epoch = this.epoch
    if (renew) await this.api.tokens.refresh(await this.api.tokens.access())
    const profile = (await this.api.profile.getMyProfile()).data.data
    if (epoch === this.epoch) this.profile = profile
  }

  async logout(): Promise<void> {
    try {
      await this.api.tokens.logout()
    } catch (error) {
      this.notice = '已退出本机，请检查网络连接'
    } finally {
      this.clear()
    }
  }

  private clear(): void {
    this.live.stop()
    this.codeResend.clear()
    this.drafts.clear()
    this.destination = undefined
    this.selection = undefined
    this.epoch++
    this.userId = ''
    this.email = ''
    this.profile = undefined
    this.avatarVersion = 0
    this.commentChange = undefined
    this.reaction = undefined
    this.following.clear()
    this.blocked.clear()
    this.pendingFollows.clear()
    this.recentSearches = []
    this.tasks = 0
    this.chats = 0
    this.alerts = 0
    this.leaveChecks.clear()
    this.paths.clear()
  }

  async refreshCounts(): Promise<void> {
    if (!this.userId) return
    const key = ++this.countRequest
    const epoch = this.epoch
    const counts = await this.api.counts()
    if (key !== this.countRequest || epoch !== this.epoch) return
    this.tasks = counts[0] ?? this.tasks
    this.chats = counts[1] ?? this.chats
    this.alerts = counts[2] ?? this.alerts
  }

  get split(): boolean {
    return this.wide && !!this.selection && (!this.destination || this.destination === this.selection)
  }

  selectDetail(page: Page, route: Route): void {
    if (this.split && this.selection) {
      if (this.selection.id === route.id && this.selection.applicationId === route.applicationId) return
      const replace = (): void => {
        this.selection = route
        this.destination = route
        this.paths.replacePath({ name: page, param: route }, false)
      }
      if (!this.leaveChecks.get(this.selection)?.(replace)) replace()
    } else if (!this.paths.size()) {
      this.selection = route
      this.paths.pushPath({ name: page, param: route }, !this.wide)
    } else this.open(page, route)
  }

  closeDetail(): void {
    if (!this.split) return
    this.selection = undefined
    this.destination = undefined
    this.paths.pop(false)
  }

  open(page: Page, route: Route = {}): void {
    this.paths.pushPath({ name: page, param: route })
  }

  report(target: CreateReportTargetTypeEnum, id?: string | null, text?: string | null): void {
    if (id) this.signedIn(() => this.open(Page.Report, { id, text: text ?? '', target }))
  }

  back(): void {
    this.paths.pop()
  }

  verified(done: () => void): void {
    this.signedIn(() => {
      if (this.profile?.verified) done()
      else this.open(Page.Verification, { done })
    })
  }

  async follow(id: string, active: boolean): Promise<void> {
    if (!id || id === this.userId || this.pendingFollows.has(id)) return
    const owner = this.userId
    this.pendingFollows.add(id)
    try {
      if (active) await this.api.follows.follow(id)
      else await this.api.follows.unfollow(id)
      if (owner !== this.userId) return
      this.following.set(id, active)
      this.relationsVersion++
    } finally {
      this.pendingFollows.delete(id)
    }
  }

  taskChanged(): void {
    this.taskVersion++
    this.feedVersion++
    this.refreshCounts()
  }

  signedIn(done: () => void): void {
    if (this.userId) done()
    else this.open(Page.Auth, { done })
  }
}
