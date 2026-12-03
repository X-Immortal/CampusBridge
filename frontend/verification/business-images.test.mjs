import assert from 'node:assert/strict'
import test from 'node:test'
import { effectScope, nextTick, ref } from 'vue'
import { businessImageBody, fetchBusinessImage, validateImage } from '../src/services/imageFiles.js'
import { useBusinessImage } from '../src/composables/useBusinessImage.js'

test('business images carry JSON data and original files together; text requests stay JSON', async () => {
  const data = { description: '已送达' }
  const image = new File(['image bytes'], 'proof.png', { type: 'image/png' })
  assert.equal(businessImageBody(data), data)
  const form = businessImageBody(data, [image])
  assert.deepEqual([...form.keys()], ['data', 'files'])
  assert.equal(form.get('data').type, 'application/json')
  assert.deepEqual(JSON.parse(await form.get('data').text()), data)
  assert.equal(form.getAll('files')[0], image)
  assert.equal(form.has('attachmentIds'), false)
})

test('image validation rejects unsupported, empty and oversized files before sending', () => {
  assert.throws(() => validateImage(new File(['gif'], 'x.gif', { type: 'image/gif' })))
  assert.throws(() => validateImage(new File([], 'x.png', { type: 'image/png' })))
  assert.throws(() => validateImage({ type: 'image/png', size: 5 * 1024 * 1024 + 1 }))
  assert.doesNotThrow(() => validateImage({ type: 'image/webp', size: 5 * 1024 * 1024 }))
})

test('private images use bearer headers and no-store, rejecting foreign URLs and denied access', async context => {
  const originalWindow = globalThis.window
  globalThis.window = { location: { origin: 'https://campus.test' } }
  const calls = []
  context.mock.method(globalThis, 'fetch', async (url, options) => {
    calls.push({ url, options })
    return new Response('denied', { status: 403 })
  })
  try {
    await assert.rejects(fetchBusinessImage('https://other.test/api/v1/image', 'token'))
    await assert.rejects(fetchBusinessImage('/api/v1/image', ''))
    assert.equal(calls.length, 0)
    await assert.rejects(fetchBusinessImage('/api/v1/verifications/1/image', 'token'), /无权/)
    assert.equal(calls[0].url, 'https://campus.test/api/v1/verifications/1/image')
    assert.deepEqual(calls[0].options.headers, { Authorization: 'Bearer token' })
    assert.equal(calls[0].options.cache, 'no-store')
  } finally {
    globalThis.window = originalWindow
  }
})

test('private image state discards late responses and revokes URLs on logout and disposal', async context => {
  const originalWindow = globalThis.window
  globalThis.window = { location: { origin: 'https://campus.test' } }
  const pending = []
  const revoked = []
  let sequence = 0
  context.mock.method(globalThis, 'fetch', (_url, options) => new Promise(resolve => {
    pending.push({ resolve, signal: options.signal })
  }))
  context.mock.method(URL, 'createObjectURL', () => 'blob:test-' + ++sequence)
  context.mock.method(URL, 'revokeObjectURL', url => revoked.push(url))
  const source = ref('/api/v1/images/1')
  const token = ref('token')
  const scope = effectScope()
  const image = scope.run(() => useBusinessImage(() => source.value, () => token.value))
  const flush = async () => { await new Promise(resolve => setImmediate(resolve)); await nextTick() }
  try {
    source.value = '/api/v1/images/2'
    await nextTick()
    assert.equal(pending[0].signal.aborted, true)
    pending[0].resolve(new Response('old', { headers: { 'Content-Type': 'image/png' } }))
    await flush()
    assert.equal(image.imageUrl.value, '')
    pending[1].resolve(new Response('current', { headers: { 'Content-Type': 'image/png' } }))
    await flush()
    assert.equal(image.imageUrl.value, 'blob:test-1')
    token.value = ''
    await nextTick()
    assert.equal(image.imageUrl.value, '')
    assert.deepEqual(revoked, ['blob:test-1'])
    token.value = 'new-token'
    await nextTick()
    pending[2].resolve(new Response('new', { headers: { 'Content-Type': 'image/png' } }))
    await flush()
    assert.equal(image.imageUrl.value, 'blob:test-2')
    scope.stop()
    assert.deepEqual(revoked, ['blob:test-1', 'blob:test-2'])
  } finally {
    scope.stop()
    globalThis.window = originalWindow
  }
})

test('public post images can be read by guests without sending credentials', async context => {
  const originalWindow = globalThis.window
  globalThis.window = { location: { origin: 'https://campus.test' } }
  context.mock.method(globalThis, 'fetch', async (url, options) => {
    assert.equal(url, 'https://campus.test/api/v1/posts/3/images/4')
    assert.deepEqual(options.headers, {})
    return new Response('image', { headers: { 'Content-Type': 'image/png' } })
  })
  try {
    const blob = await fetchBusinessImage('/api/v1/posts/3/images/4', '', { requireAuth: false })
    assert.equal(blob.type, 'image/png')
  } finally {
    globalThis.window = originalWindow
  }
})
