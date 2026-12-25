import type { AxiosError, AxiosInstance, InternalAxiosRequestConfig } from '@ohos/axios'
import {
  AccountApi, ApplicationsApi, AuthApi, ChatApi, DisputesApi, DiscoveryApi, FollowsApi, ModerationApi, NotificationsApi, PointsApi, PostsApi, PublicReviewsApi,
  ProfileApi, ReportsApi, ReviewsApi, TasksApi, VerificationApi, type TokenLoginView
} from './api'
import type { MultipartFactory } from './multipart'

export interface RefreshStore {
  read(): Promise<string | undefined>
  save(token: string): Promise<void>
  clear(): Promise<void>
}

export class ServiceError extends Error {
  constructor(readonly status: number, readonly code: string, message: string, readonly retryAfter = 0) {
    super(message)
  }
}

export interface Credential {
  token: string
  session: number
}

export class TokenSession {
  private current: Credential = { token: '', session: 0 }
  private flight?: Promise<Credential>
  onExpired?: () => void

  constructor(private auth: AuthApi, private store: RefreshStore) {}

  get active(): boolean {
    return !!this.current.token
  }

  async login(email: string, password: string): Promise<void> {
    if (this.flight) await this.flight.catch(() => undefined)
    const refreshToken = await this.store.read()
    const response = await this.auth.tokenLogin({ email, password, refreshToken })
    await this.accept(response.data.data, this.current.session + 1)
  }

  async logout(): Promise<void> {
    if (this.flight) await this.flight.catch(() => undefined)
    this.current = { token: '', session: this.current.session + 1 }
    const refreshToken = await this.store.read()
    await this.store.clear()
    if (refreshToken) await this.auth.tokenLogout({ refreshToken })
  }

  access(): Promise<Credential> {
    return this.current.token ? Promise.resolve(this.current) : this.refresh(this.current)
  }

  refresh(failed: Credential): Promise<Credential> {
    if (failed.session !== this.current.session) return Promise.reject(unauthorized())
    // 较迟返回的 401 可能对应已完成的轮换。
    if (failed.token !== this.current.token) return Promise.resolve(this.current)
    this.flight ??= this.rotate(failed.session).finally(() => { this.flight = undefined })
    return this.flight
  }

  private async rotate(session: number): Promise<Credential> {
    const refreshToken = await this.store.read()
    try {
      if (!refreshToken) throw unauthorized()
      const response = await this.auth.tokenRefresh({ refreshToken })
      return await this.accept(response.data.data, session)
    } catch (error) {
      if (error instanceof ServiceError && error.status === 401) {
        await this.expire(session)
      }
      throw error
    }
  }

  private async expire(session: number): Promise<void> {
    if (session !== this.current.session) return
    const active = this.active
    this.current = { token: '', session: session + 1 }
    if (active) this.onExpired?.()
    await this.store.clear()
  }

  private async accept(tokens: TokenLoginView | undefined, session: number): Promise<Credential> {
    if (!tokens?.accessToken || !tokens.refreshToken) throw unauthorized()
    try {
      await this.store.save(tokens.refreshToken)
    } catch (error) {
      // 旧令牌已被服务端消费，不能在下次启动时重放。
      await this.expire(this.current.session)
      throw error
    }
    this.current = { token: tokens.accessToken, session }
    return this.current
  }
}

function unauthorized() {
  return new ServiceError(401, 'AUTHENTICATION_REQUIRED', '请重新登录')
}

interface Request extends InternalAxiosRequestConfig {
  credential?: Credential
  retried?: boolean
}

interface Envelope<T> {
  code: string
  message: string
  data: T
}

export class Services {
  readonly tokens: TokenSession
  readonly account: AccountApi
  readonly disputes: DisputesApi
  readonly moderation: ModerationApi
  readonly reports: ReportsApi
  readonly reviews: ReviewsApi
  readonly verification: VerificationApi
  readonly auth: AuthApi
  readonly discovery: DiscoveryApi
  readonly points: PointsApi
  readonly posts: PostsApi
  readonly follows: FollowsApi
  readonly publicReviews: PublicReviewsApi
  readonly profile: ProfileApi
  readonly tasks: TasksApi
  readonly applications: ApplicationsApi
  readonly chat: ChatApi
  readonly notifications: NotificationsApi

  constructor(private http: AxiosInstance, store: RefreshStore, forms: MultipartFactory, trace: () => string) {
    this.account = new AccountApi(http, forms)
    this.disputes = new DisputesApi(http, forms)
    this.moderation = new ModerationApi(http, forms)
    this.reports = new ReportsApi(http, forms)
    this.reviews = new ReviewsApi(http, forms)
    this.verification = new VerificationApi(http, forms)
    this.auth = new AuthApi(http, forms)
    this.tokens = new TokenSession(this.auth, store)
    this.discovery = new DiscoveryApi(http, forms)
    this.points = new PointsApi(http, forms)
    this.posts = new PostsApi(http, forms)
    this.follows = new FollowsApi(http, forms)
    this.publicReviews = new PublicReviewsApi(http, forms)
    this.profile = new ProfileApi(http, forms)
    this.tasks = new TasksApi(http, forms)
    this.applications = new ApplicationsApi(http, forms)
    this.chat = new ChatApi(http, forms)
    this.notifications = new NotificationsApi(http, forms)
    http.interceptors.request.use(async (request: Request) => {
      request.headers.set('X-Trace-Id', trace())
      if (request.url?.startsWith('/api/v1/auth/')) return request
      // 启动时统一恢复会话。游客读取公开内容时不触发续期，权限由业务服务校验。
      if (!request.credential && !this.tokens.active && request.method?.toUpperCase() === 'GET') return request
      const credential = await this.tokens.access()
      if (request.credential && request.credential.session !== credential.session) throw unauthorized()
      request.credential = credential
      request.headers.set('Authorization', 'Bearer ' + credential.token)
      return request
    })
    http.interceptors.response.use(undefined, async (error: AxiosError<Envelope<null>>) => {
      if (error instanceof ServiceError) throw error
      const request: Request | undefined = error.config
      const status = error.response?.status ?? 0
      const detail = error.response?.data
      if (status === 401 && detail?.code === 'AUTHENTICATION_REQUIRED' && request?.credential && !request.retried) {
        request.retried = true
        await this.tokens.refresh(request.credential)
        return http.request(request)
      }
      const retryAfter = Number(error.response?.headers?.['retry-after'] ?? error.response?.headers?.['Retry-After'])
      throw new ServiceError(status, detail?.code ?? 'NETWORK_ERROR',
        detail?.message ?? '暂时无法连接校园服务，请稍后重试', retryAfter > 0 ? retryAfter : 0)
    })
  }

  counts(): Promise<Array<number | undefined>> {
    return Promise.all([
      this.tasks.pendingTaskCount().then(r => r.data.data),
      this.chat.getUnreadSummary().then(r => r.data.data?.unreadCount),
      this.notifications.unreadCount().then(r => r.data.data?.unreadCount)
    ].map(request => request.catch(() => undefined)))
  }

  async thread<T>(id: string): Promise<T> {
    const response = await this.http.get<Envelope<T>>('/api/agent/v1/threads/' + encodeURIComponent(id))
    return response.data.data
  }

  async cancel(threadId: string, runId: string): Promise<void> {
    await this.http.post('/api/agent/v1/threads/' + encodeURIComponent(threadId) +
      '/runs/' + encodeURIComponent(runId) + '/cancel')
  }
}
