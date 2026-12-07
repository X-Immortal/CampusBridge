import axios from 'axios'
import type { AxiosRequestConfig } from 'axios'
import type { Schema } from './types'

declare module 'axios' {
  interface AxiosRequestConfig {
    session?: boolean
    csrf?: boolean
    retried?: boolean
    sessionId?: string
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
  sessionId: () => string | undefined
  refresh: () => Promise<string>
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
  return new ApiError(
    [details || response?.message || fallback, retryAfter && `请在 ${retryAfter} 秒后重试`].filter(Boolean).join('。'),
    error.response?.status, response?.code, fields, retryAfter, response?.meta?.requestId
  )
}

async function csrfToken() {
  return request<string>({ method: 'GET', url: '/auth/csrf', session: false })
}

http.interceptors.request.use(async (config) => {
  if (config.session !== false) {
    const token = session?.token()
    if (token) {
      config.headers.set('Authorization', `Bearer ${token}`)
      config.sessionId = session?.sessionId()
    }
  }
  if (config.csrf) config.headers.set('X-XSRF-TOKEN', await csrfToken())
  return config
})

http.interceptors.response.use(undefined, async (error: unknown) => {
  if (axios.isAxiosError(error) && error.response?.status === 401 && error.config) {
    const config = error.config
    const active = session
    const sent = config.headers.get('Authorization')
    if (active && sent && active.token() && active.sessionId() === config.sessionId
      && config.session !== false && !config.retried && !config.signal?.aborted) {
      config.retried = true
      try {
        if (sent === `Bearer ${active.token()}`) await active.refresh()
      } catch (cause) {
        if (sent === `Bearer ${active.token()}`) active.expire()
        throw cause
      }
      if (active.token() && config.sessionId === active.sessionId()) return http.request(config)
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
