import type { AxiosError, AxiosInstance, InternalAxiosRequestConfig } from '@ohos/axios'
import { AuthApi, ProfileApi, TasksApi, type TokenLoginView } from './api'
import type { MultipartFactory } from './multipart'

export interface RefreshStore {
  read(): Promise<string | undefined>
  save(token: string): Promise<void>
  clear(): Promise<void>
}

export class ServiceError extends Error {
  constructor(readonly status: number, readonly code: string, message: string) {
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

  constructor(private auth: AuthApi, private store: RefreshStore) {}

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
    if (!refreshToken) throw unauthorized()
    try {
      const response = await this.auth.tokenRefresh({ refreshToken })
      return await this.accept(response.data.data, session)
    } catch (error) {
      if (error instanceof ServiceError && error.status === 401) {
        this.current = { token: '', session: session + 1 }
        await this.store.clear()
      }
      throw error
    }
  }

  private async accept(tokens: TokenLoginView | undefined, session: number): Promise<Credential> {
    if (!tokens?.accessToken || !tokens.refreshToken) throw unauthorized()
    try {
      await this.store.save(tokens.refreshToken)
    } catch (error) {
      // 旧令牌已被服务端消费，不能在下次启动时重放。
      this.current = { token: '', session: session + 1 }
      await this.store.clear()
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
  readonly profile: ProfileApi
  readonly tasks: TasksApi

  constructor(private http: AxiosInstance, store: RefreshStore, forms: MultipartFactory, trace: () => string) {
    this.tokens = new TokenSession(new AuthApi(http, forms), store)
    this.profile = new ProfileApi(http, forms)
    this.tasks = new TasksApi(http, forms)
    http.interceptors.request.use(async (request: Request) => {
      request.headers.set('X-Trace-Id', trace())
      if (!request.url?.startsWith('/api/v1/auth/token/')) {
        const credential = await this.tokens.access()
        if (request.credential && request.credential.session !== credential.session) throw unauthorized()
        request.credential = credential
        request.headers.set('Authorization', 'Bearer ' + credential.token)
      }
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
      throw new ServiceError(status, detail?.code ?? 'NETWORK_ERROR', detail?.message ?? '请求失败')
    })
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
