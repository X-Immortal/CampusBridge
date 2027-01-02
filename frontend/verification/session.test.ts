import { uuid } from './uuid'
import assert from 'node:assert/strict'
import { afterEach, beforeEach, describe, it } from 'node:test'
import { AxiosError } from 'axios'
import type { AxiosResponse, InternalAxiosRequestConfig } from 'axios'
import { createPinia, setActivePinia } from 'pinia'
import { ApiError, configureSession, http, jsonPart, multipart, request } from '@/api/http'
import { cancelCurrentVerification } from '@/api/account'
import { useSessionStore } from '@/stores/session'

const token = (nonce: string) => `header.${btoa(JSON.stringify({
  sub: uuid(2), sid: 'session-2', role: 'USER', verified: true
}))}.${nonce}`
const initialToken = token('initial')
const refreshedToken = token('refreshed')
const originalAdapter = http.defaults.adapter
const originalStorage = Object.getOwnPropertyDescriptor(globalThis, 'localStorage')

function response(config: InternalAxiosRequestConfig, data: unknown, status = 200): AxiosResponse {
  return { config, data, status, statusText: String(status), headers: {} }
}

function success(config: InternalAxiosRequestConfig, data: unknown) {
  return response(config, { code: 'SUCCESS', data })
}

function unauthorized(config: InternalAxiosRequestConfig, code = 'AUTHENTICATION_REQUIRED'): never {
  throw new AxiosError(
    'Request failed with status code 401', 'ERR_BAD_REQUEST', config, undefined,
    response(config, { code, message: '登录已失效', errors: [] }, 401)
  )
}

function configureStore() {
  const session = useSessionStore()
  session.accessToken = initialToken
  configureSession({
    token: () => session.accessToken,
    version: () => session.sessionVersion,
    isCurrent: session.isCurrent,
    renewSession: session.renewSession,
    expire: session.expire
  })
  return session
}

beforeEach(() => {
  const storage = new Map<string, string>()
  Object.defineProperty(globalThis, 'localStorage', {
    configurable: true,
    value: {
      getItem: (key: string) => storage.get(key) ?? null,
      setItem: (key: string, value: string) => storage.set(key, value)
    }
  })
  setActivePinia(createPinia())
})

afterEach(() => {
  http.defaults.adapter = originalAdapter
  if (originalStorage) Object.defineProperty(globalThis, 'localStorage', originalStorage)
  else Reflect.deleteProperty(globalThis, 'localStorage')
})

describe('HTTP 会话续期', () => {
  it('多个 401 共用一次刷新并用新令牌重放，认证写入带 CSRF', async () => {
    const session = configureStore()
    const protectedRequests: string[] = []
    let refreshes = 0
    http.defaults.adapter = async (config) => {
      assert.equal(config.withCredentials, true)
      if (config.url === '/auth/csrf') return success(config, 'csrf-cookie-value')
      if (config.url === '/auth/refresh') {
        assert.equal(config.headers.get('X-XSRF-TOKEN'), 'csrf-cookie-value')
        assert.equal(config.headers.get('Authorization'), undefined)
        refreshes++
        return success(config, { accessToken: refreshedToken, expiresIn: 900 })
      }
      const bearer = String(config.headers.get('Authorization'))
      protectedRequests.push(bearer)
      if (bearer === `Bearer ${initialToken}`) return unauthorized(config)
      return success(config, config.url)
    }

    const urls = ['/points', '/notifications', '/users/me']
    assert.deepEqual(await Promise.all(urls.map(url => request({ url }))), urls)
    assert.equal(refreshes, 1)
    assert.deepEqual(protectedRequests, [
      ...Array(3).fill(`Bearer ${initialToken}`), ...Array(3).fill(`Bearer ${refreshedToken}`)
    ])
    assert.equal(session.accessToken, refreshedToken)
    assert.equal(localStorage.getItem('campusbridge.session'), null)
  })

  it('刷新被拒绝时清除会话，原请求不重放', async () => {
    const session = configureStore()
    let refreshes = 0
    let reads = 0
    http.defaults.adapter = async (config) => {
      if (config.url === '/auth/csrf') return success(config, 'csrf-cookie-value')
      if (config.url === '/auth/refresh') refreshes++
      else reads++
      return unauthorized(config)
    }

    await assert.rejects(request({ url: '/points' }), { name: 'ApiError', status: 401, code: 'AUTHENTICATION_REQUIRED' })
    assert.equal(refreshes, 1)
    assert.equal(reads, 1)
    assert.equal(session.accessToken, null)
    assert.match(session.sessionVersion, /^expired:/)
  })

  it('登录失败直接返回凭据错误', async () => {
    const session = configureStore()
    const requests: (string | undefined)[] = []
    http.defaults.adapter = async (config) => {
      requests.push(config.url)
      if (config.url === '/auth/csrf') return success(config, 'csrf-cookie-value')
      assert.equal(config.headers.get('X-XSRF-TOKEN'), 'csrf-cookie-value')
      return unauthorized(config, 'INVALID_CREDENTIALS')
    }

    await assert.rejects(session.login({ email: 'demo@example.test', password: 'example123' }), { code: 'INVALID_CREDENTIALS' })
    assert.deepEqual(requests, ['/auth/csrf', '/auth/login'])
    assert.equal(session.accessToken, initialToken)
  })

  it('会话版本变化时丢弃已在途的响应', async () => {
    const session = configureStore()
    let deliver!: () => void
    const ready = new Promise<void>(resolve => {
      http.defaults.adapter = config => new Promise(done => {
        deliver = () => done(success(config, { balance: 100 }))
        resolve()
      })
    })
    const pending = request({ url: '/points' })
    await ready
    const previous = session.sessionVersion
    session.clear()
    assert.equal(session.isCurrent(previous), false)
    deliver()
    await assert.rejects(pending, { code: 'ERR_CANCELED' })
  })
})

