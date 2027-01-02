import { uuid } from './uuid'
import test from 'node:test'
import assert from 'node:assert/strict'
import type { AxiosInstance, FormData, InternalAxiosRequestConfig } from '@ohos/axios'
import { Services } from '../../entry/src/main/ets/business/session'
import { stream } from '../../entry/src/main/ets/agent/stream'
import { firstValueFrom } from 'rxjs'
import { decoder } from './wire'

function fixture(refreshFails = false) {
  type Request = InternalAxiosRequestConfig
  let before: (request: Request) => Promise<Request>
  let rejected: (error: unknown) => Promise<unknown>
  const requests: Request[] = []
  let refreshToken: string | undefined
  const parts: unknown[][] = []
  const http = {
    interceptors: {
      request: { use(fn: typeof before) { before = fn } },
      response: { use(_: unknown, fn: typeof rejected) { rejected = fn } }
    },
    async request(config: Request) {
      const headers = new Map()
      const request = await before({ ...config, headers } as unknown as Request)
      requests.push(request)
      const path = request.url!
      const fail = () => rejected({ config: request, response: { status: 401,
        data: { code: 'AUTHENTICATION_REQUIRED' } } })
      if (path.endsWith('/login')) return { data: { data: { accessToken: 'old', refreshToken: 'one' } } }
      if (path.endsWith('/refresh')) {
        assert.deepEqual(request.data, { refreshToken: 'one' })
        assert.equal(headers.has('Authorization'), false)
        await new Promise(resolve => setTimeout(resolve, 10))
        if (refreshFails) return fail()
        return { data: { data: { accessToken: 'fresh', refreshToken: 'two' } } }
      }
      if (path.endsWith('/logout')) return { data: {} }
      if (path.startsWith('/api/v1/auth/') || (!headers.has('Authorization') && request.method === 'GET')) {
        return { data: { data: {} } }
      }
      if (headers.get('Authorization') === 'Bearer old') return fail()
      assert.equal(headers.get('Authorization'), 'Bearer fresh')
      return { data: { data: { id: uuid(7) } } }
    }
  }
  const services = new Services(http as unknown as AxiosInstance, {
    async read() { return refreshToken },
    async save(value) { refreshToken = value },
    async clear() { refreshToken = undefined }
  }, {
    create: () => ({ append: (...values: unknown[]) => parts.push(values) } as unknown as FormData),
    encode: text => new TextEncoder().encode(text).buffer
  }, () => 'trace')
  return { services, requests, parts, stored: () => refreshToken }
}

test('游客可读发现与详情，邮件验证无需令牌，登录后的公开请求附带身份', async () => {
  const { services, requests } = fixture()
  await services.discovery.listContent()
  await services.tasks.getTaskDetail(uuid(10))
  await services.posts.getPostDetail(uuid(8))
  await services.auth.registrationCode({ email: 'sample@example.invalid' })
  await services.auth.resetCode({ email: 'sample@example.invalid' })
  assert.equal(requests.length, 5)
  assert.ok(requests.every(request => !request.headers.has('Authorization')))
  await services.tokens.login('sample@example.invalid', 'mock')
  await services.discovery.listContent()
  assert.equal(requests.at(-1)?.headers.get('Authorization'), 'Bearer fresh')
  await services.auth.resetCode({ email: 'sample@example.invalid' })
  assert.equal(requests.at(-1)?.headers.has('Authorization'), false)
})

test('业务 GET 和流式 401 共享一次轮换，迟到的 401 复用新凭据', async () => {
  const { services, requests, stored } = fixture()
  await services.tokens.login('sample@example.invalid', 'mock')
  const old = await services.tokens.access()
  const tokens: string[] = []
  const sse = stream({ threadId: 't', runId: 'r', messages: [], tools: [], context: [] }, {
    id: () => 'trace', decoder,
    post(path, body, token, trace, sink) {
      tokens.push(token)
      if (token === 'old') {
        sink.data(new TextEncoder().encode('{"code":"AUTHENTICATION_REQUIRED"}').buffer)
        sink.end(401)
      } else {
        sink.data(new TextEncoder().encode('data: {"type":"RUN_FINISHED"}\n\n').buffer)
        sink.end(200)
      }
      return () => {}
    }
  }, services.tokens)
  await Promise.all([firstValueFrom(sse), ...Array.from({ length: 12 }, () => services.profile.getMyProfile())])
  assert.equal((await services.tokens.refresh(old)).token, 'fresh')
  assert.deepEqual(tokens, ['old', 'fresh'])
  assert.equal(stored(), 'two')
  assert.equal(requests.filter(r => r.url === '/api/v1/auth/token/refresh').length, 1)
  assert.equal(requests.filter(r => r.url === '/api/v1/users/me/profile').length, 24)
  await services.tokens.logout()
  assert.equal(stored(), undefined)
  assert.equal(requests.at(-1)?.url, '/api/v1/auth/token/logout')
  assert.deepEqual(requests.at(-1)?.data, { refreshToken: 'two' })
  await assert.rejects(services.tokens.refresh(old))
})

test('刷新被拒绝时所有等待者失败，不重入认证端点', async () => {
  const { services, requests, stored } = fixture(true)
  let expired = 0
  services.tokens.onExpired = () => { expired++ }
  await services.tokens.login('sample@example.invalid', 'mock')
  const results = await Promise.allSettled([services.profile.getMyProfile(), services.profile.getMyProfile()])
  assert.ok(results.every(r => r.status === 'rejected'))
  assert.equal(requests.filter(r => r.url?.endsWith('/refresh')).length, 1)
  assert.equal(stored(), undefined)
  assert.equal(expired, 1)
  assert.equal(services.tokens.active, false)
  await services.discovery.listContent()
  assert.equal(requests.at(-1)?.headers.has('Authorization'), false)
})

test('生成的头像上传方法携带原始文件字节和媒体类型', async () => {
  const { services, requests, parts } = fixture()
  await services.tokens.login('sample@example.invalid', 'mock')
  await services.tokens.refresh(await services.tokens.access())
  const bytes = new Uint8Array([1, 2]).buffer
  await services.profile.uploadAvatar({ bytes, filename: 'sample.jpg', type: 'image/jpeg' })
  assert.equal(requests.at(-1)?.url, '/api/v1/users/me/avatar')
  assert.equal(requests.at(-1)?.method, 'POST')
  assert.deepEqual(parts, [['file', bytes, { filename: 'sample.jpg', type: 'image/jpeg' }]])
})

test('完成凭证上传保留 JSON 部件和同名文件数组', async () => {
  const { services, requests, parts } = fixture()
  await services.tokens.login('sample@example.invalid', 'mock')
  await services.tokens.refresh(await services.tokens.access())
  const file = { bytes: new ArrayBuffer(2), filename: 'book.jpg', type: 'image/jpeg' }
  const data = { description: '已归还' }
  await services.tasks.submitCompletionWithImages(uuid(7), data, [file, file])
  assert.equal(requests.at(-1)?.url, `/api/v1/tasks/${uuid(7)}/completion`)
  assert.deepEqual(parts.map(part => part[0]), ['data', 'files', 'files'])
  assert.deepEqual(parts[0][2], { filename: 'data.json', type: 'application/json' })
  assert.equal(new TextDecoder().decode(parts[0][1] as ArrayBuffer), JSON.stringify(data))
})
