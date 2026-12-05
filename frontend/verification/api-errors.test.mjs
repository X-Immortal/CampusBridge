import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import test from 'node:test'

const source = (await readFile(new URL('../src/services/api.js', import.meta.url), 'utf8'))
  .replace('import.meta.env.VITE_API_BASE_URL', 'undefined')
  .replace("'./imageFiles'", JSON.stringify(new URL('../src/services/imageFiles.js', import.meta.url).href))
const { default: api, ApiError } = await import(
  'data:text/javascript;base64,' + Buffer.from(source).toString('base64')
)

for (const [status, code] of [
  [400, 'VALIDATION_FAILED'],
  [404, 'VERIFICATION_NOT_FOUND'],
  [409, 'VERIFICATION_SUBMISSION_NOT_ALLOWED'],
  [502, 'EMAIL_SEND_FAILED']
]) {
  test('verification error ' + status + ' preserves server code and message', async (context) => {
    context.mock.method(globalThis, 'fetch', async () => new Response(JSON.stringify({
      code, message: '认证请求失败', errors: [],
      meta: { requestId: 'test-request', timestamp: '2026-11-16T12:00:00' }
    }), { status, headers: { 'Content-Type': 'application/json' } }))
    const originalWindow = globalThis.window
    const originalStorage = globalThis.localStorage
    globalThis.window = { setTimeout, clearTimeout }
    globalThis.localStorage = { getItem: () => null }
    try {
      await assert.rejects(api.submitVerification({}), (error) => {
        assert.ok(error instanceof ApiError)
        assert.equal(error.status, status)
        assert.equal(error.code, code)
        assert.equal(error.message, '认证请求失败')
        return true
      })
    } finally {
      globalThis.window = originalWindow
      globalThis.localStorage = originalStorage
    }
  })
}


test('post update uses PUT and transmits the complete edit body', async (context) => {
  const body = { title: 'New title', content: 'New content', status: 'PUBLISHED' }
  context.mock.method(globalThis, 'fetch', async (url, options) => {
    assert.ok(url.endsWith('/posts/7'))
    assert.equal(options.method, 'PUT')
    assert.deepEqual(JSON.parse(options.body), body)
    return new Response(JSON.stringify({ code: 'SUCCESS', data: { id: 7, ...body } }), {
      status: 200, headers: { 'Content-Type': 'application/json' }
    })
  })
  const originalWindow = globalThis.window
  const originalStorage = globalThis.localStorage
  globalThis.window = { setTimeout, clearTimeout }
  globalThis.localStorage = { getItem: () => null }
  try {
    const result = await api.updatePost(7, body)
    assert.equal(result.title, body.title)
  } finally {
    globalThis.window = originalWindow
    globalThis.localStorage = originalStorage
  }
})

test('login and logout fetch fresh CSRF tokens and omit stale bearer authorization', async (context) => {
  const requests = []
  context.mock.method(globalThis, 'fetch', async (url, options) => {
    requests.push({ url, ...options })
    const data = url.endsWith('/auth/csrf') ? 'csrf-' + requests.length : {}
    return new Response(JSON.stringify({ code: 'SUCCESS', data }), {
      status: 200, headers: { 'Content-Type': 'application/json' }
    })
  })
  const originalWindow = globalThis.window
  const originalStorage = globalThis.localStorage
  globalThis.window = { setTimeout, clearTimeout }
  globalThis.localStorage = { getItem: () => JSON.stringify({ token: 'expired-token' }) }
  try {
    await api.login({ email: 'alice@example.test', password: 'pass123' })
    await api.logout()
    await api.getNotificationUnreadCount()
    assert.deepEqual(requests.slice(0, 4).map(({ url, method }) => [url.replace('/api/v1', ''), method]), [
      ['/auth/csrf', 'GET'], ['/auth/login', 'POST'], ['/auth/csrf', 'GET'], ['/auth/logout', 'POST']
    ])
    assert.equal(requests[1].headers['X-XSRF-TOKEN'], 'csrf-1')
    assert.equal(requests[3].headers['X-XSRF-TOKEN'], 'csrf-3')
    assert.ok(requests.slice(0, 4).every(({ headers }) => headers.Authorization === undefined))
    assert.equal(requests[4].headers.Authorization, 'Bearer expired-token')
  } finally {
    globalThis.window = originalWindow
    globalThis.localStorage = originalStorage
  }
})

test('image business calls send one multipart request with bearer token and browser boundary', async context => {
  const requests = []
  const file = new File(['image'], 'test.png', { type: 'image/png' })
  const originalWindow = globalThis.window
  const originalStorage = globalThis.localStorage
  globalThis.window = { setTimeout, clearTimeout }
  globalThis.localStorage = { getItem: () => JSON.stringify({ token: 'image-test-token' }) }
  context.mock.method(globalThis, 'fetch', async (url, options) => {
    requests.push({ url, options })
    return new Response(JSON.stringify({ code: 'SUCCESS', data: { id: 3 } }), {
      headers: { 'Content-Type': 'application/json' }
    })
  })
  try {
    await api.submitVerification({ method: 'STUDENT_CARD_IMAGE' }, [file])
    await api.createPost({ title: 'test', content: 'test' }, [file])
    await api.submitTaskCompletion(7, { description: '完成' }, [file])
    await api.sendConversationMessage(8, { type: 'IMAGE' }, [file])
    assert.equal(requests.length, 4)
    for (const { url, options } of requests) {
      assert.equal(url.includes('/attachments'), false)
      assert.equal(options.headers.Authorization, 'Bearer image-test-token')
      assert.equal(options.headers['Content-Type'], undefined)
      assert.ok(options.body instanceof FormData)
      assert.equal(options.body.get('data').type, 'application/json')
      assert.deepEqual(options.body.getAll('files'), [file])
    }
    assert.deepEqual(JSON.parse(await requests[3].options.body.get('data').text()), { type: 'IMAGE' })
  } finally {
    globalThis.window = originalWindow
    globalThis.localStorage = originalStorage
  }
})