describe('请求边界', () => {
  it('撤回实名申请时携带页面所示申请的编号', async () => {
    configureStore()
    http.defaults.adapter = async config => {
      assert.equal(config.method, 'delete')
      assert.equal(http.getUri(config), `/api/v1/verifications/current?verificationId=${uuid(47)}`)
      return success(config, {})
    }
    await cancelCurrentVerification(uuid(47))
  })

  it('multipart JSON 带有媒体类型，图片使用重复的 files 键', async () => {
    const data = { title: '校园求助' }
    const files = [new File(['x'], 'one.png'), new File(['y'], 'two.png')]
    const form = multipart({ data: jsonPart(data), files, note: undefined })
    const json = form.get('data')
    assert.ok(json instanceof Blob)
    assert.equal(json.type, 'application/json')
    assert.deepEqual(JSON.parse(await json.text()), data)
    assert.deepEqual(form.getAll('files'), files)
    assert.equal(form.has('note'), false)
  })

  it('二进制错误体仍解码业务错误', async () => {
    configureStore()
    http.defaults.adapter = async config => {
      const body = new Blob([JSON.stringify({ code: 'FILE_NOT_FOUND', message: '图片不存在' })], { type: 'application/json' })
      throw new AxiosError('Not Found', 'ERR_BAD_REQUEST', config, undefined, response(config, body, 404))
    }
    await assert.rejects(http.get('/test/image', { responseType: 'blob' }), error => {
      return error instanceof ApiError && error.code === 'FILE_NOT_FOUND'
    })
  })
})

it('续期返回另一会话的令牌时取消请求并清除原身份', async () => {
  const session = configureStore()
  const other = 'test.' + btoa(JSON.stringify({ sub: uuid(3), sid: 'other', role: 'USER' })) + '.test'
  http.defaults.adapter = async config => config.url === '/auth/csrf'
    ? success(config, 'test-csrf')
    : success(config, { accessToken: other })
  await assert.rejects(session.renewSession(), { code: 'ERR_CANCELED' })
  assert.equal(session.identity, null)
  assert.match(session.sessionVersion, /^expired:/)
})

it('使用新令牌重放后仍被拒绝时结束会话，不再续期', async () => {
  const session = configureStore()
  const requests: unknown[] = []
  http.defaults.adapter = async config => {
    if (config.url === '/auth/csrf') return success(config, 'test-csrf')
    requests.push(config.url)
    if (config.url === '/auth/refresh') return success(config, { accessToken: refreshedToken })
    return unauthorized(config)
  }
  await assert.rejects(request({ url: '/points' }), { status: 401 })
  assert.deepEqual(requests, ['/points', '/auth/refresh', '/points'])
  assert.equal(session.identity, null)
})
