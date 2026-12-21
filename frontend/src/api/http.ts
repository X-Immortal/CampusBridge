import axios from 'axios'
import type { AxiosRequestConfig } from 'axios'
import type { Result, Schema } from './types'

declare module 'axios' {
  interface AxiosRequestConfig {
    session?: boolean
    csrf?: boolean
    retried?: boolean
    sessionVersion?: string
  }
}

export const apiPrefix = '/api/v1'
export const http = axios.create({
  baseURL: apiPrefix,
  withCredentials: true,
  paramsSerializer: { indexes: null },
  timeout: 20_000
})

type Session = {
  token: () => string | null
  version: () => string
  isCurrent: (version: string) => boolean
  renewSession: (version: string, token: string) => Promise<string>
  expire: () => void
}

let session: Session | undefined

export function configureSession(value: Session) {
  session = value
}

type ErrorResponse = Schema<'ErrorResponse'>

export class ApiError extends Error {
  constructor(
    message: string,
    readonly status?: number,
    readonly code?: ErrorResponse['code'],
    readonly fields: NonNullable<ErrorResponse['errors']> = [],
    readonly retryAfter?: number,
    readonly requestId?: string
  ) {
    super(message)
    this.name = 'ApiError'
  }
}

async function apiError(error: unknown) {
  if (!axios.isAxiosError<ErrorResponse | Blob>(error)) return error
  let data = error.response?.data
  if (data instanceof Blob) {
    data = data.type.includes('json') ? await data.text().then(
      text => JSON.parse(text) as ErrorResponse, () => undefined
    ).catch(() => undefined) : undefined
  }
  const response = data instanceof Blob ? undefined : data
  const retryAfter = Number(error.response?.headers['retry-after']) || undefined
  const fields = response?.errors ?? []
  const details = fields.map(field => field.message).filter(Boolean).join('；')
  const fallback = error.response ? '请求失败，请稍后再试' : '无法连接服务器，请检查网络后重试'
  const message = details || response?.message || fallback
  return new ApiError(
    retryAfter ? `${message.replace(/，请稍后重试$/, '')}，请在 ${retryAfter} 秒后重试` : message,
    error.response?.status, response?.code, fields, retryAfter, response?.meta?.requestId
  )
}

async function csrfToken() {
  return request<Result<'csrf'>>({ method: 'GET', url: '/auth/csrf', session: false })
}

http.interceptors.request.use(async (config) => {
  if (config.session !== false && session) {
    config.sessionVersion ??= session.version()
    if (!session.isCurrent(config.sessionVersion)) throw new axios.CanceledError('登录会话已变化')
    const token = session.token()
    if (token) config.headers.set('Authorization', `Bearer ${token}`)
    else config.headers.delete('Authorization')
  }
  if (config.csrf) config.headers.set('X-XSRF-TOKEN', await csrfToken())
  return config
})

http.interceptors.response.use((response) => {
  const version = response.config.sessionVersion
  if (version !== undefined && session && !session.isCurrent(version)) {
    throw new axios.CanceledError('登录会话已变化')
  }
  return response
}, async (error: unknown) => {
  if (axios.isCancel(error)) throw error
  if (axios.isAxiosError(error) && error.config) {
    const config = error.config
    const active = session
    const version = config.sessionVersion
    const sent = config.headers.get('Authorization')
    if (version !== undefined && active && !active.isCurrent(version)) {
      throw new axios.CanceledError('登录会话已变化')
    }
    if (error.response?.status === 401 && active && version !== undefined && typeof sent === 'string') {
      if (config.retried) active.expire()
      else if (!config.signal?.aborted) {
        config.retried = true
        try {
          await active.renewSession(version, sent.replace(/^Bearer /, ''))
        } catch (cause) {
          if (!axios.isCancel(cause) && active.isCurrent(version)) active.expire()
          throw cause
        }
        return http.request(config)
      }
    }
  }
  throw await apiError(error)
})

type ApiResponse<T> = Pick<Schema<'ApiResponseVoid'>, 'code' | 'message' | 'meta'> & { data: T }

export async function request<T>(config: AxiosRequestConfig): Promise<T> {
  const response = await http.request<ApiResponse<T>>(config)
  if (response.status === 204) return undefined as T
  if (response.data?.code !== 'SUCCESS') {
    throw new ApiError(response.data?.message || '服务器响应格式错误', response.status)
  }
  return response.data.data
}

export function jsonPart(data: object) {
  return new Blob([JSON.stringify(data)], { type: 'application/json' })
}

export function multipart(parts: Record<string, string | Blob | readonly File[] | undefined>) {
  const data = new FormData()
  for (const [name, part] of Object.entries(parts)) {
    if (typeof part === 'string' || part instanceof Blob) data.append(name, part)
    else part?.forEach(file => data.append(name, file))
  }
  return data
}

export async function getBusinessImage(path: string, signal?: AbortSignal) {
  const url = new URL(path, window.location.origin)
  if (url.origin !== window.location.origin || !url.pathname.startsWith(`${apiPrefix}/`)) {
    throw new ApiError('图片地址无效')
  }
  const response = await http.get<Blob>(url.pathname.slice(apiPrefix.length) + url.search, {
    responseType: 'blob',
    signal
  })
  return response.data
}
