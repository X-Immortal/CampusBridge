import { Query } from '../discovery/query'
import { UserProfileView } from './api'
import { apiOrigin, services } from './Platform'
import { ServiceError, Services } from './session'

export enum Page {
  Auth = 'auth',
  Search = 'search',
  Verification = 'verification',
  Conversation = 'conversation',
  Report = 'report',
  TaskEdit = 'taskEdit',
  PostEdit = 'postEdit',
  Drafts = 'drafts',
  Task = 'task',
  Post = 'post',
  Profile = 'profile',
  Images = 'images',
  Sample = 'sample'
}

export interface Route {
  id?: number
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
  readonly leaveChecks: Map<Route, () => boolean> = new Map()
  readonly paths: NavPathStack = new NavPathStack()
  readonly api: Services = services()
  @Trace ready: boolean = false
  @Trace tab: number = 0
  @Trace feedVersion: number = 0
  @Trace taskVersion: number = 0
  @Trace userId: number = 0
  @Trace profile?: UserProfileView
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
      this.profile = profile
      this.userId = user.id
      this.notice = ''
      this.refreshCounts()
    } catch (error) {
      await this.api.tokens.logout().catch(() => {})
      throw error as Error
    }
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
    this.epoch++
    this.userId = 0
    this.profile = undefined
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

  open(page: Page, route: Route = {}): void {
    this.paths.pushPath({ name: page, param: route })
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
